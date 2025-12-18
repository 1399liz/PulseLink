/**
 * Cloud Function for deleting user account with admin privileges
 * 
 * 支持两种角色的账户删除：
 * 1. SENIOR (老人): 删除 caregiver_relations + users + senior_profiles + authentication
 * 2. CAREGIVER (子女): 删除 caregiver_relations + users + authentication
 */

import * as admin from "firebase-admin";
import { HttpsError, onCall } from "firebase-functions/v2/https";

/**
 * 删除用户账户（支持 SENIOR 和 CAREGIVER 两种角色）
 */
export const deleteUserAccount = onCall(
  {
    timeoutSeconds: 60,
    memory: "256MiB",
  },
  async (request) => {
    // 验证用户已登录
    console.log("=== deleteUserAccount Cloud Function called ===");
    console.log("Request auth:", request.auth ? `uid=${request.auth.uid}` : "No auth");
    console.log("Request data:", JSON.stringify(request.data));
    
    if (!request.auth) {
      console.error("Authentication failed: No request.auth");
      throw new HttpsError("unauthenticated", "用户未登录");
    }

    const uid = request.auth.uid;
    const db = admin.firestore();

    try {
      console.log(`[Step 1] 开始删除账户: uid=${uid}`);

      // 1. 从 users 表获取用户角色
      console.log(`[Step 2] 查询 users 集合中的用户文档: users/${uid}`);
      const userDoc = await db.collection("users").doc(uid).get();
      
      if (!userDoc.exists) {
        console.error(`[Error] users/${uid} 不存在`);
        throw new HttpsError("not-found", "用户不存在");
      }

      const userData = userDoc.data();
      const role = userData?.role as string | undefined;

      console.log(`[Step 3] 用户角色: ${role}`);

      // 2. 删除 caregiver_relations（两种角色都需要）
      let deletedRelations = 0;
      if (role === "SENIOR") {
        // 老人端：删除所有 seniorId 为该用户 UID 的关系
        console.log(`[Step 4] 删除老人关系: 查询 caregiver_relations where seniorId==${uid}`);
        const relationsQuery = db
          .collection("caregiver_relations")
          .where("seniorId", "==", uid);
        const relationsSnapshot = await relationsQuery.get();

        console.log(`[Step 4] 找到 ${relationsSnapshot.size} 条关系记录`);
        const batch = db.batch();
        relationsSnapshot.docs.forEach((doc) => {
          console.log(`  - 删除关系: ${doc.id}`);
          batch.delete(doc.ref);
        });
        await batch.commit();
        deletedRelations = relationsSnapshot.size;

        console.log(`[Step 4] 删除了 ${deletedRelations} 条老人关系记录`);
      } else if (role === "CAREGIVER") {
        // 子女端：删除所有 caregiverId 为该用户 UID 的关系
        console.log(`[Step 4] 删除子女关系: 查询 caregiver_relations where caregiverId==${uid}`);
        const relationsQuery = db
          .collection("caregiver_relations")
          .where("caregiverId", "==", uid);
        const relationsSnapshot = await relationsQuery.get();

        console.log(`[Step 4] 找到 ${relationsSnapshot.size} 条关系记录`);
        const batch = db.batch();
        relationsSnapshot.docs.forEach((doc) => {
          console.log(`  - 删除关系: ${doc.id}`);
          batch.delete(doc.ref);
        });
        await batch.commit();
        deletedRelations = relationsSnapshot.size;

        console.log(`[Step 4] 删除了 ${deletedRelations} 条子女关系记录`);
      } else {
        console.log(`[Step 4] 未知角色 '${role}', 跳过关系删除`);
      }

      // 3. 如果是老人端，删除 senior_profiles 表
      if (role === "SENIOR") {
        console.log(`[Step 5] 删除老人档案: 查询 senior_profiles where userId==${uid}`);
        const profilesQuery = db
          .collection("senior_profiles")
          .where("userId", "==", uid);
        const profilesSnapshot = await profilesQuery.get();

        console.log(`[Step 5] 找到 ${profilesSnapshot.size} 个老人档案`);
        const batch = db.batch();
        profilesSnapshot.docs.forEach((doc) => {
          console.log(`  - 删除档案: ${doc.id}`);
          batch.delete(doc.ref);
        });
        await batch.commit();

        console.log(`[Step 5] 删除了 ${profilesSnapshot.size} 个老人档案`);
      } else {
        console.log(`[Step 5] 非老人角色，跳过档案删除`);
      }

      // 4. 删除 users 表记录
      console.log(`[Step 6] 删除 users 记录: users/${uid}`);
      await db.collection("users").doc(uid).delete();
      console.log(`[Step 6] 删除了 users 记录: ${uid}`);

      // 5. 删除 Firebase Authentication 账户
      console.log(`[Step 7] 删除 Firebase Auth 账户: ${uid}`);
      await admin.auth().deleteUser(uid);
      console.log(`[Step 7] 删除了 Firebase Auth 账户: ${uid}`);

      console.log(`[Success] 账户删除完成`);
      return {
        success: true,
        message: `成功删除 ${role === "SENIOR" ? "老人" : "子女"} 账户`,
        deletedRelations,
        role,
      };
    } catch (error: unknown) {
      console.error("=== 删除账户失败 ===");
      console.error("Error type:", error?.constructor?.name);
      console.error("Error details:", error);
      
      if (error instanceof Error) {
        console.error("Error message:", error.message);
        console.error("Error stack:", error.stack);
      }

      if (error instanceof HttpsError) {
        console.error("HttpsError code:", error.code);
        throw error;
      }

      const message = error instanceof Error ? error.message : "未知错误";
      throw new HttpsError("internal", `删除账户失败: ${message}`);
    }
  }
);
