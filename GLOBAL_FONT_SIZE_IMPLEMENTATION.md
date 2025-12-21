# Global Font Size Implementation Guide

## Overview

This guide explains how to implement font size scaling across the **entire PulseLink application** using three different approaches.

## Three Implementation Approaches

### Approach 1: Extension Functions (`.scaledSp()`)
**Best for**: Quick migration of existing code
**Effort**: Low - just add `.scaled` before `sp`

```kotlin
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun ExistingScreen() {
    Text(
        text = "Hello World",
        fontSize = 16.scaledSp()  // Changed from 16.sp
    )
}
```

### Approach 2: ScalableText Component
**Best for**: New screens or major refactoring
**Effort**: Medium - replace `Text` with `ScalableText`

```kotlin
import com.alvin.pulselink.presentation.common.components.ScalableText

@Composable
fun NewScreen() {
    ScalableText(  // Changed from Text
        text = "Hello World",
        fontSize = 16.sp  // Keep .sp, scaling is automatic
    )
}
```

### Approach 3: ScaledTypography Styles
**Best for**: Consistent styling across the app
**Effort**: Medium - use predefined styles

```kotlin
import com.alvin.pulselink.presentation.common.theme.ScaledTypography

@Composable
fun StyledScreen() {
    Text(
        text = "Headline",
        style = ScaledTypography.headlineMedium()
    )
    Text(
        text = "Body text",
        style = ScaledTypography.bodyLarge()
    )
}
```

## Step-by-Step Global Implementation Plan

### Phase 1: Core Navigation and Common Components (Week 1)

1. **Bottom Navigation Bars**
   ```kotlin
   // In SeniorBottomNavigationBar and similar
   ScalableText(
       text = label,
       fontSize = 12.sp
   )
   ```

2. **Top App Bars / Toolbars**
   ```kotlin
   TopAppBar(
       title = {
           ScalableText(
               text = "Title",
               style = ScaledTypography.titleLarge()
           )
       }
   )
   ```

3. **Common Buttons**
   ```kotlin
   Button(onClick = { }) {
       ScalableText(
           text = "Click Me",
           style = ScaledTypography.labelLarge()
       )
   }
   ```

4. **Common Cards**
   ```kotlin
   Card {
       ScalableText(
           text = "Card Title",
           style = ScaledTypography.titleMedium()
       )
       ScalableText(
           text = "Card content",
           style = ScaledTypography.bodyMedium()
       )
   }
   ```

### Phase 2: Senior Screens (Week 2)

1. **VoiceAssistantScreen** (High Priority - Main Feature)
   ```kotlin
   // Message bubbles
   ScalableText(
       text = message.content,
       fontSize = 15.sp,
       lineHeight = 20.sp
   )
   
   // Timestamps
   ScalableText(
       text = message.timestamp,
       fontSize = 11.sp
   )
   ```

2. **ProfileScreen**
   ```kotlin
   // Profile name
   ScalableText(
       text = profile.name,
       style = ScaledTypography.headlineMedium()
   )
   
   // Profile details
   ScalableText(
       text = "ID: ${profile.id}",
       style = ScaledTypography.bodyMedium()
   )
   ```

3. **HomeScreen**
   ```kotlin
   // Welcome message
   ScalableText(
       text = "Welcome back!",
       style = ScaledTypography.headlineLarge()
   )
   
   // Quick actions
   ScalableText(
       text = action.title,
       style = ScaledTypography.titleMedium()
   )
   ```

4. **HealthRecordScreen**
   ```kotlin
   // Record titles
   ScalableText(
       text = record.title,
       style = ScaledTypography.titleMedium()
   )
   
   // Record values
   ScalableText(
       text = record.value,
       style = ScaledTypography.bodyLarge()
   )
   ```

### Phase 3: Caregiver Screens (Week 3)

1. **CareDashboardScreen**
   ```kotlin
   // Dashboard title
   ScalableText(
       text = "Dashboard",
       style = ScaledTypography.headlineLarge()
   )
   
   // Stats
   ScalableText(
       text = stat.label,
       style = ScaledTypography.labelMedium()
   )
   ```

2. **ManageSeniorsScreen**
   ```kotlin
   // Senior name
   ScalableText(
       text = senior.name,
       style = ScaledTypography.titleLarge()
   )
   
   // Senior ID
   ScalableText(
       text = "ID: ${senior.id}",
       style = ScaledTypography.bodySmall()
   )
   ```

3. **SeniorDetailScreen**
   ```kotlin
   // Section headers
   ScalableText(
       text = "Health Metrics",
       style = ScaledTypography.headlineSmall()
   )
   
   // Metric values
   ScalableText(
       text = metric.value,
       style = ScaledTypography.displaySmall()
   )
   ```

4. **ChatScreen**
   ```kotlin
   // Chat messages
   ScalableText(
       text = message.text,
       fontSize = 14.sp,
       lineHeight = 20.sp
   )
   ```

### Phase 4: Dialogs and Popups (Week 4)

