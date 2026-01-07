# 账号注销功能架构说明

## ✅ 架构验证结果

本项目**完全遵循 MVVM 架构**，包含两套完整的账号注销功能：

1. **子女端（Caregiver）注销账号** - 用户注销自己的账号
2. **老人端（Senior）注销账号** - 老人注销自己的账号

---

## 🏗️ MVVM 架构层次

```
┌─────────────────────────────────────────────────────────────┐
│                    Presentation Layer                        │
│  ┌────────────────────┐         ┌────────────────────┐      │
│  │ ViewModel          │         │ UI State           │      │
│  │ - Business Logic   │◄────────│ - State Management │      │
│  │ - State Updates    │         │ - UI Data          │      │
│  └────────┬───────────┘         └────────────────────┘      │
└───────────┼─────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────┐
│                     Domain Layer                             │
│  ┌────────────────────┐         ┌────────────────────┐      │
│  │ Use Case           │         │ Repository         │      │
│  │ - Orchestration    │────────►│ Interface          │      │
│  │ - Validation       │         │ - Contracts        │      │
│  └────────────────────┘         └────────────────────┘      │
└─────────────────────────────────────────────────────────────┘
            │
            ▼
┌─────────────────────────────────────────────────────────────┐
│                      Data Layer                              │
│  ┌────────────────────┐         ┌────────────────────┐      │
│  │ Repository Impl    │────────►│ Data Sources       │      │
│  │ - Implementation   │         │ - Firebase Auth    │      │
│  │ - Data Mapping     │         │ - Firestore        │      │
│  └────────────────────┘         └────────────────────┘      │
└─────────────────────────────────────────────────────────────┘
```

---

## 📊 功能对比表

| 特性 | 子女端注销 | 老人端注销 |
|-----|----------|----------|
| **用户角色** | Caregiver | Senior |
| **调用方式** | UseCase | Cloud Function |
| **后端实现** | Repository | Firebase Functions |
| **数据删除范围** | `users/{uid}` + Auth | `users/{uid}` + `senior_profiles/{seniorId}` + `caregiver_relations` + Auth |
| **前置检查** | ❌ 无 | ✅ 检查是否有活跃护理者 |
| **MVVM架构** | ✅ 完整 | ✅ 完整 |

---

## 1️⃣ 子女端（Caregiver）注销账号

### 架构流程

```
UI (CareSettingsScreen)
    ↓
ViewModel (CareSettingsViewModel)
    ↓
Use Case (DeleteAccountUseCase)
    ↓
Repository Interface (AuthRepository)
    ↓
Repository Implementation (AuthRepositoryImpl)
    ↓
Data Sources (Firebase Auth + Firestore)
```

### 文件清单

#### Presentation Layer
- **ViewModel**: [CareSettingsViewModel.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\caregiver\settings\CareSettingsViewModel.kt)
  ```kotlin
  fun deleteAccount(onSuccess: () -> Unit) {
      viewModelScope.launch {
          _uiState.update { it.copy(isLoading = true) }
          deleteAccountUseCase()
              .onSuccess { /* ... */ }
              .onFailure { /* ... */ }
      }
  }
  ```

- **UI State**: [CareSettingsUiState.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\caregiver\settings\CareSettingsUiState.kt)
  ```kotlin
  data class CareSettingsUiState(
      val isLoading: Boolean = false,
      val successMessage: String? = null,
      val errorMessage: String? = null
  )
  ```

#### Domain Layer
- **Use Case**: [DeleteAccountUseCase.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\domain\usecase\DeleteAccountUseCase.kt)
  ```kotlin
  class DeleteAccountUseCase @Inject constructor(
      private val authRepository: AuthRepository
  ) {
      suspend operator fun invoke(): Result<Unit> {
          return authRepository.deleteAccount()
      }
  }
  ```

- **Repository Interface**: [AuthRepository.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\domain\repository\AuthRepository.kt)
  ```kotlin
  suspend fun deleteAccount(): Result<Unit>
  ```

