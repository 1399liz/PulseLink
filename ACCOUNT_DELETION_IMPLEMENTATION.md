# 账户注销功能实现文档

## 概述
成功实现了老人端和子女端的账户注销功能,使用 Cloud Function 以 admin 权限删除用户数据。

## 实现的功能

### 1. Cloud Function (functions/src/deleteAccount.ts)
创建了 `deleteUserAccount` Cloud Function,支持两种角色的账户删除:

#### 老人端 (SENIOR) 删除:
- ✅ 删除 `caregiver_relations` 表中所有 `seniorId` 为该用户的记录
- ✅ 删除 `senior_profiles` 表中所有 `userId` 为该用户的记录
- ✅ 删除 `users` 表中的用户文档
- ✅ 删除 Firebase Authentication 账户 (使用 admin.auth().deleteUser())

#### 子女端 (CAREGIVER) 删除:
- ✅ 删除 `caregiver_relations` 表中所有 `caregiverId` 为该用户的记录
- ✅ 删除 `users` 表中的用户文档
- ✅ 删除 Firebase Authentication 账户 (使用 admin.auth().deleteUser())

### 2. 客户端实现

#### AuthRepositoryImpl.kt
修改了 `deleteAccount()` 方法:
- 调用 Cloud Function `deleteUserAccount`
- Cloud Function 自动从认证上下文获取用户 ID 和角色
- 无需客户端传递参数,更安全

#### Senior 端设置界面
在 `presentation/senior/settings/` 下:

**SettingsViewModel.kt**:
- 添加了 `DeleteAccountUseCase` 依赖
- 添加了 `deleteAccount(onSuccess: () -> Unit)` 方法
- 处理删除结果和错误信息

**SettingsScreen.kt**:
- 添加了 "Delete Account" 部分
- 包含警告信息列表
- 添加删除确认对话框
- 删除成功后导航到欢迎页面

**AppNavigation.kt**:
- 为 `SeniorSettings` 添加 `onAccountDeleted` 回调
- 删除成功后清除导航栈并返回欢迎页面

#### Caregiver 端设置界面
已经存在完整的删除账户功能:
- `CareSettingsViewModel.kt` 使用 `DeleteAccountUseCase`
- `CareSettingsScreen.kt` 包含删除 UI 和确认对话框
- `AppNavigation.kt` 已配置删除后导航

## 架构设计

遵循 MVVM 架构:
```
View (SettingsScreen)
  ↓
ViewModel (SettingsViewModel)
  ↓
UseCase (DeleteAccountUseCase)
  ↓
Repository (AuthRepository/AuthRepositoryImpl)
  ↓
Cloud Function (deleteUserAccount)
  ↓
Firebase Admin SDK (admin.auth().deleteUser())
```

## 安全性

1. **认证检查**: Cloud Function 验证用户已登录 (request.auth)
2. **角色识别**: 从 Firestore users 表获取用户角色
3. **原子性操作**: 使用 Firestore batch 确保数据一致性
4. **Admin 权限**: 只有 Cloud Function 能调用 admin.auth().deleteUser()
5. **无参数传递**: 客户端不传递敏感参数,由服务端从认证上下文获取

## 部署状态

✅ Cloud Function `deleteUserAccount` 已成功部署到 Firebase
- 部署命令: `firebase deploy --only functions:deleteUserAccount`
- 部署结果: Successful update operation
- 区域: us-central1

## 文件清单

### 新增文件:
- `functions/src/deleteAccount.ts` - Cloud Function 实现

### 修改文件:
- `functions/src/index.ts` - 导出 deleteUserAccount
- `app/src/main/java/com/alvin/pulselink/data/repository/AuthRepositoryImpl.kt` - 修改 deleteAccount 方法
- `app/src/main/java/com/alvin/pulselink/presentation/senior/settings/SettingsViewModel.kt` - 添加删除功能
- `app/src/main/java/com/alvin/pulselink/presentation/senior/settings/SettingsScreen.kt` - 添加删除 UI
- `app/src/main/java/com/alvin/pulselink/presentation/nav/AppNavigation.kt` - 添加删除回调

### 已存在文件:
- `app/src/main/java/com/alvin/pulselink/domain/usecase/DeleteAccountUseCase.kt` - 域层用例
- `app/src/main/java/com/alvin/pulselink/presentation/caregiver/settings/CareSettingsViewModel.kt` - 子女端 ViewModel
- `app/src/main/java/com/alvin/pulselink/presentation/caregiver/settings/CareSettingsScreen.kt` - 子女端 UI

## 测试建议

### 老人端测试:
1. 登录老人账户
2. 进入设置页面
3. 滚动到 "Delete Account" 部分
4. 点击 "Delete My Account" 按钮
5. 确认删除对话框
6. 验证:
   - 账户从 Firebase Authentication 中删除
   - users 表中的记录已删除
   - senior_profiles 表中的记录已删除
   - caregiver_relations 表中相关记录已删除
   - 自动返回欢迎页面

### 子女端测试:
1. 登录子女账户
2. 进入设置页面 (Settings)
3. 展开 "Delete Account" 部分
4. 点击 "Delete My Account" 按钮
5. 确认删除对话框
6. 验证:
   - 账户从 Firebase Authentication 中删除
   - users 表中的记录已删除
   - caregiver_relations 表中相关记录已删除
   - 自动返回欢迎页面

## 错误处理

Cloud Function 处理的错误情况:
- 用户未登录: 返回 `unauthenticated` 错误
- 用户不存在: 返回 `not-found` 错误
- 其他错误: 返回 `internal` 错误并记录详细日志

客户端错误处理:
- 显示错误消息在 UI 上
- 记录错误日志
- 保持用户在当前页面

## 注意事项

1. **不可逆操作**: 账户删除后无法恢复
2. **级联删除**: 删除账户会同时删除所有关联数据
3. **权限问题**: 确保 Cloud Function 有足够权限访问 Firestore 和 Authentication
4. **测试环境**: 建议先在测试环境验证功能

## 后续改进建议

1. 添加删除前的最后验证 (如输入密码)
2. 考虑软删除策略 (标记为已删除而非立即删除)
3. 添加删除操作日志记录
4. 实现账户删除的通知机制 (通知相关用户)
5. 添加删除冷静期 (延迟删除)