1. **All AlertDialogs**
   ```kotlin
   AlertDialog(
       title = {
           ScalableText(
               text = "Confirmation",
               style = ScaledTypography.headlineSmall()
           )
       },
       text = {
           ScalableText(
               text = "Are you sure?",
               style = ScaledTypography.bodyMedium()
           )
       }
   )
   ```

2. **BottomSheets**
   ```kotlin
   ModalBottomSheet {
       ScalableText(
           text = "Options",
           style = ScaledTypography.titleLarge()
       )
   }
   ```

3. **Snackbars** (if customized)
   ```kotlin
   Snackbar {
       ScalableText(
           text = message,
           style = ScaledTypography.bodyMedium()
       )
   }
   ```

## Automated Migration Script

For bulk migration, you can use find-and-replace with these patterns:

### Pattern 1: Replace Text with ScalableText
```regex
Find:    Text\(
Replace: ScalableText(
```

### Pattern 2: Add scaledSp to fontSize
```regex
Find:    fontSize = (\d+)\.sp
Replace: fontSize = $1.scaledSp()
```

### Pattern 3: Add scaledSp to lineHeight
```regex
Find:    lineHeight = (\d+)\.sp
Replace: lineHeight = $1.scaledSp()
```

## Testing Checklist

For each screen you migrate:

- [ ] Test with Standard font size
- [ ] Test with Large font size  
- [ ] Test with Extra Large font size
- [ ] Verify no text overflow
- [ ] Verify no layout breaking
- [ ] Test on different screen sizes
- [ ] Test landscape orientation
- [ ] Verify readability

## Common Patterns to Migrate

### Pattern 1: List Items
```kotlin
// Before
@Composable
fun ListItem(title: String, subtitle: String) {
    Column {
        Text(text = title, fontSize = 16.sp)
        Text(text = subtitle, fontSize = 12.sp)
    }
}

// After
@Composable
fun ListItem(title: String, subtitle: String) {
    Column {
        ScalableText(text = title, fontSize = 16.sp)
        ScalableText(text = subtitle, fontSize = 12.sp)
    }
}
```

### Pattern 2: Headers
```kotlin
// Before
Text(
    text = "Section Header",
    fontSize = 20.sp,
    fontWeight = FontWeight.Bold
)

// After - Option A
ScalableText(
    text = "Section Header",
    fontSize = 20.sp,
    fontWeight = FontWeight.Bold
)

// After - Option B (Recommended)
Text(
    text = "Section Header",
    style = ScaledTypography.headlineSmall()
)
```

### Pattern 3: Buttons
```kotlin
// Before
Button(onClick = { }) {
    Text("Action", fontSize = 14.sp)
}

// After
Button(onClick = { }) {
    ScalableText("Action", fontSize = 14.sp)
}
```

### Pattern 4: Input Fields
```kotlin
// Before
OutlinedTextField(
    value = value,
    onValueChange = { },
    label = { Text("Label") },
    placeholder = { Text("Placeholder") }
)

// After
OutlinedTextField(
    value = value,
    onValueChange = { },
    label = { ScalableText("Label") },
    placeholder = { ScalableText("Placeholder") }
)
```

## What NOT to Scale

Keep these elements at fixed sizes:

- Icon sizes: `modifier = Modifier.size(24.dp)`
- Padding and margins: `padding(16.dp)`
- Border widths: `border(width = 1.dp)`
- Divider thickness: `Divider(thickness = 1.dp)`
- Fixed-size containers: `height(56.dp)`

## Performance Considerations

1. **CompositionLocal is efficient**: Reading `LocalFontSize` has minimal overhead
2. **Recomposition scope**: Only text elements recompose when font size changes
3. **Memory usage**: Negligible - only stores a single float scale factor
4. **Initial load**: No impact - DataStore loads asynchronously

## Troubleshooting

### Issue: Text overflow after scaling
**Solution**: Add `maxLines` and `overflow`
```kotlin
ScalableText(
    text = longText,
    fontSize = 16.sp,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis
)
```

### Issue: Layout breaking with large font
**Solution**: Use flexible layouts
```kotlin
Column(modifier = Modifier.fillMaxWidth()) {
    // Use weight() for flexible sizing
    ScalableText(
        text = text,
        modifier = Modifier.weight(1f),
        fontSize = 16.sp
    )
}
```

### Issue: Font size not updating
**Solution**: Verify FontSizeProvider wraps content
```kotlin
// In MainActivity
FontSizeProvider(fontSizeManager = fontSizePreferencesManager) {
    PulseLinkTheme {
        // All content here
    }
}
```

## Summary

By following this guide and using the three approaches provided:
1. **Extension functions** for quick fixes
2. **ScalableText** for new/refactored code
3. **ScaledTypography** for consistent styling

You can implement global font size scaling across the entire PulseLink application without changing the MVVM architecture or breaking existing functionality.

**Estimated Timeline**: 4 weeks for complete app coverage
**Recommended Approach**: Start with high-traffic screens first
**Testing Strategy**: Test each screen with all three font sizes before moving to next