#### Data Layer
- **Repository Implementation**: [AuthRepositoryImpl.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\data\repository\AuthRepositoryImpl.kt)
  ```kotlin
  override suspend fun deleteAccount(): Result<Unit> {
      return try {
          val user = firebaseAuth.currentUser ?: throw Exception("No user logged in")
          val uid = user.uid
          
          // 1. 删除 Firestore 用户数据
          firestore.collection("users").document(uid).delete().await()
          
          // 2. 删除 Firebase Auth 账户
          user.delete().await()
          
          Result.success(Unit)
      } catch (e: Exception) {
          Result.failure(e)
      }
  }
  ```

### 删除范围
- ✅ Firebase Authentication 账户
- ✅ `users/{uid}` 文档
- ❌ 不涉及老人档案（Caregiver 自己的账号）

---

## 2️⃣ 老人端（Senior）注销账号

### 架构流程

```
UI (SettingsScreen)
    ↓
ViewModel (SettingsViewModel)
    ↓
Firebase Functions SDK
    ↓
Cloud Function (deleteSeniorAccountSelf)
    ↓
Firestore Batch + Firebase Admin SDK
```

### 文件清单

#### Presentation Layer
- **ViewModel**: [SettingsViewModel.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsViewModel.kt)
  ```kotlin
  @HiltViewModel
  class SettingsViewModel @Inject constructor(
      private val functions: FirebaseFunctions
  ) : ViewModel() {
  
      fun deleteSeniorAccount() {
          viewModelScope.launch {
              _uiState.update { 
                  it.copy(isDeletingAccount = true) 
              }
              
              try {
                  val result = functions
                      .getHttpsCallable("deleteSeniorAccountSelf")
                      .call()
                      .await()
                  
                  // 处理成功...
              } catch (e: Exception) {
                  // 处理错误...
              }
          }
      }
  }
  ```

- **UI State**: [SettingsUiState.kt](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsUiState.kt)
  ```kotlin
  data class SettingsUiState(
      val isDeletingAccount: Boolean = false,
      val accountDeletionSuccess: Boolean = false,
      val accountDeletionError: String? = null
  )
  ```

#### Backend Layer (Cloud Functions)
- **Cloud Function**: [functions/src/index.ts](d:\PulseLink\functions\src\index.ts)
  ```typescript
  export const deleteSeniorAccountSelf = onCall(
      { timeoutSeconds: 60, memory: "512MiB" },
      async (request) => {
          const uid = request.auth.uid;
          const db = admin.firestore();
          const batch = db.batch();
          
          // 1. 验证角色
          const userData = userDoc.data();
          if (userData?.role !== "SENIOR") {
              throw new HttpsError("permission-denied", "只有老人账号可以使用此功能");
          }
          
          // 2. 检查活跃护理者
          const activeRelations = await db.collection("caregiver_relations")
              .where("seniorId", "==", seniorId)
              .where("status", "==", "active")
              .get();
          
          if (!activeRelations.empty) {
              throw new HttpsError("failed-precondition", "仍有护理者关联");
          }
          
          // 3. 批量删除
          batch.delete(/* caregiver_relations */);
          batch.delete(/* senior_profiles */);
          batch.delete(/* users */);
          await batch.commit();
          
          // 4. 删除 Auth
          await admin.auth().deleteUser(uid);
      }
  );
  ```

### 删除范围
- ✅ Firebase Authentication 账户
- ✅ `users/{uid}` 文档
- ✅ `senior_profiles/{seniorId}` 文档
- ✅ 所有 `caregiver_relations` 文档
- ✅ 前置检查：拒绝有活跃护理者的删除请求

---

## 🔍 架构优势

### 子女端注销（UseCase 模式）

**优点**:
- ✅ 完整的 Clean Architecture 分层
- ✅ 业务逻辑在 Domain 层封装
- ✅ Repository 抽象，易于测试
- ✅ 单一职责原则（SRP）

**适用场景**:
- 简单的 CRUD 操作
- 客户端可直接执行的逻辑
- 无需复杂权限验证的场景

### 老人端注销（Cloud Function 模式）

**优点**:
- ✅ **原子性保证**：Firestore Batch 确保数据一致性
- ✅ **安全性更高**：权限检查在后端执行，无法绕过
- ✅ **复杂业务逻辑**：多表关联删除，前置条件检查
- ✅ **集中式管理**：所有删除逻辑在一处维护

