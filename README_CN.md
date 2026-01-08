# PulseLink 🏥

[English](README.md) | 简体中文

一个面向老年人护理的综合健康监测和药物管理应用，采用 Jetpack Compose 和现代 Android 开发实践构建。

## 📱 概述

PulseLink 旨在帮助老年人和护理人员管理健康数据、药物提醒和监测生命体征。该应用提供直观的界面，用于跟踪血压、心率和维护用药计划。

## ✨ 功能特性

### 👤 用户管理
- **双登录系统**：老年人和护理人员分别登录
- **基于角色的访问**：根据用户角色定制体验
- **个人资料管理**：支持自定义头像和健康摘要的个性化用户资料
- **自定义头像**：上传和显示自定义头像，支持表情符号后备显示
- **资料编辑**：老年人和护理人员均可更新姓名、年龄、性别和头像
- **自动登录**：安全的会话管理，支持再次访问时自动登录
- **登录历史**：跟踪并显示带时间戳的用户登录历史
- **账户删除**：带确认对话框的自助账户删除功能

### 🩺 健康监测
- **血压追踪**：记录和监测收缩压/舒张压读数
- **心率监测**：追踪心率测量数据
- **健康历史**：查看带有彩色状态指示器的历史健康记录
- **数据可视化**：易于阅读的健康摘要卡片

### 💊 药物管理
- **智能提醒**：及时的用药通知
- **提醒历史**：查看今日用药计划和状态追踪
- **服用/错过追踪**：记录用药依从性
- **药物详情**：剂量、时间和药物名称追踪

### 👥 老人账户管理
- **创建老人账户**：创建老人后自动绑定创建者；显示成功提示消息，并返回子女端主页以查看已绑定老人
- **管理老人（我创建的列表）**：仅显示由当前用户创建的老人（`creatorId`）
- **绑定老人账户**：通过老人虚拟 ID 进行绑定；防重复绑定，并通过 `caregiverIds` 支持多个护理人员
- **一键复制老人 ID**：在已创建老人列表中，ID 旁提供复制按钮
- **删除老人账户**：可删除老人账户并妥善清理相关数据

### 🤖 AI 语音助手
- **对话界面**：基于聊天的健康咨询和情感支持交互
- **语音输入支持**：语音提问并实时转录
- **语音输出（TTS）**：AI 回复通过文本转语音功能朗读
- **音频处理**：支持音频转文本和文本转音频转换
- **健康指导**：获取关于健康、用药和日常护理的答案
- **持久化聊天记录**：查看并继续之前的对话
- **子女端 AI 聊天**：专为护理人员提供的 AI 助手，获取老人护理建议

### 📊 仪表盘
- **健康数据概览**：快速访问关键健康指标
- **快速操作**：从主屏幕导航到关键功能
- **每日摘要**：一目了然地查看提醒数量和健康状态

## 🏗️ 架构

PulseLink 遵循 **Clean Architecture** 原则和 **MVVM** 模式：

```
app/
├── core/                      # 核心工具和基类
├── data/                      # 数据层（仓储实现）
├── domain/                    # 领域层（模型和仓储接口）
├── presentation/              # 表现层（UI）
│   ├── auth/                 # 身份验证与注册
│   ├── senior/               # 老人端界面
│   │   ├── health/           # 健康数据输入
│   │   ├── history/          # 健康历史查看
│   │   ├── home/             # 老人端仪表盘
│   │   ├── linkguard/        # 链接守护功能
│   │   ├── medication/       # 药物管理
│   │   ├── profile/          # 个人资料管理
│   │   ├── reminder/         # 药物提醒
│   │   ├── settings/         # 设置与账户删除
│   │   └── voice/            # AI 语音助手
│   ├── caregiver/            # 子女端界面
│   │   ├── aichat/           # AI 聊天助手
│   │   ├── chat/             # 与老人聊天
│   │   ├── dashboard/        # 主仪表盘
│   │   ├── linkguard/        # 链接守护功能
│   │   ├── profile/          # 个人资料管理
│   │   ├── senior/           # 老人管理（创建/绑定/管理）
│   │   ├── seniordetail/     # 老人详情视图
│   │   └── settings/         # 设置
│   ├── common/               # 共享组件与主题
│   │   ├── base/             # 基类
│   │   ├── components/       # 可复用 UI 组件
│   │   ├── state/            # 通用状态管理
│   │   └── theme/            # 应用主题与样式
│   ├── nav/                  # 导航配置
│   └── test/                 # 测试界面
├── di/                        # 依赖注入（Hilt 模块）
├── ui/                        # 旧版 UI（正在迁移到 common/）
└── util/                      # 工具类与辅助函数
```

## 🧩 数据模型

PulseLink 使用**模块化数据架构**（方案C），通过独立集合实现更好的可扩展性：

