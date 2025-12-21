# Caregiver AI Chat 权限问题修复

## 问题描述

点击 CareChatScreen 中的老人卡片时，应用崩溃并抛出 Firestore 权限错误：
```
PERMISSION_DENIED: Missing or insufficient permissions.
```

## 根本原因

有两个问题：

### 1. Firestore 规则问题
原始的 `chat_history` 规则只允许 userId 本人访问：
```rules
match /chat_history/{userId}/{document=**} {
  allow read, write: if isOwner(userId);
}
```

Caregiver 没有权限读取老人的聊天历史。

### 2. 参数传递问题
- `LovedOne.id` 是 senior profile ID（格式：SNR-xxx）
- `chat_history` 使用的是 Firebase Auth UID
- ViewModel 需要先查询 `senior_profiles` 获取 `userId`，然后再查询聊天历史

## 解决方案

### 1. 更新 Firestore 规则

**文件**: `firestore.rules`

添加了 caregiver 读取权限：
```rules
match /chat_history/{userId}/{document=**} {
  function isSeniorWithActiveCaregiver() {
    // 检查当前用户是否是有权限访问此老人的护理者
    return exists(/databases/$(database)/documents/caregiver_relations/$(request.auth.uid + '_' + userId))
        && get(/databases/$(database)/documents/caregiver_relations/$(request.auth.uid + '_' + userId)).data.status == 'active';
  }
  
  // 读取：用户自己 或 有 active 关系的护理者
  allow read: if isAuthenticated() && (
    isOwner(userId)  // 老人自己
    || isSeniorWithActiveCaregiver()  // 有权限的护理者
  );
  
  // 写入：只有用户自己
  allow write: if isOwner(userId);
}
```

**关键点**：
- Caregiver 可以读取他们有 active relation 的老人的聊天历史
- 通过 `caregiver_relations/{caregiverId}_{userId}` 检查关系
- 只有老人自己可以写入聊天记录

### 2. 修改 CaregiverAIChatViewModel

**文件**: `CaregiverAIChatViewModel.kt`

#### 更改 1: 添加两阶段查询

```kotlin
fun initialize(seniorProfileId: String) {
    viewModelScope.launch {
        // 1. 先获取 senior profile，找到对应的 userId
        val profileDoc = firestore
            .collection("senior_profiles")
            .document(seniorProfileId)
            .get()
            .await()
        
        val seniorUserId = profileDoc.getString("userId")
        
        // 2. 使用 userId 加载聊天历史
        getSeniorChatHistory(seniorUserId).collect { messages ->
            // ...
        }
    }
}
```

#### 更改 2: 更新 UI State

```kotlin
data class CaregiverAIChatUiState(
    val seniorProfileId: String = "",  // SNR-xxx 格式
    val seniorUserId: String = "",      // Firebase Auth UID
    val messages: List<ChatMessage> = emptyList(),
    // ...
)
```

#### 更改 3: 添加导入

```kotlin
import kotlinx.coroutines.tasks.await
```

## 数据流程

```
用户点击老人卡片
    ↓
传递 seniorProfileId (SNR-xxx)
    ↓
CaregiverAIChatViewModel.initialize()
    ↓
查询 senior_profiles/{profileId}
    ↓
获取 userId (Firebase Auth UID)
    ↓
查询 chat_history/{userId}/messages
    ↓
Firestore 规则检查:
  - 是否有 active relation?
  - caregiver_relations/{caregiverId}_{userId} 存在且 status == 'active'?
    ↓
允许读取聊天历史
```

## 权限检查逻辑

Firestore 规则会验证：
1. 用户已登录 (`isAuthenticated()`)
2. 以下任一条件：
   - 用户是老人本人 (`isOwner(userId)`)
   - 用户是有 active relation 的 caregiver

对于 caregiver，检查：
```
caregiver_relations/{currentUserId}_{seniorUserId}
```
文档存在且 `status == 'active'`

## 注意事项

### 限制
- 老人必须已经注册并有 Firebase Auth UID
- 如果老人档案 `userId` 为空，会显示友好错误消息："Senior account not linked yet"

### 安全性
- 只有有 active relation 的 caregiver 可以读取聊天历史
- pending 或 rejected 的关系无权访问
- 写入权限仍然只限于老人本人

## 测试步骤

1. 部署 Firestore 规则：
   ```bash
   firebase deploy --only firestore:rules
   ```

2. 构建并安装 Android 应用：
   ```bash
   .\gradlew assembleDebug
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

3. 测试流程：
   - 以 caregiver 身份登录
   - 进入 Chat 界面
   - 点击任意老人卡片
   - 应该成功进入 AI 对话界面
   - 查看对话历史

## 已部署

✅ Firestore 规则已部署
✅ Android 应用已构建成功
✅ 权限错误已修复
