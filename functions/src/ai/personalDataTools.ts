import * as admin from "firebase-admin";

export type ToolContext = {
  db: FirebaseFirestore.Firestore;
  seniorProfileId: string;
  // Caregiver ID（用于实时查询权限）
  caregiverId?: string;
  // Caregiver 权限（初始权限，但工具内部会实时验证）
  caregiverPermissions?: {
    canViewHealthData: boolean;
    canViewReminders: boolean;
    canEditHealthData: boolean;
  };
};

type JsonSchema = Record<string, any>;

export const PERSONAL_DATA_TOOL_DECLARATIONS = [
  {
    name: "get_recent_health_records",
    description:
      "Get a small number of the senior's most recent blood pressure/health records (minimal data).",
    parameters: {
      type: "object",
      properties: {
        limit: {
          type: "integer",
          description: "Max records to return (1-15).",
          minimum: 1,
          maximum: 15,
        },
        days: {
          type: "integer",
          description: "Optional: only return records within the last N days (1-30).",
          minimum: 1,
          maximum: 30,
        },
      },
      required: [],
    } as JsonSchema,
  },
  {
    name: "get_active_medication_reminders",
    description:
      "Get the senior's active medication reminders/schedules (minimal fields).",
    parameters: {
      type: "object",
      properties: {
        limit: {
          type: "integer",
          description: "Max reminders to return (1-10).",
          minimum: 1,
          maximum: 10,
        },
      },
      required: [],
    } as JsonSchema,
  },
  {
    name: "get_recent_medication_logs",
    description:
      "Get the senior's recent medication logs (taken/missed/etc) (minimal fields).",
    parameters: {
      type: "object",
      properties: {
        limit: {
          type: "integer",
          description: "Max logs to return (1-10).",
          minimum: 1,
          maximum: 10,
        },
      },
      required: [],
    } as JsonSchema,
  },
  {
    name: "get_linked_caregivers",
    description:
      "Get the senior's currently linked caregivers (active relations only).",
    parameters: {
      type: "object",
      properties: {
        limit: {
          type: "integer",
          description: "Max caregivers to return (1-10).",
          minimum: 1,
          maximum: 10,
        },
      },
      required: [],
    } as JsonSchema,
  },
] as const;

function clampInt(value: any, fallback: number, min: number, max: number): number {
  const n = typeof value === "number" ? value : Number(value);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, Math.trunc(n)));
}

function toIsoStringOrNull(value: any): string | null {
  if (!value) return null;
  try {
    if (typeof value === "number" && Number.isFinite(value)) {
      // Support epoch millis (e.g., 1764190507409) or epoch seconds.
      const ms = value > 1e12 ? value : value * 1000;
      const d = new Date(ms);
      return Number.isFinite(d.getTime()) ? d.toISOString() : null;
    }
    if (typeof value === "string") return value;
    if (value instanceof Date) return value.toISOString();
    if (typeof value?.toDate === "function") {
      const d = value.toDate();
      return d instanceof Date ? d.toISOString() : null;
    }
    if (typeof value?.seconds === "number") {
      return new Date(value.seconds * 1000).toISOString();
    }
  } catch {
    // ignore
  }
  return null;
}

type RecordedAtKind = "timestamp" | "number" | "string" | "missing" | "unknown";

type NumericEpochUnit = "ms" | "s";

function detectRecordedAtKind(value: any): RecordedAtKind {
  if (value == null) return "missing";
  if (typeof value === "number" && Number.isFinite(value)) return "number";
  if (typeof value === "string") return "string";
  if (typeof value?.toDate === "function") return "timestamp";
  if (typeof value?.seconds === "number") return "timestamp";
  return "unknown";
}

function detectNumericEpochUnit(value: number): NumericEpochUnit {
  // Rough heuristic:
  // - epoch millis in 2020s/2030s are ~13 digits (> 1e12)
  // - epoch seconds are ~10 digits
  return value > 1e12 ? "ms" : "s";
}