### SeniorProfile（老人档案）
**集合**: `senior_profiles/{seniorId}`
- `id: String` – 唯一虚拟 ID（例如 `SNR-XXXXXXXX`）
- `userId: String?` – Firebase Auth UID（老人自注册后绑定）
- `name: String`、`age: Int`、`gender: String`
- `avatarType: String` – 表情符号头像标识
- `customAvatarUrl: String?` – 自定义头像（Firebase Storage）
- `creatorId: String` – 创建者的护理人员 ID
- `registrationType: String` – "自注册" | "护理者创建"
- `shareHealthDataWithCaregiver: Boolean` – 共享健康数据
- `allowAiReadPersonalData: Boolean` – 允许 AI 读取个人数据

### CaregiverRelation（护理关系）
**集合**: `caregiver_relations/{relationId}`
- `id: String` – 复合 ID: `{caregiverId}_{seniorId}`
- `caregiverId: String` – 护理者的 Firebase Auth UID
- `seniorId: String` – 老人档案 ID
- `relationship: String` – 关系类型，如"儿子"、"女儿"
- `nickname: String` – 护理者对老人的称呼
- `status: String` – "待审核" | "活跃" | "已拒绝"
- `canViewHealthData: Boolean`、`canEditHealthData: Boolean`
- `canViewReminders: Boolean`、`canEditReminders: Boolean`

### HealthRecord（健康记录）
**集合**: `health_records/{recordId}`
- `id: String` – 自动生成的记录 ID
- `seniorId: String` – 老人档案 ID（索引）
- `type: String` – "血压" | "心率" | "血糖" | "体重"
- `recordedAt: Long` – 时间戳
- `recordedBy: String` – 记录者 UID（老人或护理者）
- `systolic: Int?`、`diastolic: Int?` – 血压值
- `heartRate: Int?` – 心率（bpm）
- `bloodSugar: Double?` – 血糖（mmol/L）
- `weight: Double?` – 体重（kg）
- `notes: String` – 备注

### User（用户）
**集合**: `users/{userId}`
- `id: String` – Firebase Auth UID
- `email: String`、`name: String`、`username: String`
- `role: UserRole` – "老人" | "护理者"
- `customAvatarUrl: String?` – 自定义头像 URL

### ChatMessage（聊天消息）
**集合**: `chat_messages/{seniorId}/messages/{messageId}`
- `id: String` – 消息 ID
- `text: String` – 消息内容
- `fromAssistant: Boolean` – AI 或用户消息
- `type: MessageType` – "文本" | "音频"
- `audioDownloadUrl: String?` – 音频文件 URL
- `duration: Long` – 音频时长（ms）
- `status: MessageStatus` – 消息状态
- `timestamp: Long` – 创建时间

## 🛠️ 技术栈

### 核心技术
- **Kotlin** - 主要编程语言
- **Jetpack Compose** - 现代声明式 UI 工具包
- **Material Design 3** - UI 设计系统

### 架构与库
- **Hilt** - 依赖注入
- **Navigation Component** - 应用内导航
- **ViewModel** - UI 状态管理
- **StateFlow** - 响应式状态管理
- **Kotlin Coroutines** - 异步编程

### 后端与云服务
- **Firebase Authentication** - 用户身份验证和会话管理
- **Cloud Firestore** - 实时 NoSQL 数据库
- **Firebase Storage** - 用户生成内容的云存储（头像、音频文件）
- **Cloud Functions** - 用于 AI 集成的无服务器后端函数
- **OpenAI API** - AI 驱动的聊天和健康指导
- **Whisper API** - 语音转文本转录
- **TTS API** - 文本转语音合成

### 媒体与图像处理
- **Coil** - 图像加载和缓存库
- **MediaRecorder** - 语音输入的音频录制
- **MediaPlayer** - TTS 响应的音频播放

### 构建与工具
- **Gradle Kotlin DSL** - 构建配置
- **Version Catalogs** - 依赖管理
- **KSP** - Kotlin 符号处理用于代码生成
- **Android Studio** - 集成开发环境

## 📋 前置要求

- Android Studio Hedgehog 或更高版本
- JDK 17 或更高版本
- Android SDK 24 (Nougat) 或更高版本
- Gradle 8.13.1

## 🚀 快速开始

### 1. 克隆仓库
```bash
git clone https://github.com/alvinluo-tech/PulseLink.git
cd PulseLink
```

### 2. 在 Android Studio 中打开
- 启动 Android Studio
- 选择 "打开现有项目"
- 导航到克隆的仓库

### 3. 同步依赖
```bash
./gradlew build
```

### 4. 运行应用
- 连接 Android 设备或启动模拟器
- 在 Android Studio 中点击 "运行" 或使用：
```bash
./gradlew installDebug
```

## 📱 应用界面

