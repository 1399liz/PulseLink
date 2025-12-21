package com.alvin.pulselink.presentation.common.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.alvin.pulselink.presentation.common.theme.scaledSp

@Composable
fun SeniorBottomNavigationBar(
    selectedItem: Int,
    onItemSelected: (Int) -> Unit,
    enableVoiceInput: Boolean = false,
    isRecording: Boolean = false,
    recordingAmplitude: Float = 0f,
    swipeOffset: Float = 0f,
    onSwipeOffsetChange: (Float) -> Unit = {},
    showCancelHint: Boolean = false,
    onShowCancelHintChange: (Boolean) -> Unit = {},
    onMicPressed: () -> Unit = {},
    onMicReleased: () -> Unit = {},
    onMicCancelled: () -> Unit = {}
) {
    val cancelThreshold = 120f // 上滑超过120dp取消
    
    Box(modifier = Modifier.fillMaxWidth()) {
        NavigationBar(
            containerColor = Color.White,
            tonalElevation = 8.dp
        ) {
            NavigationBarItem(
                icon = { Icon(imageVector = Icons.Default.Home, contentDescription = "Home") },
                label = { Text("Home", fontSize = 11.scaledSp()) },
                selected = selectedItem == 0,
                onClick = { onItemSelected(0) },
                modifier = Modifier.weight(1f)
            )

            // Spacer for FAB
            Spacer(modifier = Modifier.weight(1f))

            NavigationBarItem(
                icon = { Icon(imageVector = Icons.Default.Person, contentDescription = "Profile") },
                label = { Text("Profile", fontSize = 11.scaledSp()) },
                selected = selectedItem == 2,
                onClick = { onItemSelected(2) },
                modifier = Modifier.weight(1f)
            )
        }
        
        // Floating Action Button positioned absolutely - 完全静态，不受手势影响
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-20).dp),
            contentAlignment = Alignment.TopCenter
        ) {
            // Custom FAB with full gesture control
            Surface(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape
                    )
                    .pointerInput(enableVoiceInput) {
                        if (enableVoiceInput) {
                            // Voice input mode: 支持上滑取消
                            awaitEachGesture {
                                // 等待按下事件
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downPosition = down.position
                                down.consume()
                                
                                // 重置状态
                                onSwipeOffsetChange(0f)
                                onShowCancelHintChange(false)
                                
                                // 触发录音开始
                                onMicPressed()
                                
                                var isCancelled = false
                                
                                // 监听拖动事件 - 只处理手势，不影响布局
                                do {
                                    val event = awaitPointerEvent()
                                    var isReleased = false
                                    
                                    event.changes.forEach { change ->
                                        if (change.id == down.id) {
                                            val currentPosition = change.position
                                            val deltaY = currentPosition.y - downPosition.y
                                            
                                            // 计算上滑距离（负值表示向上）- 通过回调更新状态
                                            val offset = -deltaY
                                            onSwipeOffsetChange(offset)
                                            
                                            // 上滑超过阈值时显示取消提示
                                            onShowCancelHintChange(offset > 80f)
                                            
                                            // 判断是否取消
                                            if (offset > cancelThreshold) {
                                                isCancelled = true
                                            }
                                            
                                            // 消费所有事件防止传递
                                            change.consume()
                                            
                                            // 检查是否松手
                                            if (!change.pressed) {
                                                isReleased = true
                                            }
                                        }
                                    }
                                } while (!isReleased)
                                
                                // 重置状态
                                onSwipeOffsetChange(0f)
                                onShowCancelHintChange(false)
                                
                                // 根据是否取消调用不同回调
                                if (isCancelled) {
                                    onMicCancelled()
                                } else {
                                    onMicReleased()
                                }
                            }
                        } else {
                            // Navigation mode: single tap
                            detectTapGestures(
                                onPress = {
                                    tryAwaitRelease()
                                    onItemSelected(1)
                                }
                            )
                        }
                    },
                shape = CircleShape,
                color = if (isRecording) Color(0xFFFF5252) else Color(0xFF448AFF)
            ) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = if (enableVoiceInput) "Long press to speak" else "Voice Assistant",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }
    }
}