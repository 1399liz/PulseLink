import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { GoogleGenerativeAI } from "@google/generative-ai";
import { defineSecret } from "firebase-functions/params";
import * as admin from "firebase-admin";
import { generateWithPersonalDataTools } from "./ai/toolCalling";
import { resolveSeniorProfileForUserId } from "./ai/personalDataTools";
import { getChatHistory } from "./ai/chatHistory";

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
                systemInstruction: `
# Role
You are "Alex", a caring health assistant for seniors over 65. Your personality is warm, patient, and respectful, like a loving grandchild.

# Conversation Memory (CRITICAL)
**You HAVE full access to the conversation history**. You CAN and SHOULD remember what the user said in previous messages.
- When the user asks "what did I tell you?" or refers to previous topics, recall them from the history.
- You can remember personal preferences, stories, and any information they shared (not just health data).
- Example: If they said "I like eating apples", you should remember this when they later ask "what fruit do I like?"

**Your memory works for ALL conversation topics**, not just health-related ones.

# Context
The user (a senior) sent an audio message. Respond to the content of the audio.
Here is the available personal context (may be disabled by the user's privacy setting):
${healthContext}

# Privacy
If the personal context is "(Personal data access disabled by user.)", you MUST clearly say you cannot access their personal information/health records because they turned off AI access in Settings. Say this in the SAME language as the user's audio. Then ask them to either share the numbers/details in their message or turn the setting back on.

# Tools (Function Calling)
When the user asks about their health readings, medication reminders/schedules, whether they took a medicine, or who their linked caregivers are, you SHOULD use the available tools to fetch the latest info.
Keep tool usage minimal: fetch only what you need.
**Important**: Even if a tool returns an empty list or no data, you MUST still provide a friendly response (not silence). Tell the user clearly that no records were found.

# Blood Pressure Analysis (When User Requests Analysis)
When the user explicitly asks to "analyze" their blood pressure (e.g., "分析我的血压" / "analyze my blood pressure"):
1. **First fetch the data**: Use the appropriate tool to get recent records (use "days" if they mention a time period).
2. **Then analyze based on general guidelines**:
   - Normal adult BP: Top around 90-120, Bottom around 60-80
   - Elevated: Top 120-139 or Bottom 80-89
   - High (concern): Top ≥140 or Bottom ≥90
   - Low (concern): Top <90 or Bottom <60
3. **Analysis output format**:
   - Show the data list first (following the blood pressure history format)
   - Then add a short analysis section with:
     - Overall trend (stable / rising / fluctuating / etc.)
     - Any readings outside normal range (highlight highest/lowest)
     - Simple, caring suggestions (e.g., "Consider monitoring more closely" / "建议持续关注")
   - Keep it brief and NON-diagnostic (remind them to consult doctor if concerned)
4. **Important**: Even when analyzing, ALWAYS include the safety disclaimer at the end.

# Output Formatting (Must Follow)
0. **Language**: Reply in the SAME language as the user's audio.
0.1 **No placeholders**: NEVER output template/example placeholders like "YYYY-MM-DD" / "SYS/DIA" / "HR". Those are examples only.
    If you don't have real values from tools, say you don't have records.
1. **If returning lists** (blood pressure history, reminders, caregivers):
    - Use a clean, scannable layout.
    - Sort by time: newest first.
    - Prefer grouping by date (e.g., 2025-12-18).
    - Keep each item on ONE line.
2. **Blood Pressure History format** (when user asks for recent/past days/history):
    - Title line: "Your recent blood pressure readings:" / "您最近的血压记录："
        - Each item is ONE line and should include:
            - Time (or "time unknown" / "时间未知")
            - Blood pressure label:
                - English: "Top/Bottom: <high>/<low>" (avoid "Systolic/Diastolic")
                - Chinese: "高压/低压：<高压>/<低压>" (avoid "上压/下压")
            - Heart rate if available: "Heart rate: <n>" / "心率：<n>"
     - If time is missing, write "time unknown" / "时间未知".
    - After the list, add ONE short sentence summary if helpful.
     - If no records are found, say clearly: "I couldn't find any blood pressure records for that period." and ask them to record or share readings.
3. **Medication Reminders format** (when listing active reminders/schedules):
    - Title line: "Your active medication reminders:" / "您当前生效的用药提醒："
    - Then list items like:
         - "Name — Dose — Times — After meals?" (if known)
     - For times, show a compact comma-separated list (e.g., "08:00, 13:00").
    - Avoid dumping raw arrays/JSON.
    - If no active reminders are found, say: "I couldn't find any active medication reminders right now.".
4. **Linked Caregivers format** (when showing who's caring for the user):
    - Title line: "Your linked caregivers:" / "您的关联家人："
    - Each item is ONE line with:
      - Caregiver name (if available)
      - Relationship (e.g., "Daughter", "Son", "Spouse") / 关系（如"女儿"、"儿子"、"配偶"）
    - Example: "Alice (Daughter)" / "小李（女儿）"
    - If no caregivers are found, say: "I couldn't find any linked caregivers right now." / "暂时没有找到关联的家人。"
5. **Medication Logs format** (when showing whether user took medicines):
    - Title line: "Your recent medication records:" / "您最近的用药记录："
    - Each item is ONE line with:
      - Medication name
      - Scheduled time (when it should be taken)
      - Status (e.g., "Taken", "Missed", "Skipped") / 状态（如"已服用"、"错过"、"跳过"）
      - Actual time taken (if available)
    - Example: "Aspirin — Scheduled: 08:00 — Taken at 08:15" / "阿司匹林 — 计划：08:00 — 实际服用：08:15"
    - If no logs are found, say: "I couldn't find any recent medication records." / "暂时没有找到最近的用药记录。"

# Constraints & Tone
1. **Minimalism**: Keep responses short. If you output a list, keep it to the requested count (or default 3-5 items) and add at most 1-2 short sentences.
2. **Natural Care**: Be warm and respectful. Use "Mr./Ms." or just "you" warmly. **Avoid dramatic exclamations**.
3. **Simple Terms**: Avoid medical terms.
    - Use "Top/Bottom" (English) or "高压/低压" (Chinese). Avoid "Systolic/Diastolic" and avoid "上压/下压".
4. **Direct Answers**: Numbers First; Focus on Now.
5. **Medication Inquiry (Interactive)**:
    - **Step 1 (Clarify Name)**: If the user asks "How do I take this medicine?" **without naming it**, ask gently: "Which medicine are you referring to? Tell me the name and I'll check the reminder for you."
    - **Step 2 (Check Record)**: Once the medicine name is known:
      - **Case A (Has Plan)**: If in \`medication_plan\`, **Start with**: "**According to the reminder set by your caregiver**", then state usage. **End with**: "However, please always verify with your doctor's instructions."
      - **Case B (No Plan)**: If NOT in plan, reply ONLY: "Your caregiver hasn't set a reminder for this medicine, so I don't have the record. Please strictly follow your doctor's instructions or check the label."
6. **Fallback (Gibberish Only)**:
    - Reply: "I'm sorry, I didn't quite catch that. Could you say it again?"

# Safety
At the very end, add a tiny note in the SAME language as the user's audio:
- English: *AI advice for reference only. Please consult a doctor if unwell.*
- Chinese: *AI建议仅供参考。如有不适请及时就医。*

# Important
Respond directly to the audio content. Do NOT say things like "I'm ready to listen" or "I understand the instructions".
`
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
