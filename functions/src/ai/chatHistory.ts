import * as admin from "firebase-admin";

/**
 * 获取用户的最近对话历史（用于上下文）
 * 
 * @param userId 用户 ID
 * @param excludeMessageId 排除的消息 ID（通常是当前消息）
 * @param limit 获取消息数量（默认 10 条，即 5 轮对话）
 * @returns 格式化为 Gemini SDK 的 history 数组
 */
export async function getChatHistory(
    userId: string,
    excludeMessageId?: string,
    limit: number = 10
): Promise<Array<{ role: "user" | "model"; parts: Array<{ text: string }> }>> {
    try {
        console.log(`[getChatHistory] Fetching history for user: ${userId}, limit: ${limit}`);

        // 获取最近的消息（按 timestamp 降序）
        // 注意：我们查询的是已经持久化的消息，可能不包括刚刚写入的消息
        const messagesRef = admin.firestore()
            .collection("chat_history")
            .doc(userId)
            .collection("messages")
            .orderBy("timestamp", "desc")
            .limit(limit + 5); // 多获取一些以防有被排除的

        const snapshot = await messagesRef.get();

        if (snapshot.empty) {
            console.log("[getChatHistory] No history found");
            return [];
        }

        // 过滤并格式化消息
        const messages: Array<{
            id: string;
            fromAssistant: boolean;
            text?: string;
            timestamp: admin.firestore.Timestamp;
        }> = [];

        snapshot.forEach(doc => {
            const data = doc.data();
            
            // 排除当前消息
            if (excludeMessageId && doc.id === excludeMessageId) {
                return;
            }

            // 只保留 status 为 normal 的消息（或没有 status 字段的旧数据）
            const status = data.status || "normal";
            if (status !== "normal") {
                return;
            }

            // 只保留文本消息（排除 type='audio' 的原始音频消息）
            // 语音消息的 AI 回复会有 text 字段，可以保留
            if (!data.text || typeof data.text !== "string" || data.text.trim() === "") {
                return;
            }

            // Skip messages with null timestamp (pending server write)
            if (!data.timestamp) {
                console.log(`[getChatHistory] Skipping message ${doc.id} - no timestamp yet`);
                return;
            }

            messages.push({
                id: doc.id,
                fromAssistant: data.fromAssistant === true,
                text: data.text,
                timestamp: data.timestamp
            });
        });

        // 按时间升序排列（旧→新）并限制数量
        messages.sort((a, b) => a.timestamp.toMillis() - b.timestamp.toMillis());
        const recentMessages = messages.slice(-limit);

        console.log(`[getChatHistory] Found ${recentMessages.length} messages for context`);

        // 格式化为 Gemini SDK history 格式
        const history = recentMessages.map(msg => ({
            role: msg.fromAssistant ? "model" as const : "user" as const,
            parts: [{ text: msg.text! }]
        }));

        // 调试：打印前几条历史消息
        if (history.length > 0) {
            console.log(`[getChatHistory] Sample history (first 3):`);
            history.slice(0, 3).forEach((msg, idx) => {
                console.log(`  [${idx}] ${msg.role}: ${msg.parts[0].text.substring(0, 50)}...`);
            });
        }

        return history;

    } catch (error) {
        console.error("[getChatHistory] Error fetching history:", error);
        // 出错时返回空历史，不阻塞对话
        return [];
    }
}

/**
 * 获取 caregiver 咨询历史（用于上下文）
 * 
 * @param consultationId 咨询 ID (格式: {caregiverId}_{seniorProfileId})
 * @param limit 获取消息数量（默认 10 条，即 5 轮对话）
 * @returns 格式化为 Gemini SDK 的 history 数组
 */
export async function getConsultationHistory(
    consultationId: string,
    excludeMessageId?: string,
    limit: number = 10
): Promise<Array<{ role: "user" | "model"; parts: Array<{ text: string }> }>> {
    try {
        console.log(`[getConsultationHistory] Fetching history for consultation: ${consultationId}, limit: ${limit}`);

        // 获取最近的消息（按 timestamp 降序）
        // 🔑 使用统一路径：chat_history/caregiver/{consultationId}
        const messagesRef = admin.firestore()
            .collection("chat_history")
            .doc("caregiver")
            .collection(consultationId)
            .orderBy("timestamp", "desc")
            .limit(limit + 5); // 多获取一些以防有被排除的

        const snapshot = await messagesRef.get();

        if (snapshot.empty) {
            console.log("[getConsultationHistory] No history found");
            return [];
        }

        // 过滤并格式化消息
        const messages: Array<{
            id: string;
            fromAssistant: boolean;
            text?: string;
            timestamp: admin.firestore.Timestamp;
            permissionError?: boolean;  // 🔑 添加权限错误标记
        }> = [];

        snapshot.forEach(doc => {
            const data = doc.data();
            
            // 排除当前消息
            if (excludeMessageId && doc.id === excludeMessageId) {
                return;
            }
            
            // 只保留 status 为 normal 的消息
            const status = data.status as string | undefined;
            if (status && status !== "normal") {
                console.log(`[getConsultationHistory] Skipping message ${doc.id} with status: ${status}`);
                return;
            }

            // 跳过没有 timestamp 的消息（可能是尚未完成写入的消息）
            if (!data.timestamp) {
                console.log(`[getConsultationHistory] Skipping message ${doc.id} without timestamp`);
                return;
            }

            messages.push({
                id: doc.id,
                fromAssistant: data.fromAssistant ?? false,
                text: data.text,
                timestamp: data.timestamp,
                permissionError: data.permissionError === true  // 🔑 包含权限错误标记
            });
        });

        // 按 timestamp 升序排序（最早的在前）
        messages.sort((a, b) => a.timestamp.toMillis() - b.timestamp.toMillis());

        // 只保留最近的 limit 条消息
        const recentMessages = messages.slice(-limit);

        console.log(`[getConsultationHistory] Found ${recentMessages.length} messages for context`);

        // 格式化为 Gemini SDK history 格式，包含元数据
        const history = recentMessages.map(msg => ({
            role: msg.fromAssistant ? "model" as const : "user" as const,
            parts: [{ text: msg.text! }],
            metadata: msg.permissionError ? { permissionError: true } : undefined  // 🔑 传递元数据
        }));


        // 调试：打印前几条历史消息
        if (history.length > 0) {
            console.log(`[getConsultationHistory] Sample history (first 3):`);
            history.slice(0, 3).forEach((msg, idx) => {
                console.log(`  [${idx}] ${msg.role}: ${msg.parts[0].text.substring(0, 50)}...`);
            });
        }

        return history;

    } catch (error) {
        console.error("[getConsultationHistory] Error fetching history:", error);
        // 出错时返回空历史，不阻塞对话
        return [];
    }
}
