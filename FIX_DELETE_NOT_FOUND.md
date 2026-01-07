# 修复老人端删除账号 NOT_FOUND 错误

## 🐛 问题诊断

**错误信息**: `Failed to delete account: NOT_FOUND`

**根本原因**: 
1. 老账号可能是通过旧版本创建的，没有在 `users` 集合中创建文档
2. `users` 文档中的 `seniorId` 字段可能为空
3. Auth UID 和 Firestore 文档 ID 不匹配

---

## ✅ 修复方案

### 后端修复（Cloud Functions）

已对 `deleteSeniorAccountSelf` 函数进行以下改进：

#### 1. 兼容性处理
```typescript
// 如果 users 文档不存在，尝试通过 senior_profiles 查找
if (!userDoc.exists) {
    const profilesSnapshot = await db.collection("senior_profiles")
        .where("userId", "==", uid)
        .limit(1)
        .get();
    
    if (!profilesSnapshot.empty) {
        seniorId = profilesSnapshot.docs[0].id;
        // 继续执行删除逻辑
    }
}
```

#### 2. seniorId 查找优化
```typescript
// 如果 userData 中没有 seniorId，通过 userId 反查
if (!seniorId) {
    const profilesSnapshot = await db.collection("senior_profiles")
        .where("userId", "==", uid)
        .limit(1)
        .get();
    
    if (!profilesSnapshot.empty) {
        seniorId = profilesSnapshot.docs[0].id;
    }
}
```

#### 3. 条件删除
```typescript
// 只删除存在的 users 文档
if (userDoc && userDoc.exists) {
    batch.delete(userDoc.ref);
    deletedUser = true;
}
```

#### 4. 详细日志
添加了完整的日志输出，方便排查问题：
- 用户 UID
- 角色信息
- seniorId 查找过程
- 删除操作详情

---

### 前端改进（Android）

#### 更友好的错误提示
```kotlin
when {
    e.message?.contains("NOT_FOUND", ignoreCase = true) == true ||
    e.message?.contains("not-found", ignoreCase = true) == true -> 
        "Account information not found. Please contact support."
    
    e.message?.contains("INTERNAL", ignoreCase = true) == true -> 
        "Server error. Please try again later or contact support."
    
    e.message?.contains("network", ignoreCase = true) == true -> 
        "Network error. Please check your connection and try again."
    
    // ... 其他错误情况
}
```

---

## 🚀 部署步骤

### 1. 部署 Cloud Functions

```bash
cd functions

# 编译 TypeScript
npm run build

# 部署更新后的函数
firebase deploy --only functions:deleteSeniorAccountSelf
```

**预期输出**:
```
✔  functions: Finished running predeploy script.
i  functions: updating function deleteSeniorAccountSelf...
✔  functions[deleteSeniorAccountSelf]: Successful update operation.
```

### 2. 验证部署

在 Firebase Console 中检查：
1. 打开 Firebase Console → Functions
2. 找到 `deleteSeniorAccountSelf`
3. 查看最新部署时间

---

## 🧪 测试步骤

### 测试场景 1: 新账号（有 users 文档）

```
1. 创建一个新的老人账号（使用 createSeniorAccount）
2. 确保没有活跃的护理者关联
3. 老人端登录
4. Settings → Account Management → Delete Account
5. 确认删除
6. 预期：成功删除，跳转到登录页
```

### 测试场景 2: 旧账号（可能没有 users 文档）

```
1. 使用旧版本创建的老人账号登录
2. Settings → Account Management → Delete Account
3. 确认删除
4. 预期：
   - 后端日志显示 "User document not found"
   - 后端日志显示 "Found senior profile via userId"
   - 成功删除，跳转到登录页
```

### 测试场景 3: 有活跃护理者

```
1. 老人账号仍被护理者关联
2. 尝试删除
3. 预期错误：
   "Cannot delete account: X caregivers still linked. 
    Please ask them to remove you first."
```

---

## 📋 检查清单

部署前检查：
- [ ] TypeScript 编译无错误 (`npm run build`)
- [ ] 函数通过 ESLint 检查
- [ ] 已备份重要数据

部署后检查：
- [ ] Firebase Console 显示函数已更新
- [ ] 函数日志正常（无启动错误）
- [ ] 测试新账号删除成功
- [ ] 测试旧账号删除成功（如有）

---

## 🔍 调试指南

### 查看后端日志

#### 方法 1: Firebase Console
```
Firebase Console → Functions → deleteSeniorAccountSelf → Logs
```

#### 方法 2: 命令行
```bash
firebase functions:log --only deleteSeniorAccountSelf --limit 50
```

### 关键日志信息

**成功删除**:
```
Senior self-deletion initiated by uid: abc123
User data found: { role: 'SENIOR', seniorId: 'SNR-XXXX' }
Found 2 relations to delete
Batch deleted: 2 relations, user doc, and profile for uid: abc123
Deleted Firebase Auth user: abc123
```

**兼容模式（无 users 文档）**:
```
Senior self-deletion initiated by uid: abc123
User document not found for uid: abc123
Found senior profile via userId: SNR-XXXX
Found 0 relations to delete
Batch deleted: 0 relations, and profile for uid: abc123
Deleted Firebase Auth user: abc123
```

**错误情况**:
```
Delete senior account self error: Error: NOT_FOUND
```

---

## ⚠️ 常见问题

### Q1: 部署后仍然显示 NOT_FOUND？

**检查项**:
1. 确认函数已部署成功（检查部署时间）
2. 等待 1-2 分钟让函数完全生效
3. 强制关闭 Android APP 并重新打开
4. 检查后端日志查看详细错误

### Q2: 显示 "User information not found. Please contact support."？

**原因**: 
- `users` 文档不存在
- `senior_profiles` 中也找不到对应的 `userId`

**解决方法**:
1. 检查 Firestore 中是否存在该用户的数据
2. 查看 `senior_profiles` 集合，确认 `userId` 字段是否正确
3. 如果数据完全丢失，需要手动清理 Auth 账户

### Q3: 删除成功但没有跳转到登录页？

**检查项**:
1. 确认 `onNavigateToLogin` 回调已正确传递
2. 检查 `LaunchedEffect` 是否正常触发
3. 查看 Android Logcat 是否有导航错误

---

## 📊 修改文件清单

### 后端（Cloud Functions）
- ✅ [functions/src/index.ts](d:/PulseLink/functions/src/index.ts)
  - 添加兼容性处理（查找 senior_profiles）
  - 优化 seniorId 查找逻辑
  - 条件删除 users 文档
  - 增强日志输出

### 前端（Android）
- ✅ [SettingsViewModel.kt](d:/PulseLink/app/src/main/java/com/alvin/pulselink/presentation/senior/settings/SettingsViewModel.kt)
  - 改进错误消息处理
  - 添加 NOT_FOUND 错误提示
  - 添加网络错误提示

---

## 🎯 下一步

1. **立即部署**: 运行 `firebase deploy --only functions:deleteSeniorAccountSelf`
2. **测试验证**: 使用测试账号验证删除功能
3. **监控日志**: 在生产环境监控函数日志，确保无异常
4. **用户通知**: 如有必要，通知用户重新尝试删除

---

## 💡 预防措施

为避免未来出现类似问题：

1. **统一账号创建流程**: 确保所有老人账号都通过 `createSeniorAccount` 创建
2. **数据完整性检查**: 定期检查 `users` 和 `senior_profiles` 的数据一致性
3. **迁移脚本**: 为旧数据创建 `users` 文档（可选）

---

**修复完成！现在请部署 Cloud Functions 并重新测试删除功能。**