### 身份验证流程
- **欢迎屏幕**：选择老人端或子女端登录
- **登录屏幕**：邮箱/密码认证，支持自动登录
- **注册屏幕**：新用户注册并选择角色
- **认证检查**：自动验证登录状态
- **邮箱验证**：新账户的邮箱验证
- **忘记密码**：密码重置功能

### 老人端功能
- **主仪表盘**：健康指标概览与快捷操作
- **健康数据输入**：输入血压、心率等生命体征
- **健康历史**：查看带彩色状态编码的历史记录
- **药物提醒**：查看、服用或错过药物提醒
- **语音助手**：AI 聊天，支持语音输入/输出（TTS）
- **个人资料管理**：编辑资料、上传自定义头像
- **设置**：账户管理、偏好设置、账户删除

### 子女端功能
- **仪表盘**：所有绑定老人的健康概况
- **老人管理**：创建、绑定、管理和查看老人账户
- **老人详情**：单个老人的详细健康数据视图
- **聊天**：与老人的文字沟通
- **AI 聊天助手**：从 AI 获取护理建议
- **个人资料管理**：编辑资料并上传头像
- **链接守护**：关系管理的安全功能

## 🎨 设计亮点

- **适老化 UI**：大字体、高对比度、简单导航
- **彩色状态编码**：
  - 🟢 绿色：正常/已服用
  - 🔵 蓝色：待处理
  - 🔴 红色：偏高/已错过
  - 🟡 黄色：偏低
- **底部导航**：轻松访问关键功能
- **浮动操作按钮**：快速访问语音助手
- **卡片式设计**：清晰的信息分隔

## 🔐 安全与隐私

- 需要用户身份验证
- 基于角色的访问控制
- 安全的数据处理
- 隐私优先设计

## 📦 项目结构

```
PulseLink/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/alvin/pulselink/
│   │   │   │   ├── core/              # 核心工具
│   │   │   │   ├── data/              # 数据层
│   │   │   │   │   └── repository/    # 仓储实现
│   │   │   │   ├── domain/            # 领域层
│   │   │   │   │   ├── model/         # 数据模型
│   │   │   │   │   └── repository/    # 仓储接口
│   │   │   │   ├── presentation/      # 表现层
│   │   │   │   │   ├── auth/          # 身份验证界面
│   │   │   │   │   ├── senior/        # 老人端模块
│   │   │   │   │   │   ├── health/    # 健康数据输入
│   │   │   │   │   │   ├── history/   # 健康历史
│   │   │   │   │   │   ├── home/      # 老人端仪表盘
│   │   │   │   │   │   ├── linkguard/ # 链接守护
│   │   │   │   │   │   ├── medication/# 药物管理
│   │   │   │   │   │   ├── profile/   # 个人资料管理
│   │   │   │   │   │   ├── reminder/  # 提醒
│   │   │   │   │   │   ├── settings/  # 设置
│   │   │   │   │   │   └── voice/     # 语音助手
│   │   │   │   │   ├── caregiver/     # 子女端模块
│   │   │   │   │   │   ├── aichat/    # AI 聊天
│   │   │   │   │   │   ├── chat/      # 老人聊天
│   │   │   │   │   │   ├── dashboard/ # 仪表盘
│   │   │   │   │   │   ├── linkguard/ # 链接守护
│   │   │   │   │   │   ├── profile/   # 个人资料
│   │   │   │   │   │   ├── senior/    # 老人管理
│   │   │   │   │   │   ├── seniordetail/ # 老人详情
│   │   │   │   │   │   └── settings/  # 设置
│   │   │   │   │   ├── common/        # 共享组件
│   │   │   │   │   │   ├── base/      # 基类
│   │   │   │   │   │   ├── components/# UI 组件
│   │   │   │   │   │   ├── state/     # 状态管理
│   │   │   │   │   │   └── theme/     # 主题与样式
│   │   │   │   │   ├── nav/           # 导航
│   │   │   │   │   └── test/          # 测试界面
│   │   │   │   ├── di/                # 依赖注入
│   │   │   │   ├── ui/                # 旧版 UI 组件
│   │   │   │   └── util/              # 工具类
│   │   │   │   ├── MainActivity.kt    # 主活动
│   │   │   │   └── PulseLinkApplication.kt # 应用类
│   │   │   ├── res/                   # 资源文件
│   │   │   └── AndroidManifest.xml
│   │   ├── androidTest/               # 仪器测试
│   │   └── test/                      # 单元测试
│   └── build.gradle.kts
├── functions/                          # Firebase 云函数
│   ├── src/
│   │   ├── index.ts                    # 主函数入口
│   │   ├── chatWithAudio.ts            # 音频聊天处理
│   │   ├── transcribe.ts               # 语音转文本
│   │   ├── deleteAccount.ts            # 账户删除
│   │   └── ai/                         # AI 集成
│   ├── lib/                            # 编译后的 JavaScript
│   └── package.json
├── gradle/
│   ├── libs.versions.toml              # 依赖版本
│   └── wrapper/                        # Gradle 包装器
├── build.gradle.kts                    # 根构建配置
├── settings.gradle.kts                 # 项目设置
├── firebase.json                       # Firebase 配置
├── firestore.rules                     # Firestore 安全规则
├── firestore.indexes.json              # Firestore 索引
├── storage.rules                       # Storage 安全规则
├── README.md                           # 英文文档
└── README_CN.md                        # 中文文档
```

