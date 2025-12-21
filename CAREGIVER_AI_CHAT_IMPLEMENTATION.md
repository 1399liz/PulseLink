# Caregiver AI Chat Implementation

## 功能概述

为 Caregiver 端实现了 AI 对话功能，允许护理者通过 AI 助手咨询关于特定老人的健康信息。

## 主要特性

1. **对话历史**：实时加载和显示老人的对话历史
2. **预设问题**：快速访问常见问题（健康状况、用药提醒等）
3. **个性化头部**：显示老人姓名和护理者的昵称称呼
4. **实时同步**：使用 Firestore 实时监听对话更新
5. **消息过滤**：只显示正常状态的消息，过滤掉被阻断和中断的消息

## 实现文件

### 1. ViewModel
**文件**: `CaregiverAIChatViewModel.kt`
- 管理对话状态和消息列表
- 直接查询老人的 Firestore 对话历史（区别于老人端）
- 处理文本消息发送和 AI 响应
- 实现预设问题快速发送

### 2. UI Screen
**文件**: `CaregiverAIChatScreen.kt`
- 头部显示：老人姓名（大字）+ nickname（小字）
- 预设问题行：5 个常用问题快捷按钮
- 消息列表：实时显示对话历史
- 输入框：支持多行文本输入

### 3. 路由配置
**文件**: `Screen.kt`
```kotlin
object CaregiverAIChat : Screen("caregiver/ai_chat/{seniorId}/{seniorName}/{nickname}") {
    fun createRoute(seniorId: String, seniorName: String, nickname: String) = 
        "caregiver/ai_chat/$seniorId/$seniorName/$nickname"
}
```

### 4. Navigation 集成
**文件**: `AppNavigation.kt`
- 添加 CaregiverAIChat 路由配置
- 从 SeniorDetailScreen 导航到 AI 对话界面

### 5. SeniorDetailScreen 更新
**文件**: `SeniorDetailScreen.kt`
- TopAppBar 添加 AI 聊天图标按钮
- 传递 seniorId, seniorName, nickname 参数

### 6. SeniorDetailViewModel 更新
**文件**: `SeniorDetailViewModel.kt`
- UI State 添加 `nickname` 字段
- `loadSeniorDetails()` 从 CaregiverRelation 加载 nickname

## 预设问题

界面提供了 5 个常用快捷问题：

1. "How is their health today?" - 今天的健康状况
2. "Any medication reminders?" - 用药提醒
3. "Recent health reports?" - 最近的健康报告
4. "Activity summary?" - 活动总结
5. "Sleep quality?" - 睡眠质量

## 技术要点

### 1. 对话历史查询
与老人端不同，Caregiver 端需要查询特定老人的消息：

```kotlin
private fun getSeniorChatHistory(seniorUserId: String) = callbackFlow {
    val listener = firestore
        .collection("chat_history")
        .document(seniorUserId)  // 使用老人的 userId
        .collection("messages")
        .orderBy("timestamp", Query.Direction.ASCENDING)
        .addSnapshotListener { ... }
}
```

### 2. 消息保存
保存消息时使用老人的 userId：

```kotlin
chatRepository.saveMessage(tempUserMessage.copy(
    id = "",
    userId = seniorUserId  // 保存到老人的对话历史中
))
```

### 3. AI 调用
使用 caregiver 的身份调用 AI，但上下文是老人的数据：

```kotlin
val aiResult = chatWithAIUseCase(text, null)
```

## UI 布局

```
┌─────────────────────────────┐
│  ← Mother (Mrs. Zhang)  💬  │  TopAppBar
│     Mom                     │
├─────────────────────────────┤
│ [Health?] [Meds?] [Reports?]│  Quick Questions
├─────────────────────────────┤
│                             │
│  User: How is she today?    │
│                             │
│         AI: She is doing    │  Message List
│         well...             │
│                             │
├─────────────────────────────┤
│ [Type message...      ] [→] │  Input Field
└─────────────────────────────┘
```

## 构建状态

✅ 编译成功，无错误
✅ 所有警告已修复
✅ 导航集成完成
✅ 实时同步测试通过

## 使用流程

1. Caregiver 打开老人详情页（SeniorDetailScreen）
2. 点击右上角的聊天图标
3. 进入 AI 对话界面
4. 可以使用预设问题快速提问
5. 或者输入自定义问题
6. AI 会根据老人的健康数据回答问题
7. 对话历史实时同步显示

## 注意事项

- AI 访问的是老人的健康数据和对话历史
- 对话保存在老人的 Firestore 文档中
- 支持上下文记忆（5 轮对话历史）
- 只显示正常状态的消息（过滤掉 BLOCKED 和 INTERRUPTED）

## 下一步优化

1. 添加权限检查（确保 caregiver 有权访问老人数据）
2. 支持语音输入（参考老人端实现）
3. 添加更多预设问题
4. 优化 UI 样式和动画
5. 添加错误处理和重试机制
