import * as admin from "firebase-admin";

/**
 * One-off migration script.
 *
 * Deletes the legacy Firestore field `allowAiReadHealthData` from all documents
 * in the `senior_profiles` collection.
 *
 * Prereqs (local run):
 * - Set GOOGLE_APPLICATION_CREDENTIALS to a service-account JSON that has access
 *   to Firestore in the target Firebase project.
 *
 * Run:
 * - npm run build
 * - node lib/scripts/removeAllowAiReadHealthData.js
 */

const COLLECTION = "senior_profiles";
const LEGACY_FIELD = "allowAiReadHealthData";

async function main() {
  if (admin.apps.length === 0) {
    admin.initializeApp({
      credential: admin.credential.applicationDefault(),
    });
  }

  const db = admin.firestore();

  console.log(`[migration] scanning collection: ${COLLECTION}`);

  let lastDocId: string | null = null;
  let scanned = 0;
  let updated = 0;

  while (true) {
    let query = db
      .collection(COLLECTION)
      .orderBy(admin.firestore.FieldPath.documentId())
      .limit(400);

    if (lastDocId) {
      query = query.startAfter(lastDocId);
    }

    const snap = await query.get();
    if (snap.empty) break;

    const batch = db.batch();
    let batchOps = 0;

    for (const doc of snap.docs) {
      scanned += 1;
      lastDocId = doc.id;

      const data = doc.data();
      if (Object.prototype.hasOwnProperty.call(data, LEGACY_FIELD)) {
        batch.update(doc.ref, {
          [LEGACY_FIELD]: admin.firestore.FieldValue.delete(),
        });
        batchOps += 1;
      }
    }

    if (batchOps > 0) {
      await batch.commit();
      updated += batchOps;
      console.log(
        `[migration] batch committed: removed ${batchOps} fields (scanned=${scanned}, updated=${updated})`
      );
    } else {
      console.log(`[migration] batch scanned: ${snap.size} docs (scanned=${scanned}, updated=${updated})`);
    }

    if (snap.size < 400) break;
  }

  console.log(`[migration] done. scanned=${scanned}, updated=${updated}`);
}

main().catch((err) => {
  console.error("[migration] failed:", err);
  process.exitCode = 1;
});