function normalizeTimeSlots(value: any): string[] {
  if (!Array.isArray(value)) return [];
  const slots: string[] = [];
  for (const item of value) {
    if (typeof item === "string") {
      slots.push(item);
      continue;
    }
    const iso = toIsoStringOrNull(item);
    if (iso) {
      slots.push(iso);
      continue;
    }
    const hour = (item as any)?.hour;
    const minute = (item as any)?.minute;
    if (Number.isFinite(hour) && Number.isFinite(minute)) {
      const hh = String(Math.trunc(hour)).padStart(2, "0");
      const mm = String(Math.trunc(minute)).padStart(2, "0");
      slots.push(`${hh}:${mm}`);
    }
  }
  return slots;
}

export async function executePersonalDataTool(
  name: string,
  args: any,
  ctx: ToolContext
): Promise<Record<string, any>> {
  const { db, seniorProfileId, caregiverPermissions, caregiverId } = ctx;

  // 🔒 实时权限验证：如果是 Caregiver 访问，每次都重新查询 Firestore
  if (caregiverPermissions && caregiverId) {
    const relationId = `${caregiverId}_${seniorProfileId}`;
    
    try {
      const relationDoc = await db.collection("caregiver_relations").doc(relationId).get();
      
      // 检查关系是否还存在且活跃
      if (!relationDoc.exists) {
        console.error(`[tool-call] Relation not found: ${relationId}`);
        return {
          error: "ACCESS_REVOKED",
          code: "RELATION_NOT_FOUND",
          timestamp: new Date().toISOString(),
          message: "The relationship no longer exists. All previous health data should be considered invalid."
        };
      }
      
      const liveData = relationDoc.data();
      if (liveData?.status !== 'active') {
        console.error(`[tool-call] Relation inactive: ${relationId}`);
        return {
          error: "ACCESS_REVOKED",
          code: "RELATION_INACTIVE",
          timestamp: new Date().toISOString(),
          message: "The senior has removed your access. All previous health data should be considered invalid."
        };
      }
      
      // 检查具体权限（实时数据）
      const liveCanViewHealthData = liveData?.canViewHealthData === true;
      const liveCanViewReminders = liveData?.canViewReminders === true;
      
      console.log(`[tool-call] Live permission check for ${relationId}:`, {
        canViewHealthData: liveCanViewHealthData,
        canViewReminders: liveCanViewReminders,
        toolRequesting: name
      });
      
      // 健康数据相关工具需要 canViewHealthData 权限
      if (name === "get_recent_health_records" || name === "get_recent_medication_logs") {
        if (!liveCanViewHealthData) {
          console.warn(`[tool-call] Live permission denied: ${name} requires canViewHealthData`);
          return {
            error: "ACCESS_REVOKED",
            code: "HEALTH_DATA_PERMISSION_DENIED",
            timestamp: new Date().toISOString(),
            message: "You no longer have permission to view health data. This access may have been recently revoked by the senior."
          };
        }
      }
      
      // 用药提醒相关工具需要 canViewReminders 权限
      if (name === "get_active_medication_reminders") {
        if (!liveCanViewReminders) {
          console.warn(`[tool-call] Live permission denied: ${name} requires canViewReminders`);
          return {
            error: "ACCESS_REVOKED",
            code: "REMINDERS_PERMISSION_DENIED",
            timestamp: new Date().toISOString(),
            message: "You no longer have permission to view medication reminders. This access may have been recently revoked."
          };
        }
      }
      
    } catch (error) {
      console.error(`[tool-call] Permission check failed:`, error);
      return {
        error: "PERMISSION_CHECK_FAILED",
        code: "FIRESTORE_ERROR",
        timestamp: new Date().toISOString(),
        message: "Unable to verify permissions at this time."
      };
    }
  }

  switch (name) {
    case "get_recent_health_records": {
      const limit = clampInt(args?.limit, 3, 1, 15);
      const days = args?.days == null ? null : clampInt(args?.days, 0, 1, 30);

      // Detect stored type of recordedAt so range filters match Firestore field type.
      // (If the field is stored as a number millis like 1764190507409, comparing with Timestamp would return empty.)
      const baseQuery: FirebaseFirestore.Query = db
        .collection("health_records")
        .where("seniorId", "==", seniorProfileId)
        .orderBy("recordedAt", "desc");

      let recordedAtKind: RecordedAtKind = "unknown";
      let numericUnit: NumericEpochUnit | null = null;
      try {
        const probe = await baseQuery.limit(1).get();
        const probeValue = probe.docs[0]?.data()?.recordedAt;
        recordedAtKind = detectRecordedAtKind(probeValue);

        if (recordedAtKind === "number" && typeof probeValue === "number" && Number.isFinite(probeValue)) {
          numericUnit = detectNumericEpochUnit(probeValue);
        }
      } catch (e) {
        console.warn("[tool] get_recent_health_records probe failed", { seniorProfileId, error: String(e) });
      }

      let q: FirebaseFirestore.Query = db
        .collection("health_records")
        .where("seniorId", "==", seniorProfileId);

      if (days != null && days > 0) {
        const startMs = Date.now() - days * 24 * 60 * 60 * 1000;
        if (recordedAtKind === "number") {
          const unit = numericUnit ?? "ms";
          const startValue = unit === "ms" ? startMs : Math.floor(startMs / 1000);
          q = q.where("recordedAt", ">=", startValue);
        } else if (recordedAtKind === "timestamp") {
          q = q.where("recordedAt", ">=", admin.firestore.Timestamp.fromMillis(startMs));
        } else {
          console.warn("[tool] get_recent_health_records days filter skipped due to recordedAt type", {
            seniorProfileId,
            recordedAtKind,
          });
        }
      }

      const snap = await q.orderBy("recordedAt", "desc").limit(limit).get();

      const records = snap.docs.map((d) => {
        const data = d.data() as any;
        return {
          recordedAt: toIsoStringOrNull(data.recordedAt),
          systolic: data.systolic ?? null,
          diastolic: data.diastolic ?? null,
          heartRate: data.heartRate ?? null,
          type: data.type ?? null,
        };
      });
      console.log(`[tool] get_recent_health_records returned ${records.length}`, { seniorProfileId });
      return { 
        seniorProfileId, 
        records,
        metadata: {
          retrievedAt: new Date().toISOString(),
          dataFreshness: "realtime",
          permissionStatus: "authorized",
          source: "firestore"
        }
      };
    }

    case "get_active_medication_reminders": {
      const limit = clampInt(args?.limit, 5, 1, 10);

      const snap = await db
        .collection("reminders")
        .where("seniorId", "==", seniorProfileId)
        .where("status", "==", "ACTIVE")
        .orderBy("createdAt", "desc")
        .limit(limit)
        .get();

      const reminders = snap.docs.map((d) => {
        const data = d.data() as any;
        return {
          id: d.id,
          name: data.name ?? "",
          dosage: data.dosage ?? null,
          unit: data.unit ?? null,
          instruction: data.instruction ?? null,
          frequency: data.frequency ?? null,
          timeSlots: normalizeTimeSlots(data.timeSlots),
          startDate: toIsoStringOrNull(data.startDate),
          endDate: toIsoStringOrNull(data.endDate),
          status: data.status ?? null,
        };
      });
      console.log(`[tool] get_active_medication_reminders returned ${reminders.length}`, { seniorProfileId });
      return { 
        seniorProfileId, 
        reminders,
        metadata: {
          retrievedAt: new Date().toISOString(),
          dataFreshness: "realtime",
          permissionStatus: "authorized"
        }
      };
    }

    case "get_recent_medication_logs": {
      const limit = clampInt(args?.limit, 5, 1, 10);

      const snap = await db
        .collection("medication_logs")
        .where("seniorId", "==", seniorProfileId)
        .orderBy("createdAt", "desc")
        .limit(limit)
        .get();

      // Collect unique reminder IDs for batch lookup
      const reminderIds = new Set<string>();
      snap.docs.forEach((d) => {
        const reminderId = d.data().reminderId;
        if (reminderId) reminderIds.add(reminderId);
      });

      // Batch fetch reminder names
      const reminderMap = new Map<string, string>();
      if (reminderIds.size > 0) {
        const reminderSnap = await db
          .collection("reminders")
          .where("__name__", "in", Array.from(reminderIds))
          .select("name")
          .get();
        reminderSnap.docs.forEach((d) => {
          reminderMap.set(d.id, d.data().name ?? "Unknown");
        });
      }

      const logs = snap.docs.map((d) => {
        const data = d.data() as any;
        const reminderId = data.reminderId ?? null;
        return {
          id: d.id,
          medicationName: reminderId ? reminderMap.get(reminderId) ?? "Unknown" : null,
          scheduledTime: toIsoStringOrNull(data.scheduledTime),
          takenTime: toIsoStringOrNull(data.takenTime),
          status: data.status ?? null,
        };
      });
      console.log(`[tool] get_recent_medication_logs returned ${logs.length}`, { seniorProfileId });
      return { seniorProfileId, logs };
    }

    case "get_linked_caregivers": {
      const limit = clampInt(args?.limit, 5, 1, 10);

      const snap = await db
        .collection("caregiver_relations")
        .where("seniorId", "==", seniorProfileId)
        .where("status", "==", "active")
        .orderBy("createdAt", "desc")
        .limit(limit)
        .get();

      const caregivers = snap.docs.map((d) => {
        const data = d.data() as any;
        return {
          caregiverId: data.caregiverId ?? null,
          caregiverName: data.caregiverName ?? null,
          relationship: data.relationship ?? null,
        };
      });
      console.log(`[tool] get_linked_caregivers returned ${caregivers.length}`, { 
        seniorProfileId, 
        caregivers: caregivers.length > 0 ? caregivers : "empty array" 
      });
      return { seniorProfileId, caregivers };
    }

    default:
      return { error: `Unknown tool: ${name}` };
  }
}

