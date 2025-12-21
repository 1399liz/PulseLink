# UI组件字体大小迁移示例

## 迁移前后对比

### 示例1: 简单文本组件

#### 迁移前
```kotlin
@Composable
fun WelcomeCard() {
    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Welcome",
                fontSize = 24.sp,  // 固定大小
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Start your health journey today",
                fontSize = 14.sp,  // 固定大小
                color = Color.Gray
            )
        }
    }
}
```

#### 迁移后
```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun WelcomeCard() {
    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Welcome",
                fontSize = 24.scaledSp(),  // 可缩放
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Start your health journey today",
                fontSize = 14.scaledSp(),  // 可缩放
                color = Color.Gray
            )
        }
    }
}
```

### 示例2: 列表项组件

#### 迁移前
```kotlin
@Composable
fun HealthRecordItem(record: HealthRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            modifier = Modifier.size(24.dp)  // 图标大小保持不变
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = record.title,
                fontSize = 16.sp,  // 固定大小
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = record.date,
                fontSize = 12.sp,  // 固定大小
                color = Color.Gray
            )
        }
    }
}
```

#### 迁移后
```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun HealthRecordItem(record: HealthRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = null,
            modifier = Modifier.size(24.dp)  // 图标大小保持不变
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = record.title,
                fontSize = 16.scaledSp(),  // 可缩放
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = record.date,
                fontSize = 12.scaledSp(),  // 可缩放
                color = Color.Gray
            )
        }
    }
}
```

### 示例3: 按钮组件

#### 迁移前
```kotlin
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = text,
            fontSize = 16.sp,  // 固定大小
            fontWeight = FontWeight.SemiBold
        )
    }
}
```

#### 迁移后
```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(56.dp),  // 按钮高度保持不变
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = text,
            fontSize = 16.scaledSp(),  // 可缩放
            fontWeight = FontWeight.SemiBold
        )
    }
}
```

### 示例4: 复杂界面（老人端语音助手示例）

#### 迁移前
```kotlin
@Composable
fun VoiceAssistantMessage(message: ChatMessage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = if (message.isUser) 
            Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (message.isUser) 
                Color(0xFF8B5CF6) else Color(0xFFF3F4F6)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.content,
                    fontSize = 15.sp,  // 固定大小
                    color = if (message.isUser) Color.White else Color.Black,
                    lineHeight = 20.sp  // 固定行高
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.timestamp,
                    fontSize = 11.sp,  // 固定大小
                    color = if (message.isUser) 
                        Color.White.copy(alpha = 0.7f) 
                        else Color.Gray
                )
            }
        }
    }
}
```

#### 迁移后
```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp
import com.alvin.pulselink.presentation.common.theme.LocalFontSize

@Composable
fun VoiceAssistantMessage(message: ChatMessage) {
    val fontSize = LocalFontSize.current
    val scaleFactor = fontSize.scaleFactor
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = if (message.isUser) 
            Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (message.isUser) 
                Color(0xFF8B5CF6) else Color(0xFFF3F4F6)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.content,
                    fontSize = 15.scaledSp(),  // 可缩放
                    color = if (message.isUser) Color.White else Color.Black,
                    lineHeight = (20 * scaleFactor).sp  // 行高也缩放
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = message.timestamp,
                    fontSize = 11.scaledSp(),  // 可缩放
                    color = if (message.isUser) 
                        Color.White.copy(alpha = 0.7f) 
                        else Color.Gray
                )
            }
        }
    }
}
```

## 迁移检查清单

- [ ] 将所有文本的 `fontSize = X.sp` 改为 `fontSize = X.scaledSp()`
- [ ] 添加必要的import: `import com.alvin.pulselink.presentation.common.theme.scaledSp`
- [ ] 保持图标大小不变（使用 `.dp` 而不是 `.scaledSp()`）
- [ ] 保持固定尺寸的容器不变（如按钮高度、卡片宽度等）
- [ ] 如果需要缩放行高，使用 `LocalFontSize.current.scaleFactor`
- [ ] 测试不同字体大小设置下的UI效果

## 哪些需要缩放？哪些不需要？

### ✅ 需要缩放
- 所有用户可读的文本
- 标题、正文、标签、描述
- 按钮文本
- 输入框提示文本
- 列表项文本
- 对话框文本

### ❌ 不需要缩放  
- Icon大小（图标）
- Padding和Margin（间距）
- Border width（边框宽度）
- Elevation（阴影）
- 容器的固定尺寸（如按钮高度、卡片宽度）
- Divider厚度

## 批量迁移建议

对于大型项目，可以使用以下步骤批量迁移：

1. **搜索所有 `fontSize =` 的使用**
   ```
   grep -r "fontSize = " app/src/main/java/
   ```

2. **逐个文件添加import**
   ```kotlin
   import com.alvin.pulselink.presentation.common.theme.scaledSp
   ```

3. **替换fontSize值**
   - 将 `fontSize = 16.sp` 替换为 `fontSize = 16.scaledSp()`
   - 将 `fontSize = 14.5f.sp` 替换为 `fontSize = 14.5f.scaledSp()`

4. **测试每个界面**
   - 在设置中切换字体大小
   - 检查UI是否正确显示
   - 确保文本不会溢出或截断

## 常见问题

### Q: 所有文本都必须支持缩放吗？
A: 不一定。一些装饰性或次要的文本可以保持固定大小，但主要的可读内容应该支持缩放。

### Q: 如何处理固定宽度的容器中的可缩放文本？
A: 考虑使用 `maxLines` 和 `overflow = TextOverflow.Ellipsis` 来防止文本溢出。

```kotlin
Text(
    text = longText,
    fontSize = 16.scaledSp(),
    maxLines = 2,
    overflow = TextOverflow.Ellipsis
)
```

### Q: lineHeight也需要缩放吗？
A: 如果你设置了自定义的lineHeight，建议也进行缩放以保持良好的可读性：

```kotlin
val scaleFactor = LocalFontSize.current.scaleFactor
Text(
    text = "Multi-line text",
    fontSize = 16.scaledSp(),
    lineHeight = (22 * scaleFactor).sp
)
```

### Q: 如何在预览中测试不同字体大小？
A: 可以创建预览函数并提供不同的字体大小：

```kotlin
@Preview
@Composable
fun PreviewWithDifferentFontSizes() {
    Column {
        CompositionLocalProvider(LocalFontSize provides FontSize.STANDARD) {
            MyComponent()
        }
        CompositionLocalProvider(LocalFontSize provides FontSize.LARGE) {
            MyComponent()
        }
        CompositionLocalProvider(LocalFontSize provides FontSize.EXTRA_LARGE) {
            MyComponent()
        }
    }
}
```
