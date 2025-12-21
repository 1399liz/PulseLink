# 字体大小调节功能使用指南

## 功能概述

PulseLink应用现在支持双端（老人端和子女端）字体大小调节功能。用户可以在设置界面选择三种字体大小：
- **Standard** (标准): 1.0x
- **Large** (大号): 1.2x  
- **Extra Large** (特大号): 1.4x

## 架构设计

### 1. 数据层 (Data Layer)

**FontSizePreferencesManager** (`data/local/FontSizePreferencesManager.kt`)
- 使用DataStore持久化字体大小设置
- 提供Flow监听字体大小变化
- 独立的DataStore实例，与用户偏好设置分离

```kotlin
// 保存字体大小
fontSizePreferencesManager.saveFontSize(FontSize.LARGE)

// 监听字体大小变化
fontSizePreferencesManager.fontSizeFlow.collect { fontSize ->
    // 更新UI
}
```

### 2. 表现层 (Presentation Layer)

**FontSizeProvider** (`presentation/common/theme/FontSizeProvider.kt`)
- 使用CompositionLocal全局提供字体大小
- 提供便捷的扩展函数用于缩放文本大小

```kotlin
// 在Composable函数中使用
Text(
    text = "Hello",
    fontSize = 16.scaledSp()  // 自动根据用户设置缩放
)

// 或使用辅助函数
Text(
    text = "World",
    fontSize = scaledTextSize(18)
)
```

### 3. 设置界面

#### 老人端设置 (`presentation/senior/settings/`)
- **SettingsViewModel**: 管理设置状态，与FontSizePreferencesManager交互
- **SettingsScreen**: 提供字体大小选择UI

#### 子女端设置 (`presentation/caregiver/settings/`)
- **CareSettingsViewModel**: 管理设置状态，与FontSizePreferencesManager交互
- **CareSettingsScreen**: 提供字体大小选择UI

## 使用方法

### 在新UI组件中使用字体缩放

#### 方法1: 使用扩展函数 (推荐)

```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun MyComponent() {
    Text(
        text = "This text scales with settings",
        fontSize = 16.scaledSp(),  // Int扩展函数
        fontWeight = FontWeight.Bold
    )
    
    Text(
        text = "Another example",
        fontSize = 14.5f.scaledSp(),  // Float扩展函数
        color = Color.Gray
    )
}
```

#### 方法2: 使用辅助函数

```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledTextSize

@Composable
fun MyComponent() {
    Text(
        text = "Scaled text",
        fontSize = scaledTextSize(18)
    )
}
```

#### 方法3: 直接访问LocalFontSize

```kotlin
import com.alvin.pulselink.presentation.common.theme.LocalFontSize

@Composable
fun MyComponent() {
    val fontSize = LocalFontSize.current
    val scaleFactor = fontSize.scaleFactor
    
    Text(
        text = "Custom scaled text",
        fontSize = (16 * scaleFactor).sp
    )
}
```

### 在ViewModel中更新字体大小

```kotlin
@HiltViewModel
class MyViewModel @Inject constructor(
    private val fontSizePreferencesManager: FontSizePreferencesManager
) : ViewModel() {
    
    init {
        // 监听字体大小变化
        viewModelScope.launch {
            fontSizePreferencesManager.fontSizeFlow.collect { fontSize ->
                // 更新UI状态
            }
        }
    }
    
    fun changeFontSize(fontSize: FontSize) {
        viewModelScope.launch {
            fontSizePreferencesManager.saveFontSize(fontSize)
        }
    }
}
```

## 设置界面截图位置

### 老人端
- 导航: Profile → Settings → Display → Font Size

### 子女端  
- 导航: Profile → Settings → Display → Font Size

## 注意事项

1. **所有新UI组件建议使用缩放文本大小**
   - 使用 `.scaledSp()` 扩展函数替代 `.sp`
   - 这样可以让用户设置的字体大小在整个应用中生效

2. **固定大小的UI元素**
   - 图标、间距等不需要缩放的元素仍使用 `.dp` 和固定 `.sp`
   - 例如：`Icon(modifier = Modifier.size(24.dp))`

3. **性能考虑**
   - FontSizeProvider在应用根部设置，所有子组件自动获取字体大小
   - 使用CompositionLocal避免了手动传递参数

4. **持久化**
   - 字体大小设置自动保存到DataStore
   - 应用重启后设置保持不变

## 测试建议

1. 在设置界面切换字体大小
2. 观察应用各个界面的文本是否正确缩放
3. 重启应用验证设置是否持久化
4. 在不同页面切换验证字体大小一致性

## 未来扩展

可以考虑添加：
- 更多字体大小选项（如Small）
- 自定义字体大小滑块
- 无障碍功能增强（如高对比度模式）
- 根据系统字体大小设置自动调整
