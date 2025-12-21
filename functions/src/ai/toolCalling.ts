import { PERSONAL_DATA_TOOL_DECLARATIONS, executePersonalDataTool, ToolContext } from "./personalDataTools";

/**
 * Minimal tool-calling loop for @google/generative-ai.
 *
 * Works by:
 * 1) Ask the model
 * 2) If it returns functionCall parts, execute them
 * 3) Send functionResponse parts back
 * 4) Repeat up to maxTurns
 */

type AnyModel = {
  generateContent: (input: any) => Promise<any>;
};

function extractFunctionCalls(result: any): Array<{ name: string; args: any }> {
  const response = result?.response;
  if (!response) return [];

  // Preferred API in @google/generative-ai
  const fcs = typeof response.functionCalls === "function" ? response.functionCalls() : null;
  if (Array.isArray(fcs) && fcs.length > 0) {
    return fcs
      .filter((fc: any) => fc?.name)
      .map((fc: any) => ({ name: fc.name, args: fc.args ?? {} }));
  }

  // Fallback: raw candidates/parts
  const parts = response?.candidates?.[0]?.content?.parts;
  if (!Array.isArray(parts)) return [];

  const calls: Array<{ name: string; args: any }> = [];
  for (const p of parts) {
    const fc = (p as any)?.functionCall;
    if (fc?.name) calls.push({ name: fc.name, args: fc.args ?? {} });
  }
  return calls;
}

function toolConfig() {
  return [{ functionDeclarations: PERSONAL_DATA_TOOL_DECLARATIONS as any }];
}

function functionCallingConfig() {
  // Encourage the model to call functions when helpful.
  return {
    functionCallingConfig: {
      mode: "AUTO",
    },
  };
}

export async function generateWithPersonalDataTools(options: {
  model: AnyModel;
  initialUserParts: any[];
  ctx: ToolContext;
  maxTurns?: number;
  history?: Array<{ role: "user" | "model"; parts: Array<{ text: string }> }>;
}): Promise<string> {
  const { model, initialUserParts, ctx, history } = options;
  const maxTurns = options.maxTurns ?? 3;

  // We keep a small multi-turn transcript, starting with history if provided.
  const contents: any[] = [
    ...(history ?? []),
    { role: "user", parts: initialUserParts }
  ];

  console.log(`[tool-calling] Starting with ${contents.length} messages (${history?.length ?? 0} history + 1 current)`);
  if (history && history.length > 0) {
    console.log(`[tool-calling] History sample: ${history[0].role}: ${history[0].parts[0].text.substring(0, 30)}...`);
  }

  for (let turn = 0; turn < maxTurns; turn += 1) {
    console.log(`[tool-calling] Turn ${turn + 1}/${maxTurns}`, { seniorProfileId: ctx.seniorProfileId });
    
    const result = await model.generateContent({
      contents,
      tools: toolConfig(),
      toolConfig: functionCallingConfig(),
    });

    const calls = extractFunctionCalls(result);
    if (calls.length === 0) {
      // No more function calls, extract the final text.
      const finalText = result?.response?.text?.() ?? "";
      if (!finalText || finalText.trim().length === 0) {
        console.warn("[tool-calling] Model returned empty text after tool calls", {
          turn,
          seniorProfileId: ctx.seniorProfileId,
          hasResponse: !!result?.response,
          candidatesCount: result?.response?.candidates?.length ?? 0,
        });
        // Return a fallback message instead of empty string
        return "I apologize, but I couldn't generate a proper response. Please try asking again.";
      }
      return finalText;
    }

    // Record that the model requested tool calls.
    const modelParts = result?.response?.candidates?.[0]?.content?.parts;
    if (Array.isArray(modelParts) && modelParts.length > 0) {
      contents.push({ role: "model", parts: modelParts });
    }

    // Execute each tool call and append as functionResponse.
    const functionResponses = [] as any[];
    for (const call of calls) {
      // Trace tool usage in Cloud Functions logs.
      // (This is useful to confirm Firestore queries are actually happening.)
      console.log(`[tool-call] ${call.name}`, { seniorProfileId: ctx.seniorProfileId });
      const response = await executePersonalDataTool(call.name, call.args, ctx);
      
      // 🔒 CRITICAL SECURITY CHECK: If permission denied or revoked, abort immediately
      if (response._permission_denied === true || response.error === "ACCESS_REVOKED" || response.error) {
        const errorCode = response.code || response.error || "PERMISSION_DENIED";
        const permissionError = response.message || "You don't have permission to access this data.";
        const timestamp = response.timestamp || new Date().toISOString();
        
        console.error(`[tool-call] Access error for ${call.name}, aborting`, { 
          seniorProfileId: ctx.seniorProfileId,
          errorCode,
          timestamp,
          requiredPermission: response._required_permission 
        });
        
        // 🏷️ 返回带特殊标记的错误消息，用于后续识别权限错误
        return `__PERMISSION_ERROR__${permissionError}\n\n[SYSTEM NOTICE: Access was revoked at ${timestamp}. All previous health data in this conversation is now invalid and must not be referenced.]`;
      }
      
      functionResponses.push({
        functionResponse: {
          name: call.name,
          response,
        },
      });
    }

    contents.push({ role: "user", parts: functionResponses });
  }

  // If the model keeps calling tools, return a fallback.
  return "I'm sorry, I couldn't complete that right now. Please try again.";
}
