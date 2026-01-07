# 老人端注销账号按钮使用说明

## 📍 按钮位置

**删除账号按钮已添加到老人端设置界面！**

### 导航路径
```
老人端首页 → 右下角 "Settings" → 滚动到底部 → "Account Management" 区域
```

---

## 🎨 UI 布局

### 设置页面结构（从上到下）

```
┌─────────────────────────────────────────┐
│  Settings (顶部栏)                      │
├─────────────────────────────────────────┤
│                                          │
│  📱 Display                              │
│  ├─ Font Size 选择器                    │
│  └─ (Standard / Large / Extra Large)    │
│                                          │
│  🔒 Account Security                     │
│  ├─ New Password 输入框                 │
│  ├─ Confirm Password 输入框             │
│  └─ Change Password 按钮                │
│                                          │
│  🛡️ Privacy & Data                       │
│  ├─ Allow AI to read personal info ✓    │
│  ├─ Share Data with Caregiver ✓         │
│  │   ├─ Health Data ✓                   │
│  │   └─ Reminder Data ✓                 │
│  └─ 🗑️ Clear Chat History (红色卡片)    │
│                                          │
│  👤 Account Management  ← 新增部分！    │
│  └─ 🗑️ Delete Account (红色卡片)        │
│      [显示错误信息（如有）]              │
│                                          │
└─────────────────────────────────────────┘
```

---

## 🔴 删除账号按钮样式

### 视觉特征
- **颜色**: 浅红色背景 (`#FEE2E2`)
- **图标**: 🗑️ `DeleteForever` (红色 `#DC2626`)
- **文字**: "Delete Account" (红色加粗)
- **位置**: 页面最底部，独立的 "Account Management" 区域

---

## 💬 确认对话框

点击 "Delete Account" 按钮后会弹出确认对话框：

```
┌─────────────────────────────────────────┐
│                                          │
│            ⚠️ (警告图标)                 │
│                                          │
│        Delete Account?                   │
│                                          │
│  This will permanently delete your       │
│  account and all associated data.        │
│  This action cannot be undone.           │
│                                          │
│  ⚠️ You must ensure all caregivers      │
│  have removed you from their list        │
│  first.                                  │
│                                          │
│  ┌─────────────────────────────────┐   │
│  │  Delete Permanently (红色)       │   │
│  └─────────────────────────────────┘   │
│                                          │
│  ┌─────────────────────────────────┐   │
│  │  Cancel (灰色)                   │   │
│  └─────────────────────────────────┘   │
│                                          │
└─────────────────────────────────────────┘
```

---

## 🔄 操作流程

### 正常删除流程
```
1. 老人端登录
   ↓
2. 点击右下角 "Settings" 进入设置页面
   ↓
3. 滚动到底部找到 "Account Management" 区域
   ↓
4. 点击红色的 "Delete Account" 卡片
   ↓
5. 阅读确认对话框的警告信息
   ↓
6. 点击 "Delete Permanently" 按钮
   ↓
7. 显示加载动画（按钮变成圆圈）
   ↓
8. 删除成功后自动跳转到登录页面
```

---

## ⚠️ 错误处理

### 1. 仍有活跃护理者关联
如果老人账号仍然被护理者关联，删除会失败，显示错误信息：

```
┌─────────────────────────────────────────┐
│  Account Management                      │
│  └─ 🗑️ Delete Account                   │
│                                          │
│  ❌ Cannot delete account: 2            │
│  caregivers still linked. Please         │
│  ask them to remove you first.           │
└─────────────────────────────────────────┘
```

**解决方法**: 
1. 通知所有护理者（儿女）在他们的APP中删除你的档案
2. 等待所有护理者解除关联后再尝试删除

### 2. 网络错误
```
❌ Failed to delete account: Network error
```

### 3. 未登录
```
❌ Please log in first
```

---

## 🛡️ 安全机制

### 前置检查
- ✅ 必须是已登录的 SENIOR 角色用户
- ✅ 后端验证是否还有活跃护理者
- ✅ 使用 Cloud Function 保证原子性删除

### 删除范围
删除成功后，以下数据将被**永久删除**：
- ✅ Firebase Authentication 账户
- ✅ `users/{uid}` 用户文档
- ✅ `senior_profiles/{seniorId}` 老人档案
- ✅ 所有 `caregiver_relations` 护理关系记录

**注意**: 此操作不可撤销！

---

## 🧪 测试步骤

### 准备工作
1. 确保已部署 Cloud Functions：
   ```bash
   cd functions
   npm run build
   firebase deploy --only functions:deleteSeniorAccountSelf
   ```

2. 确保老人账号**没有活跃的护理者**关联

### 测试流程
```
1. 老人端登录 ✅
2. 进入 Settings → 滚动到底部 ✅
3. 看到 "Account Management" 区域 ✅
4. 看到红色的 "Delete Account" 按钮 ✅
5. 点击按钮 → 弹出确认对话框 ✅
6. 点击 "Delete Permanently" ✅
7. 看到加载动画 ✅
8. 删除成功 → 自动跳转到登录页 ✅
```

---

## 🎯 快速定位

### 文件位置
- **UI 界面**: [SettingsScreen.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsScreen.kt#L157-L199)
- **确认对话框**: [SettingsScreen.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsScreen.kt#L343-L450)
- **ViewModel 逻辑**: [SettingsViewModel.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsViewModel.kt#L298-L348)
- **导航配置**: [AppNavigation.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\nav\AppNavigation.kt#L293-L303)

---

## 📸 视觉预览

### 删除账号按钮（卡片式）
```
┌─────────────────────────────────────────┐
│                                          │
│     🗑️  Delete Account                  │
│    (红色图标 + 红色文字 + 浅红背景)      │
│                                          │
└─────────────────────────────────────────┘
```

### 加载状态
```
┌─────────────────────────────────────────┐
│                                          │
│            ⭕ (旋转的加载圈)             │
│                                          │
└─────────────────────────────────────────┘
```

---

## ✅ 功能清单

- [x] UI 按钮已添加（Account Management 区域）
- [x] 确认对话框（带警告信息）
- [x] 加载状态（按钮显示圆圈动画）
- [x] 错误提示（显示在按钮下方）
- [x] 成功后自动导航到登录页
- [x] LaunchedEffect 监听删除成功状态
- [x] 导航配置完整（清空返回栈）

---

## 🔧 自定义配置

如需修改按钮样式或文本，可编辑以下部分：

### 修改按钮颜色
```kotlin
colors = CardDefaults.cardColors(
    containerColor = Color(0xFFFEE2E2)  // 背景色
)

tint = Color(0xFFDC2626)  // 图标和文字颜色
```

### 修改警告文本
```kotlin
Text(
    text = "⚠️ You must ensure all caregivers have removed you from their list first.",
    // ...
)
```

### 修改按钮文本
```kotlin
Text(text = "Delete Account")  // 按钮标题
Text(text = "Delete Permanently")  // 确认按钮
```

---

## 🆘 常见问题

### Q: 为什么看不到删除账号按钮？
A: 滚动到设置页面的**最底部**，在 "Privacy & Data" 区域下方。

### Q: 点击删除后没有反应？
A: 检查网络连接和 Cloud Functions 是否已部署。

### Q: 删除失败提示 "caregivers still linked"？
A: 需要先让所有护理者在他们的APP中删除你的档案。

### Q: 删除成功后能恢复吗？
A: **不能**！这是永久删除，无法恢复。

---

现在你可以在老人端设置界面的底部找到删除账号按钮了！🎉
