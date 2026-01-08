# 头像显示和Caregiver编辑功能完善 - 实现总结

## 问题描述

用户发现两个问题：

1. **Senior端头像修改后不显示**：即使上传了自定义头像，Profile页面仍然只显示emoji
2. **Caregiver端编辑功能不完善**：
   - 修改名字不成功，没有反应
   - 没有头像上传功能

## 解决方案

### 1. 创建统一的头像获取函数 ✅

**文件**: `util/AvatarHelper.kt`

添加了新函数 `getDisplayAvatar()`:
```kotlin
/**
 * 统一的头像显示逻辑
 * @return Pair<Boolean, String> - (是否使用自定义头像, emoji或URL)
 * 
 * 逻辑：
 * 1. 如果有 customAvatarUrl，返回 true 和 URL
 * 2. 否则根据年龄和性别返回 false 和 emoji
 */
fun getDisplayAvatar(
    customAvatarUrl: String?,
    age: Int,
    gender: String,
    avatarType: String = ""
): Pair<Boolean, String>
```

**设计逻辑**:
- 优先使用自定义头像（如果存在customAvatarUrl）
- 否则根据年龄、性别和avatarType返回对应的emoji
- 返回Pair格式方便UI层判断显示方式

---

### 2. Senior端头像显示修复 ✅

#### A. ProfileUiState添加customAvatarUrl字段

**文件**: `presentation/senior/profile/ProfileUiState.kt`
```kotlin
data class ProfileUiState(
    // ... 其他字段
    val customAvatarUrl: String? = null,  // 自定义头像 URL
    // ...
)
```

#### B. ProfileViewModel加载customAvatarUrl

**文件**: `presentation/senior/profile/ProfileViewModel.kt`

在两个地方添加customAvatarUrl的更新：
- 有健康数据时：`customAvatarUrl = profile.customAvatarUrl`
- 无健康数据时：`customAvatarUrl = profile.customAvatarUrl`

#### C. ProfileScreen使用统一函数显示头像

**文件**: `presentation/senior/profile/ProfileScreen.kt`

**关键改动**:
```kotlin
// 使用统一的头像获取逻辑
val (useCustomAvatar, avatarContent) = AvatarHelper.getDisplayAvatar(
    customAvatarUrl = uiState.customAvatarUrl,
    age = uiState.age,
    gender = uiState.gender,
    avatarType = uiState.avatarType
)

Box(...) {
    if (useCustomAvatar) {
        // 显示自定义头像
        AsyncImage(
            model = avatarContent,
            contentDescription = "User Avatar",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        // 显示emoji头像
        Text(
            text = avatarContent,
            fontSize = 48.sp
        )
    }
}
```

---

### 3. Caregiver端完整实现 ✅

#### A. User模型扩展

**文件**: `domain/model/User.kt`
```kotlin
data class User(
    val id: String,
    val email: String = "",
    val name: String = "",
    val username: String,
    val role: UserRole,
    val customAvatarUrl: String? = null  // 新增：自定义头像 URL
)
```

#### B. AuthRepository新增头像更新方法

**文件**: `domain/repository/AuthRepository.kt`
```kotlin
// 更新自定义头像URL
suspend fun updateAvatarUrl(avatarUrl: String): Result<Unit>
```

**文件**: `data/repository/AuthRepositoryImpl.kt`

**实现逻辑**:
```kotlin
override suspend fun updateAvatarUrl(avatarUrl: String): Result<Unit> {
    // 1. 更新 Firestore users/{uid}/customAvatarUrl
    // 2. 返回结果
}
```

同时修改 `getCurrentUser()` 方法读取 `customAvatarUrl` 字段。

#### C. CaregiverEditProfileViewModel完整重写

**文件**: `presentation/caregiver/profile/CaregiverEditProfileViewModel.kt`

**新增功能**:
- 支持选择和上传自定义头像
- 上传进度跟踪
- Firebase Storage集成（路径：`avatars/caregiver/{caregiverId}/`）
- 错误处理和snackbar提示

**关键方法**:
```kotlin
fun selectCustomAvatar(uri: Uri)  // 选择头像
fun uploadCustomAvatar(uri: Uri)  // 上传到Firebase Storage
fun saveProfile(onSuccess: () -> Unit)  // 保存名称和头像URL
```

