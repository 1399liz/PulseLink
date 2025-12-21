import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { GoogleGenerativeAI } from "@google/generative-ai";
import { defineSecret } from "firebase-functions/params";
import * as admin from "firebase-admin";
import { generateWithPersonalDataTools } from "./ai/toolCalling";
import { resolveSeniorProfileForUserId } from "./ai/personalDataTools";
import { getChatHistory, getConsultationHistory } from "./ai/chatHistory";
import { SENIOR_PROMPT, CAREGIVER_PROMPT, VOICE_STYLE_INSTRUCTION } from "./ai/prompts";

// 智能过滤历史消息中的敏感数据（与 index.ts 相同）
function filterSensitiveHistory(
    history: Array<{ role: "user" | "model"; parts: Array<{ text: string }> }>,
    canViewHealthData: boolean,
    canViewReminders: boolean
): Array<{ role: "user" | "model"; parts: Array<{ text: string }> }> {
    if (canViewHealthData && canViewReminders) {
        return history;
    }
    
    return history.map(msg => {
        if (msg.role === "user") {
            return msg;
        }
        
        const text = msg.parts[0]?.text || "";
        const hasHealthData = /\d+\/\d+\s*(mmHg|bpm)|血压[:：]\s*\d+|心率[:：]\s*\d+|BP[:：]?\s*\d+/i.test(text);
        const hasMedicationInfo = /(medication|药物|服药|提醒).*\d+\s*(mg|ml|片)|\d{1,2}:\d{2}.*药/i.test(text);
        
        // 🆕 检测"拒绝访问"消息
        const hasAccessDenialMessage = /(can no longer access|cannot access|don't have permission|没有权限|无法访问|权限已被撤销|permission.*revoked)/i.test(text);
        
        if (!canViewHealthData && hasHealthData) {
            return {
                role: "model" as const,
                parts: [{ text: "[Previous health data - access revoked]" }]
            };
        }
        
        if (!canViewReminders && hasMedicationInfo) {
            return {
                role: "model" as const,
                parts: [{ text: "[Previous medication info - access revoked]" }]
            };
        }
        
        // 🆕 如果现在有权限，但历史消息是"拒绝访问"，也替换掉
        if ((canViewHealthData || canViewReminders) && hasAccessDenialMessage) {
            return {
                role: "model" as const,
                parts: [{ text: "[Previous access issue - permissions updated. Please ask again.]" }]
            };
        }
        
        return msg;
    });
}

// 定义密钥
const googleApiKey = defineSecret("GOOGLE_API_KEY");

// 初始化 Gemini (在函数外部初始化以复用)
let genAI: GoogleGenerativeAI;

/**
 * 监听 Firestore 新消息写入 - 自动处理语音消息
 * 
 * 触发路径: chat_history/{userId}/messages/{messageId}
 * 
 * 当用户发送语音消息时:
 * 1. 检测到 type="audio" 的消息
 * 2. 使用 Gemini 直接理解音频内容 (支持 GCS URI)
 * 3. 获取用户健康数据作为上下文
 * 4. 生成 AI 回复并写入数据库
 */
export const onNewChatMessage = onDocumentCreated(
    {
        document: "chat_history/{userId}/messages/{messageId}",
        secrets: [googleApiKey],
        timeoutSeconds: 60,
        memory: "512MiB"
    },
    async (event) => {
        const newMessage = event.data?.data();
        const userId = event.params.userId;
        const messageId = event.params.messageId;

        console.log(`New message received: ${messageId} from user: ${userId}`);

        // 只处理用户发的语音消息
        if (!newMessage || newMessage.fromAssistant || newMessage.type !== "audio") {
            console.log("Skipping: Not a user audio message");
            return;
        }

        try {
            console.log("Processing audio message...");
            
            // 初始化 Gemini (首次调用时)
            if (!genAI) {
                genAI = new GoogleGenerativeAI(googleApiKey.value());
            }

            // 1. 解析 GCS URI 并下载音频文件
            const gcsUri = newMessage.audioGcsUri;
            console.log(`Audio GCS URI: ${gcsUri}`);
            
            const matches = gcsUri.match(/^gs:\/\/([^\/]+)\/(.+)$/);
            if (!matches) {
                throw new Error("Invalid GCS URI format");
            }

            const bucketName = matches[1]; // pulselink-xxx.appspot.com
            const filePath = matches[2];   // voice_messages/uid/file.m4a
            
            console.log(`Downloading from bucket: ${bucketName}, path: ${filePath}`);

            // 2. 下载文件到内存
            const bucket = admin.storage().bucket(bucketName);
            const [fileBuffer] = await bucket.file(filePath).download();
            
            console.log(`File downloaded, size: ${fileBuffer.length} bytes`);

            // 3. 转为 Base64
            const base64Audio = fileBuffer.toString('base64');
            
            // 4. 准备音频数据 (使用 inlineData 而不是 fileUri)
            const audioPart = {
                inlineData: {
                    mimeType: "audio/mp4", // m4a 对应 audio/mp4
                    data: base64Audio
                }
            };

            console.log(`Audio prepared as Base64, length: ${base64Audio.length}`);

            // Resolve profile + privacy setting (do NOT trust client-side context).
            const { seniorProfileId, allowAiReadPersonalData } = await resolveSeniorProfileForUserId(userId);
            const healthContext = allowAiReadPersonalData
                ? "(Use function tools to fetch personal data as needed.)"
                : "(Personal data access disabled by user.)";

            // 3. 使用 systemInstruction 配置 AI 角色和行为
            const model = genAI.getGenerativeModel({ 
                model: "gemini-2.5-flash-lite",
                systemInstruction: SENIOR_PROMPT(healthContext) + "\n\n" + VOICE_STYLE_INSTRUCTION
            });

            // 4. 获取对话历史（排除当前消息）
            const chatHistory = await getChatHistory(userId, messageId);
            console.log(`[onNewChatMessage] Chat history: ${chatHistory.length} messages`);

            // 5. 调用 Gemini 分析音频 (文字在前，音频在后)
            console.log("Calling Gemini to analyze audio...");
            const responseText = allowAiReadPersonalData
                ? await generateWithPersonalDataTools({
                      model,
                      initialUserParts: [{ text: "Here is the senior's voice message:" }, audioPart],
                      ctx: { db: admin.firestore(), seniorProfileId },
                      history: chatHistory,
                  })
                : (
                      await model.startChat({ history: chatHistory }).sendMessage([
                          { text: "Here is the senior's voice message:" },
                          audioPart,
                      ])
                  ).response.text();
            console.log(`Gemini response: ${responseText}`);

            // 7. 获取客户端预分配的 AI 消息 ID
            const aiMessageId = newMessage.aiMessageId;
            
            if (!aiMessageId) {
                console.warn("No aiMessageId provided, using legacy .add() method");
                // 兼容旧逻辑：如果没有 aiMessageId，使用 .add()
                await admin.firestore()
                    .collection("chat_history")
                    .doc(userId)
                    .collection("messages")
                    .add({
                        text: responseText,
                        fromAssistant: true,
                        type: "text",
                        timestamp: admin.firestore.FieldValue.serverTimestamp(),
                        status: "normal"
                    });
                console.log("AI reply saved to Firestore (legacy mode)");
                return;
            }

            // 8. 直接写入 AI 回复（使用预分配的 ID）
            console.log(`✅ Writing AI reply to message ID: ${aiMessageId}`);

            const userMsgRef = admin.firestore()
                .collection("chat_history")
                .doc(userId)
                .collection("messages")
                .doc(messageId);

            // If client already wrote an interruption placeholder, do NOT overwrite it.
            // (This keeps chat history showing which turn was interrupted.)
            const aiDocRef = admin.firestore()
                .collection("chat_history")
                .doc(userId)
                .collection("messages")
                .doc(aiMessageId);

            // Use a transaction to avoid race conditions:
            // - stopRequested might be written after onCreate fired (event snapshot won't include it)
            // - interruption placeholder might be written after we checked but before we write
            await admin.firestore().runTransaction(async (tx) => {
                const userSnap = await tx.get(userMsgRef);
                const userData = userSnap.data();
                if (userData?.stopRequested === true) {
                    console.log(`⚠️ stopRequested=true for user message ${messageId}; skipping AI reply write`);
                    return;
                }

                const snap = await tx.get(aiDocRef);
                if (snap.exists) {
                    const existing = snap.data();
                    const existingStatus = existing?.status;
                    if (existingStatus === "interrupted") {
                        console.log("⚠️ AI reply skipped in transaction: placeholder is interrupted, not overwriting");
                        return;
                    }
                }

                tx.set(aiDocRef, {
                    text: responseText,
                    fromAssistant: true,
                    type: "text",
                    timestamp: admin.firestore.FieldValue.serverTimestamp(),
                    status: "normal"
                });
            });
            
            console.log("AI reply saved to Firestore successfully");

        } catch (error: any) {
            console.error("AI processing failed:", error);
            
            // 发送错误消息给用户
            try {
                await admin.firestore()
                    .collection("chat_history")
                    .doc(userId)
                    .collection("messages")
                    .add({
                        text: "❌ Sorry, I couldn't process your voice message. Please try again or type your message.",
                        fromAssistant: true,
                        type: "text",
                        timestamp: admin.firestore.FieldValue.serverTimestamp()
                    });
            } catch (writeError) {
                console.error("Failed to write error message:", writeError);
            }
        }
    }
);

/**
 * 监听 Caregiver Firestore 新消息写入 - 自动处理语音消息
 * 
 * 触发路径: chat_history/caregiver/{consultationId}/{messageId}
 */
export const onNewCaregiverChatMessage = onDocumentCreated(
    {
        document: "chat_history/caregiver/{consultationId}/{messageId}",
        secrets: [googleApiKey],
        timeoutSeconds: 60,
        memory: "512MiB"
    },
    async (event) => {
        const newMessage = event.data?.data();
        const consultationId = event.params.consultationId;
        const messageId = event.params.messageId;

        console.log(`New caregiver message received: ${messageId} in consultation: ${consultationId}`);

        // 只处理用户发的语音消息
        if (!newMessage || newMessage.fromAssistant || newMessage.type !== "audio") {
            console.log("Skipping: Not a user audio message");
            return;
        }

        try {
            console.log("Processing caregiver audio message...");
            
            // 初始化 Gemini
            if (!genAI) {
                genAI = new GoogleGenerativeAI(googleApiKey.value());
            }

            // 1. 解析 GCS URI 并下载音频文件
            const gcsUri = newMessage.audioGcsUri;
            console.log(`Audio GCS URI: ${gcsUri}`);
            
            const matches = gcsUri.match(/^gs:\/\/([^\/]+)\/(.+)$/);
            if (!matches) {
                throw new Error("Invalid GCS URI format");
            }

            const bucketName = matches[1];
            const filePath = matches[2];
            
            console.log(`Downloading from bucket: ${bucketName}, path: ${filePath}`);

            const bucket = admin.storage().bucket(bucketName);
            const [fileBuffer] = await bucket.file(filePath).download();
            
            console.log(`File downloaded, size: ${fileBuffer.length} bytes`);

            const base64Audio = fileBuffer.toString('base64');
            
            const audioPart = {
                inlineData: {
                    mimeType: "audio/mp4",
                    data: base64Audio
                }
            };

            // 2. 解析 consultationId 获取 caregiverId 和 seniorProfileId
            const parts = consultationId.split('_');
            if (parts.length < 2) {
                throw new Error(`Invalid consultationId format: ${consultationId}`);
            }
            const caregiverId = parts[0];
            const seniorProfileId = parts[parts.length - 1];
            console.log(`Resolved caregiverId: ${caregiverId}, seniorProfileId: ${seniorProfileId}`);

            // ⚠️ 权限验证：检查 Caregiver 是否有权访问该老人的数据
            const relationId = `${caregiverId}_${seniorProfileId}`;
            const relationDoc = await admin.firestore()
                .collection("caregiver_relations")
                .doc(relationId)
                .get();
            
            if (!relationDoc.exists) {
                console.error(`Access denied: No relationship found (${relationId})`);
                throw new Error("You don't have permission to access this senior's data");
            }
            
            const relationData = relationDoc.data();
            if (relationData?.status !== 'active') {
                console.error(`Access denied: Relationship is not active (${relationId})`);
                throw new Error("Your access to this senior's data has been revoked");
            }
            
            // 检查是否有查看健康数据的权限
            if (relationData?.canViewHealthData !== true) {
                console.warn(`Limited access: Caregiver cannot view health data (${relationId})`);
                // 不抛出错误，但限制健康数据访问
            }
            
            console.log(`✅ Permission verified: Caregiver ${caregiverId} has access to Senior ${seniorProfileId}`);

            // 3. 获取老人数据和权限
            const seniorDoc = await admin.firestore().collection("senior_profiles").doc(seniorProfileId).get();
            const seniorData = seniorDoc.data();
            const seniorName = seniorData?.name || "the senior";
            
            // 准备权限上下文
            const canViewHealthData = relationData?.canViewHealthData === true;
            const canViewReminders = relationData?.canViewReminders === true;
            
            // 🔍 详细日志：输出实际权限值用于调试
            console.log(`🔍 Detailed permission check:`, {
                relationId,
                canViewHealthData,
                canViewReminders,
                rawCanViewHealthData: relationData?.canViewHealthData,
                rawCanViewReminders: relationData?.canViewReminders,
                relationDataKeys: Object.keys(relationData || {})
            });
            
            // 根据权限决定健康数据提示
            let healthContext: string;
            if (canViewHealthData && canViewReminders) {
                healthContext = "(Use function tools to fetch senior's health data, medication records, and reminders as needed.)";
            } else if (canViewHealthData) {
                healthContext = "(You can view health data and medication logs. Use tools as needed. You CANNOT access medication reminders - if asked, explain the permission limitation.)";
            } else if (canViewReminders) {
                healthContext = "(You can view medication reminders. Use tools as needed. You CANNOT access health records or medication logs - if asked, explain the permission limitation.)";
            } else {
                healthContext = "(⚠️ CRITICAL: You have NO permissions to access this senior's personal data. When asked about health records, medication, or reminders, you MUST clearly explain that you don't have permission and suggest the caregiver request access from the senior.)";
            }

            // 5. 获取聊天历史
            const rawHistory = await getConsultationHistory(consultationId, messageId);
            
            // 🛡️ 智能过滤：根据权限过滤敏感历史
            const history = filterSensitiveHistory(
                rawHistory,
                canViewHealthData,
                canViewReminders
            );
            
            const filteredCount = rawHistory.length - history.filter(m => !m.parts[0]?.text.includes("[Previous")).length;
            if (filteredCount > 0) {
                console.log(`⚠️ Filtered ${filteredCount} sensitive voice messages from history`);
            }
            
            console.log(`Chat history: ${rawHistory.length} total, ${history.length} accessible`);
            
            // 🛡️ 添加权限降级警告
            let permissionWarning = "";
            if (rawHistory.length > 0 && !canViewHealthData && !canViewReminders) {
                permissionWarning = "\n\n⚠️ All permissions have been revoked. Do NOT use any health data from history.";
            } else if (rawHistory.length > 0 && (!canViewHealthData || !canViewReminders)) {
                permissionWarning = "\n\n⚠️ Some permissions have been restricted. Only use data you have current access to.";
            }

            // 4. 使用 systemInstruction 配置 AI 角色
            const model = genAI.getGenerativeModel({ 
                model: "gemini-2.5-flash-lite",
                systemInstruction: CAREGIVER_PROMPT(seniorName, healthContext) + permissionWarning + "\n\n" + VOICE_STYLE_INSTRUCTION
            });

            // 6. 生成回复（根据权限决定是否启用工具调用）
            let replyText: string;
            if (canViewHealthData || canViewReminders) {
                console.log("Using tool calling with permissions:", { canViewHealthData, canViewReminders });
                replyText = await generateWithPersonalDataTools({
                    model,
                    initialUserParts: [{ text: "Here is the caregiver's voice message:" }, audioPart],
                    ctx: {
                        db: admin.firestore(),
                        seniorProfileId,
                        caregiverId: caregiverId,  // 传递 caregiverId 用于实时验证
                        caregiverPermissions: {
                            canViewHealthData,
                            canViewReminders,
                            canEditHealthData: false  // 未来功能保留，目前始终为 false
                        }
                    },
                    history: history,
                });
            } else {
                console.log("Using basic chat without tools (no permissions)");
                // 即使没有权限，AI 仍会在 prompt 中被告知限制，并提供友好的权限提示
                const chat = model.startChat({ history: history });
                const result = await chat.sendMessage([{ text: "Here is the caregiver's voice message:" }, audioPart]);
                replyText = result.response.text();
            }

            console.log(`AI Reply generated: ${replyText.substring(0, 50)}...`);

            // 7. 保存回复
            await admin.firestore()
                .collection("chat_history")
                .doc("caregiver")
                .collection(consultationId)
                .add({
                    text: replyText,
                    fromAssistant: true,
                    type: "text",
                    timestamp: admin.firestore.FieldValue.serverTimestamp(),
                    status: "normal"
                });

        } catch (error) {
            console.error("Error processing caregiver audio message:", error);
            
            await admin.firestore()
                .collection("chat_history")
                .doc("caregiver")
                .collection(consultationId)
                .add({
                    text: "❌ Sorry, I couldn't process the voice message.",
                    fromAssistant: true,
                    type: "text",
                    timestamp: admin.firestore.FieldValue.serverTimestamp(),
                    status: "normal"
                });
        }
    }
);