export async function resolveSeniorProfileForUserId(
  userId: string
): Promise<{ seniorProfileId: string; allowAiReadPersonalData: boolean }>
{
  const db = admin.firestore();
  const profiles = db.collection("senior_profiles");

  // NOTE: Some projects store senior profile docs under an SNR-XXXX id, with a `userId` field
  // pointing to the Firebase Auth UID. Others may store docs directly under `{uid}`.
  // We prefer the `where userId == uid` doc as it matches the SNR-id scheme used by the app.
  const byUserIdSnap = await profiles.where("userId", "==", userId).limit(1).get();
  const byUserIdDoc = byUserIdSnap.docs[0] ?? null;

  const byUidDoc = await profiles.doc(userId).get();

  if (byUserIdDoc && byUidDoc.exists && byUserIdDoc.id !== byUidDoc.id) {
    console.warn("[privacy] Conflicting senior_profiles docs for userId", {
      userId,
      byUserIdDocId: byUserIdDoc.id,
      byUidDocId: byUidDoc.id,
      byUserIdAllowAiReadPersonalData: (byUserIdDoc.data() as any)?.allowAiReadPersonalData,
      byUidAllowAiReadPersonalData: (byUidDoc.data() as any)?.allowAiReadPersonalData,
    });
  }

  const profileDoc = byUserIdDoc ?? (byUidDoc.exists ? byUidDoc : null);

  const allowAiReadPersonalData = profileDoc
    ? ((profileDoc.data()?.allowAiReadPersonalData ?? true) as boolean)
    : true;

  // Prefer doc id as the canonical profile id (often SNR-XXXX...). Fallback to userId.
  const seniorProfileId = profileDoc ? profileDoc.id : userId;

  return { seniorProfileId, allowAiReadPersonalData };
}