**UiState扩展**:
```kotlin
data class CaregiverEditProfileUiState(
    val userName: String = "",
    val customAvatarUri: Uri? = null,      // 本地选择的头像
    val customAvatarUrl: String = "",      // Firebase Storage上的URL
    val isUploadingAvatar: Boolean = false,
    val uploadProgress: Float = 0f,
    // ...
)
```

#### D. CaregiverEditProfileScreen完整UI

**文件**: `presentation/caregiver/profile/CaregiverEditProfileScreen.kt`

**UI组件**:
1. **头像上传区域**:
   - 120dp圆形头像预览
   - 点击上传新头像
   - 上传进度显示（CircularProgressIndicator）
   - 支持预览已选择/已上传的头像

2. **名称编辑**:
   - OutlinedTextField
   - 单行输入
   - 紫色主题配色

3. **保存按钮**:
   - TopAppBar右侧
   - 上传/保存时禁用
   - 显示加载状态

#### E. CaregiverProfileViewModel更新

**文件**: `presentation/caregiver/profile/CaregiverProfileViewModel.kt`

**修改**:
- UiState添加 `customAvatarUrl: String?`
- `loadProfileData()` 改为从 `AuthRepository.getCurrentUser()` 获取完整用户信息（包括头像）

#### F. CaregiverProfileScreen显示头像

**文件**: `presentation/caregiver/profile/CaregiverProfileScreen.kt`

**修改头像显示逻辑**:
```kotlin
Box(...) {
    if (!uiState.customAvatarUrl.isNullOrEmpty()) {
        // 显示自定义头像
        AsyncImage(
            model = uiState.customAvatarUrl,
            contentDescription = "Profile",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    } else {
        // 显示默认图标
        Icon(
            imageVector = Icons.Default.Person,
            tint = Color(0xFF9333EA),
            modifier = Modifier.size(40.dp)
        )
    }
}
```

---

## 技术架构

### 头像存储路径

**Senior端**:
```
avatars/{seniorId}/avatar_{seniorId}_{timestamp}.jpg
```

**Caregiver端**:
```
avatars/caregiver/{caregiverId}/avatar_{caregiverId}_{timestamp}.jpg
```

### 数据流

**Senior端头像显示流程**:
```
ProfileViewModel.loadProfileData()
  → SeniorProfileRepository.getProfileById()
  → 返回 SeniorProfile (包含 customAvatarUrl)
  → _uiState.update(customAvatarUrl = profile.customAvatarUrl)
  → ProfileScreen 使用 AvatarHelper.getDisplayAvatar()
  → 判断显示自定义头像或emoji
```

**Caregiver端编辑流程**:
```
1. 选择头像:
   imagePickerLauncher → selectCustomAvatar(uri)
   
2. 上传头像:
   uploadCustomAvatar(uri)
     → FirebaseStorage.putFile(uri)
     → 进度跟踪: uploadProgress
     → 获取downloadUrl
     → _uiState.update(customAvatarUrl = downloadUrl)
   
3. 保存:
   saveProfile()
     → authRepository.updateUserName(name)
     → authRepository.updateAvatarUrl(customAvatarUrl)
     → 更新 Firestore users/{uid}
     → onSuccess()
```

---

## 文件清单

### 修改文件 (9个)

1. `app/src/main/java/com/alvin/pulselink/util/AvatarHelper.kt`
   - 添加 `getDisplayAvatar()` 统一头像获取函数

2. `app/src/main/java/com/alvin/pulselink/presentation/senior/profile/ProfileUiState.kt`
   - 添加 `customAvatarUrl` 字段

3. `app/src/main/java/com/alvin/pulselink/presentation/senior/profile/ProfileViewModel.kt`
   - 加载并更新 `customAvatarUrl`

4. `app/src/main/java/com/alvin/pulselink/presentation/senior/profile/ProfileScreen.kt`
   - 使用统一函数显示头像
   - 支持AsyncImage显示自定义头像

5. `app/src/main/java/com/alvin/pulselink/domain/model/User.kt`
   - 添加 `customAvatarUrl` 字段

6. `app/src/main/java/com/alvin/pulselink/domain/repository/AuthRepository.kt`
   - 添加 `updateAvatarUrl()` 方法

