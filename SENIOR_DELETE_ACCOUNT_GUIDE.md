# 老人端注销账号功能实现指南

## 📋 功能概述

实现了老人端用户自主注销账号的完整全栈逻辑，包括后端 Cloud Functions 和 Android 客户端调用。

---

## 🔧 一、后端实现 (Cloud Functions)

### 新增函数：`deleteSeniorAccountSelf`

**位置**: `functions/src/index.ts`

### 功能特性

✅ **安全验证**
- 仅允许已登录用户操作
- 自动使用 `context.auth.uid`，无需客户端传递参数
- 验证用户角色必须是 `SENIOR`

✅ **前置条件检查**
- 检查是否还有活跃的护理者关联
- 如果有活跃护理者，拒绝删除并返回明确错误信息

✅ **原子性删除** (使用 Firestore Batch)
1. 删除所有 `caregiver_relations` 文档（包括非活跃的）
2. 删除 `senior_profiles/{seniorId}` 文档
3. 删除 `users/{uid}` 文档
4. 删除 Firebase Auth 账户

### 调用示例 (TypeScript/JavaScript)

```typescript
const functions = firebase.functions();
const result = await functions.httpsCallable('deleteSeniorAccountSelf')();

if (result.data.success) {
    console.log('Account deleted successfully');
    // 导航到登录页
} else {
    console.error('Deletion failed:', result.data.message);
}
```

### 返回数据结构

```json
{
    "success": true,
    "message": "Account deleted successfully",
    "deletedProfile": true,
    "deletedRelations": 2,
    "deletedUser": true,
    "deletedAuth": true
}
```

### 错误处理

| 错误类型 | HTTP 状态码 | 消息 |
|---------|------------|------|
| 未登录 | `unauthenticated` | "请先登录" |
| 角色不匹配 | `permission-denied` | "只有老人账号可以使用此功能" |
| 仍有护理者关联 | `failed-precondition` | "Cannot delete account: X caregivers still linked..." |
| 用户不存在 | `not-found` | "用户信息不存在" |
| 内部错误 | `internal` | "删除账户失败: ..." |

---

## 📱 二、Android 客户端实现

### 1. ViewModel 层

**位置**: `presentation/senior/settings/SettingsViewModel.kt`

#### 新增依赖注入

```kotlin
private val functions: FirebaseFunctions
```

#### 核心方法

```kotlin
fun deleteSeniorAccount() {
    viewModelScope.launch {
        _uiState.update { 
            it.copy(
                isDeletingAccount = true,
                accountDeletionError = null,
                accountDeletionSuccess = false
            ) 
        }

        try {
            val result = functions
                .getHttpsCallable("deleteSeniorAccountSelf")
                .call()
                .await()

            // 处理成功逻辑...
        } catch (e: Exception) {
            // 处理错误...
        }
    }
}
```

### 2. UI State 层

**位置**: `presentation/senior/settings/SettingsUiState.kt`

#### 新增状态字段

```kotlin
data class SettingsUiState(
    // ...其他字段
    val isDeletingAccount: Boolean = false,
    val accountDeletionSuccess: Boolean = false,
    val accountDeletionError: String? = null
)
```

---

## 🎨 三、UI 集成示例

### Compose UI 示例

```kotlin
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateToLogin: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    
    // 监听删除成功状态，自动导航
    LaunchedEffect(uiState.accountDeletionSuccess) {
        if (uiState.accountDeletionSuccess) {
            // 清除本地缓存、SharedPreferences 等
            onNavigateToLogin()
            viewModel.clearAccountDeletionSuccess()
        }
    }
    
    Column {
        // ...其他设置项
        
        // 删除账号按钮
        Button(
            onClick = { showDeleteDialog = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text("Delete Account")
        }
        
        // 显示错误信息
        uiState.accountDeletionError?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        
        // 加载指示器
        if (uiState.isDeletingAccount) {
            CircularProgressIndicator()
        }
    }
    
    // 确认对话框
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Account?") },
            text = { 
                Text(
                    "This will permanently delete your account and all associated data. " +
                    "This action cannot be undone."
                ) 
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSeniorAccount()
                        showDeleteDialog = false
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
```

---

## ⚠️ 重要注意事项

### 1. 删除限制

- ❌ **有活跃护理者时无法删除**：必须先让所有护理者解除关联
- ✅ **只有 SENIOR 角色可以调用**：Caregiver 不能使用此功能

### 2. 数据清理范围

已删除的数据：
- ✅ Firebase Auth 账户
- ✅ `users/{uid}` 文档
- ✅ `senior_profiles/{seniorId}` 文档
- ✅ 所有 `caregiver_relations` 文档

**未删除**的数据（需要根据业务需求决定）：
- ⚠️ `health_records` 记录（护理者可能需要保留）
- ⚠️ `chat_history` 聊天记录
- ⚠️ 云存储中的文件（头像、附件等）

### 3. 后续扩展建议

如需完全清理所有数据，可在 Cloud Function 中添加：

```typescript
// 删除健康记录
const healthRecordsSnapshot = await db.collection("health_records")
    .where("seniorId", "==", seniorId)
    .get();
healthRecordsSnapshot.docs.forEach(doc => batch.delete(doc.ref));

// 删除聊天历史
const chatHistoryRef = db.collection("chat_history").doc(uid);
const chatSnapshot = await chatHistoryRef.collection("messages").get();
chatSnapshot.docs.forEach(doc => batch.delete(doc.ref));
await batch.delete(chatHistoryRef);

// 删除云存储文件
const bucket = admin.storage().bucket();
await bucket.deleteFiles({ prefix: `seniors/${seniorId}/` });
```

---

## 🧪 测试流程

### 1. 正常删除流程

```
1. 老人登录 ✅
2. 确保没有活跃护理者关联 ✅
3. 点击"删除账号" ✅
4. 确认对话框 ✅
5. 调用云函数 ✅
6. 后端执行批量删除 ✅
7. 返回成功，导航到登录页 ✅
```

### 2. 错误场景测试

```
❌ 未登录用户调用 → "unauthenticated"
❌ Caregiver 角色调用 → "permission-denied"
❌ 仍有护理者关联 → "failed-precondition"
```

---

## 📦 部署步骤

### 1. 部署 Cloud Functions

```bash
cd functions
npm run build
firebase deploy --only functions:deleteSeniorAccountSelf
```

### 2. Android 端无需额外配置

确保已经依赖了 Firebase Functions SDK：

```kotlin
implementation("com.google.firebase:firebase-functions-ktx")
```

---

## 🔍 调试日志

### 后端日志

```
[INFO] Senior self-deletion initiated by uid: abc123
[INFO] Found 2 relations to delete
[INFO] Batch deleted: 2 relations, user doc, and profile for uid: abc123
[INFO] Deleted Firebase Auth user: abc123
```

### Android 日志

```kotlin
// ViewModel 中添加日志
Log.d("SettingsVM", "Deleting account...")
Log.d("SettingsVM", "Account deleted successfully")
```

---

## ✅ 完成清单

- [x] 后端 Cloud Function 实现
- [x] 原子性批量删除（Firestore Batch）
- [x] 安全验证（角色检查、前置条件）
- [x] Android ViewModel 调用逻辑
- [x] UI State 管理
- [x] 错误处理机制
- [ ] UI 界面实现（需根据具体设计添加）
- [ ] 单元测试
- [ ] 集成测试

---

## 📞 后续支持

如需添加更多功能：
- 软删除（标记为已删除而不是物理删除）
- 删除冷静期（30天内可恢复）
- 数据导出功能（GDPR 合规）

请参考现有代码结构进行扩展。