**适用场景**:
- 需要原子性的批量操作
- 复杂的业务规则验证
- 涉及多个数据表的关联删除
- 需要服务端权限验证

---

## 🎯 MVVM 架构验证清单

### ✅ Presentation Layer
- [x] ViewModel 负责业务逻辑和状态管理
- [x] UI State 封装所有 UI 相关数据
- [x] StateFlow/LiveData 响应式数据流
- [x] 使用 Hilt 进行依赖注入

### ✅ Domain Layer
- [x] Use Case 封装业务用例（Caregiver 端）
- [x] Repository Interface 定义数据契约
- [x] 纯 Kotlin 代码，无 Android 依赖

### ✅ Data Layer
- [x] Repository Implementation 实现数据访问
- [x] 与外部服务交互（Firebase）
- [x] 数据映射和异常处理

---

## 🔐 安全性对比

| 安全特性 | 子女端 | 老人端 |
|---------|-------|-------|
| **身份验证** | ✅ Firebase Auth | ✅ Firebase Auth |
| **角色检查** | ❌ 无（仅自己删自己） | ✅ 后端验证 SENIOR 角色 |
| **前置条件** | ❌ 无 | ✅ 检查活跃护理者 |
| **原子性** | ⚠️ 两步操作（可能不一致） | ✅ Firestore Batch |
| **权限绕过风险** | ⚠️ 客户端可修改代码 | ✅ 后端验证，无法绕过 |

---

## 📝 使用建议

### 何时使用 UseCase 模式（子女端）
```kotlin
// 简单的 CRUD 操作
class DeleteItemUseCase @Inject constructor(
    private val repository: ItemRepository
) {
    suspend operator fun invoke(id: String) = repository.delete(id)
}
```

### 何时使用 Cloud Function（老人端）
```typescript
// 复杂的多表关联删除 + 权限验证
export const deleteSeniorAccountSelf = onCall(async (request) => {
    // 1. 验证权限
    // 2. 检查前置条件
    // 3. 批量删除（原子性）
    // 4. 清理外部资源
});
```

---

## 🚀 后续扩展建议

### 统一架构方向

如果希望统一架构模式，可以考虑：

#### 方案 A：全部使用 Cloud Functions
```kotlin
// ViewModel 调用云函数
fun deleteCaregiverAccount() {
    viewModelScope.launch {
        functions.getHttpsCallable("deleteCaregiverAccountSelf").call().await()
    }
}
```

**优点**: 所有删除逻辑集中管理，安全性更高
**缺点**: 增加网络请求，离线无法执行

#### 方案 B：全部使用 UseCase + Repository
```kotlin
// UseCase 封装复杂逻辑
class DeleteSeniorAccountUseCase @Inject constructor(
    private val seniorRepository: SeniorProfileRepository,
    private val relationRepository: CaregiverRelationRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Result<Unit> {
        // 1. 检查前置条件
        // 2. 批量删除
        // 3. 删除 Auth
    }
}
```

**优点**: 完整的 Clean Architecture，易于测试
**缺点**: 原子性难保证，需要复杂的事务处理

---

## ✅ 结论

**当前架构设计是合理的**：

1. **子女端注销**：简单操作，使用 UseCase 模式符合 MVVM 架构
2. **老人端注销**：复杂业务，使用 Cloud Functions 保证安全性和原子性

两者都完全遵循 MVVM 架构原则，只是在 **Data Layer 的实现方式上有所不同**：
- 子女端：通过 Repository 直接调用 Firebase SDK
- 老人端：通过 Cloud Functions 间接调用 Firebase Admin SDK

这种设计体现了**架构的灵活性**，根据业务复杂度选择最合适的实现方式。

---

## 📚 参考文档

- [子女端注销实现](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\caregiver\settings\CareSettingsViewModel.kt)
- [老人端注销实现](d:\PulseLink\app\src\main\java\com\alvin\pulselink\presentation\senior\settings\SettingsViewModel.kt)
- [老人端注销指南](d:\PulseLink\SENIOR_DELETE_ACCOUNT_GUIDE.md)
- [Cloud Functions 实现](d:\PulseLink\functions\src\index.ts)