## 🧪 测试

运行单元测试：
```bash
./gradlew test
```

运行仪器测试：
```bash
./gradlew connectedAndroidTest
```

## 🤝 贡献

欢迎贡献！请遵循以下步骤：

1. Fork 本仓库
2. 创建功能分支 (`git checkout -b feature/AmazingFeature`)
3. 提交更改 (`git commit -m 'Add some AmazingFeature'`)
4. 推送到分支 (`git push origin feature/AmazingFeature`)
5. 开启 Pull Request

## 📄 许可证

本项目采用 MIT 许可证 - 详见 LICENSE 文件。

## 👥 作者

- **Alvin Luo** - *初始工作* - [alvinluo-tech](https://github.com/alvinluo-tech)

## 🙏 致谢

- Material Design 3 设计指南
- Jetpack Compose 社区
- Android 开发最佳实践

## 📞 支持

如需支持，请在 GitHub 仓库中开启 issue 或联系开发团队。

## 🗺️ 路线图

### 已完成 ✅
- [x] 带 TTS 的 AI 语音助手
- [x] 自定义头像上传和显示
- [x] 自动登录功能
- [x] 账户删除功能
- [x] 登录历史跟踪
- [x] 云数据同步（Firebase）
- [x] 子女端 AI 聊天助手
- [x] 双角色个人资料编辑

### 进行中 🚧
- [ ] 集成可穿戴设备
- [ ] 实时健康监测警报
- [ ] 护理人员推送通知系统
- [ ] 多语言支持（中英文）
- [ ] 紧急联系人功能
- [ ] 健康报告生成和导出
- [ ] 与医疗服务提供商集成
- [ ] 护理人员视频通话支持
- [ ] 高级健康分析和趋势

## 📱 应用截图

*（在此添加应用截图）*

## 🔧 配置

### Firebase 设置（必需）
本项目使用 Firebase 服务。设置步骤：

1. **创建 Firebase 项目**：
   - 访问 [Firebase 控制台](https://console.firebase.google.com/)
   - 创建新项目或使用现有项目
   - 启用 Google Analytics（可选）

2. **添加 Android 应用**：
   - 使用包名注册应用：`com.alvin.pulselink`
   - 下载 `google-services.json`
   - 放置到 `app/` 目录

3. **启用 Firebase 服务**：
   - **Authentication**：启用邮箱/密码提供商
   - **Firestore Database**：以生产模式创建数据库
   - **Cloud Storage**：启用存储以保存头像和音频文件
   - **Cloud Functions**：部署函数以集成 AI

4. **配置安全规则**：
   ```bash
   # 部署 Firestore 规则
   firebase deploy --only firestore:rules
   
   # 部署 Storage 规则
   firebase deploy --only storage
   
   # 部署云函数
   cd functions
   npm install
   firebase deploy --only functions
   ```

5. **设置环境变量**（用于云函数）：
   ```bash
   firebase functions:config:set openai.api_key="你的-openai-api-密钥"
   ```

⚠️ **重要事项**：
- 切勿将 `google-services.json` 提交到版本控制
- 将其添加到 `.gitignore`
- 使用 `app/google-services.json.example` 作为模板

### API 密钥
在 `local.properties` 中配置 API 密钥：
```properties
API_KEY=your_api_key_here
```

---

**注意**：这是一个面向老年人健康护理管理的教育/演示项目。如需医疗建议，请咨询医疗专业人员。

---

## 🛠️ 开发者说明

### Hilt 代码生成：KAPT → KSP
- 项目使用 Kotlin `2.0.x`；Hilt 代码生成通过 KSP 配置：
  - 在 Gradle 插件中将 `kotlin-kapt` 替换为 `com.google.devtools.ksp`。
  - 依赖层改为 `ksp("com.google.dagger:hilt-compiler:<version>")`。
- 切换后建议执行：
```bash
./gradlew clean assembleDebug
```

### 仓库与查询
- `SeniorRepository` 新增 `getSeniorsByCreator(creatorId)`。
- `getSeniorsByCaregiver(caregiverId)` 使用 `whereArrayContains("caregiverIds", caregiverId)` 查询。

### 导航行为
- 创建老人成功后，应用导航到 `CaregiverHome` 展示已绑定老人。