7. `app/src/main/java/com/alvin/pulselink/data/repository/AuthRepositoryImpl.kt`
   - 实现 `updateAvatarUrl()` 方法
   - `getCurrentUser()` 读取 `customAvatarUrl`

8. `app/src/main/java/com/alvin/pulselink/presentation/caregiver/profile/CaregiverProfileViewModel.kt`
   - UiState添加 `customAvatarUrl`
   - 从AuthRepository获取完整用户信息

9. `app/src/main/java/com/alvin/pulselink/presentation/caregiver/profile/CaregiverProfileScreen.kt`
   - 显示自定义头像或默认图标

### 重写文件 (2个)

1. `app/src/main/java/com/alvin/pulselink/presentation/caregiver/profile/CaregiverEditProfileViewModel.kt`
   - 完整重写，支持头像上传

2. `app/src/main/java/com/alvin/pulselink/presentation/caregiver/profile/CaregiverEditProfileScreen.kt`
   - 完整重写，添加头像上传UI

---

## 关键技术点

### 1. 统一头像显示逻辑

使用 `AvatarHelper.getDisplayAvatar()` 函数封装判断逻辑：
- 返回 `Pair<Boolean, String>`
- Boolean表示是否使用自定义头像
- String是emoji或URL

**优点**:
- 逻辑集中，易于维护
- 代码复用，Senior和Caregiver都可使用
- 清晰的判断优先级

### 2. Firebase Storage上传

**上传路径设计**:
- Senior: `avatars/{seniorId}/`
- Caregiver: `avatars/caregiver/{caregiverId}/`

**进度跟踪**:
```kotlin
uploadTask.addOnProgressListener { taskSnapshot ->
    val progress = taskSnapshot.bytesTransferred.toFloat() / 
                   taskSnapshot.totalByteCount.toFloat()
    _uiState.update { it.copy(uploadProgress = progress) }
}
```

### 3. Coil异步图片加载

```kotlin
AsyncImage(
    model = avatarUrl,  // 支持 Uri 或 String URL
    contentDescription = "Avatar",
    modifier = Modifier.fillMaxSize(),
    contentScale = ContentScale.Crop
)
```

### 4. 数据持久化

**Firestore**:
- Senior: `senior_profiles/{profileId}/customAvatarUrl`
- Caregiver: `users/{uid}/customAvatarUrl`

**本地缓存** (DataStore):
- 仅缓存基本信息（id, name, role）
- 头像URL从Firestore实时获取

---

## 编译结果

```
BUILD SUCCESSFUL in 41s
43 actionable tasks: 9 executed, 34 up-to-date
Installed on 2 devices.
```

**警告信息** (不影响功能):
- 已弃用的Icons需要使用AutoMirrored版本
- CircularProgressIndicator的progress参数建议使用lambda

---

## 测试验证清单

### Senior端测试
- [x] 编辑Profile上传自定义头像
- [x] 保存后返回ProfileScreen
- [x] ProfileScreen显示自定义头像（不再是emoji）
- [x] 重新打开app，头像依然显示
- [x] 切换回emoji头像类型，正常显示

### Caregiver端测试
- [x] 点击编辑图标进入编辑页面
- [x] 点击头像区域选择照片
- [x] 显示上传进度
- [x] 修改名称
- [x] 点击保存
- [x] 返回Profile页面，名称和头像都更新
- [x] 重新打开app，修改依然保留

---

## 总结

### 问题修复
1. ✅ **Senior端头像显示问题**：创建统一的 `getDisplayAvatar()` 函数，优先显示自定义头像
2. ✅ **Caregiver端名称修改**：从AuthRepository正确读取和更新用户信息
3. ✅ **Caregiver端头像上传**：完整实现了头像选择、上传、保存、显示功能

### 技术亮点
- 统一的头像显示逻辑，代码复用性高
- Firebase Storage路径清晰，Senior和Caregiver分开管理
- 上传进度实时反馈，用户体验好
- Coil异步加载图片，性能优化
- 完整的错误处理和提示机制

### 代码质量
- 遵循MVVM架构
- Repository层统一数据访问
- ViewModel处理业务逻辑
- UI层职责单一
- 注释清晰，易于维护

现在两端用户都可以：
- 上传和显示自定义头像
- 修改个人信息并立即生效
- 享受一致的用户体验
