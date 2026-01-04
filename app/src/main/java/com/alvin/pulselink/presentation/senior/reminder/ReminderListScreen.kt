package com.alvin.pulselink.presentation.senior.reminder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvin.pulselink.presentation.common.theme.scaledSp
import kotlin.math.min
import androidx.hilt.navigation.compose.hiltViewModel
import com.alvin.pulselink.presentation.common.components.SeniorBottomNavigationBar
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderListScreen(
    onNavigateBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToProfile: () -> Unit,
    viewModel: ReminderListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedItem by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    Scaffold(
        containerColor = Color(0xFFF5F5F5),
        bottomBar = {
            SeniorBottomNavigationBar(
                selectedItem = selectedItem,
                onItemSelected = {
                    selectedItem = it
                    when (it) {
                        0 -> onNavigateToHome()
                        2 -> onNavigateToProfile()
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Header Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                shadowElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = when {
                            fontScale > 1.5f -> 12.dp
                            fontScale > 1.3f -> 16.dp
                            else -> 24.dp
                        },
                        vertical = when {
                            fontScale > 1.5f -> 12.dp
                            fontScale > 1.3f -> 16.dp
                            else -> 24.dp
                        }
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .size(when {
                                    fontScale > 1.5f -> 40.dp
                                    fontScale > 1.3f -> 44.dp
                                    else -> 48.dp
                                })
                                .clip(CircleShape)
                                .background(Color(0xFF4A90E2))
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(when {
                                    fontScale > 1.5f -> 20.dp
                                    else -> 24.dp
                                })
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(when {
                            fontScale > 1.5f -> 10.dp
                            fontScale > 1.3f -> 12.dp
                            else -> 16.dp
                        }))
                        
                        Column {
                            Text(
                                text = "Today's",
                                fontSize = when {
                                    fontScale > 1.5f -> 14.sp
                                    fontScale > 1.3f -> 18.sp
                                    else -> 24.sp
                                },
                                color = Color(0xFF2C3E50)
                            )
                            Text(
                                text = "Reminders",
                                fontSize = when {
                                    fontScale > 1.5f -> 18.sp
                                    fontScale > 1.3f -> 24.sp
                                    else -> 32.sp
                                },
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2C3E50)
                            )
                            Text(
                                text = formatDate(uiState.date),
                                fontSize = when {
                                    fontScale > 1.5f -> 12.sp
                                    fontScale > 1.3f -> 14.sp
                                    else -> 16.sp
                                },
                                color = Color.Gray
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(when {
                        fontScale > 1.5f -> 12.dp
                        fontScale > 1.3f -> 16.dp
                        else -> 24.dp
                    }))
                    
                    // Status Summary Cards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusCard(
                            count = uiState.takenCount,
                            label = "Taken",
                            icon = Icons.Default.Check,
                            backgroundColor = Color(0xFFE8F5E9),
                            iconColor = Color(0xFF4CAF50),
                            textColor = Color(0xFF4CAF50),
                            modifier = Modifier.weight(1f)
                        )
                        
                        StatusCard(
                            count = uiState.pendingCount,
                            label = "Pending",
                            icon = Icons.Default.Schedule,
                            backgroundColor = Color(0xFFE3F2FD),
                            iconColor = Color(0xFF2196F3),
                            textColor = Color(0xFF2196F3),
                            modifier = Modifier.weight(1f)
                        )
                        
                        StatusCard(
                            count = uiState.missedCount,
                            label = "Missed",
                            icon = Icons.Default.Close,
                            backgroundColor = Color(0xFFFFEBEE),
                            iconColor = Color(0xFFE53935),
                            textColor = Color(0xFFE53935),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            
            // Reminders List
            if (uiState.reminders.isEmpty()) {
                EmptyRemindersState()
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.reminders) { reminder ->
                        ReminderItemCard(reminder = reminder)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRemindersState() {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenHeight = configuration.screenHeightDp
    
    // 动态调整尺寸
    val outerCircleSize = when {
        fontScale > 1.5f -> 70.dp
        screenHeight < 700 || fontScale > 1.3f -> 85.dp
        else -> 140.dp
    }
    
    val innerCircleSize = when {
        fontScale > 1.5f -> 50.dp
        screenHeight < 700 || fontScale > 1.3f -> 60.dp
        else -> 100.dp
    }
    
    val iconSize = when {
        fontScale > 1.5f -> 26.dp
        screenHeight < 700 || fontScale > 1.3f -> 32.dp
        else -> 56.dp
    }
    
    val verticalSpacing = when {
        fontScale > 1.5f -> 6.dp
        screenHeight < 700 || fontScale > 1.5f -> 10.dp
        fontScale > 1.3f -> 12.dp
        else -> 36.dp
    }
    
    val sidePadding = when {
        fontScale > 1.5f -> 10.dp
        fontScale > 1.3f -> 12.dp
        else -> 32.dp
    }
    
    val topSpacing = when {
        fontScale > 1.5f -> 8.dp
        screenHeight < 700 || fontScale > 1.5f -> 12.dp
        fontScale > 1.3f -> 20.dp
        else -> 60.dp
    }
    
    val cardSpacing = when {
        fontScale > 1.5f -> 10.dp
        fontScale > 1.3f -> 14.dp
        else -> 48.dp
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = sidePadding)
            .padding(top = 6.dp, bottom = when {
                fontScale > 1.5f -> 100.dp
                fontScale > 1.3f -> 70.dp
                else -> 12.dp
            }),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(modifier = Modifier.height(topSpacing))
        
        // Animated icon background
        Box(
            modifier = Modifier
                .size(outerCircleSize)
                .background(
                    color = Color(0xFFE8F5E9),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(innerCircleSize)
                    .background(
                        color = Color(0xFFC8E6C9),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "No reminders",
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(iconSize)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(verticalSpacing))
        
        Text(
            text = "All Done!",
            fontSize = when {
                fontScale > 1.5f -> 16.sp
                fontScale > 1.3f -> 20.sp
                else -> 32.sp
            },
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2C3E50),
            lineHeight = when {
                fontScale > 1.5f -> 20.sp
                fontScale > 1.3f -> 24.sp
                else -> 38.sp
            }
        )
        
        Spacer(modifier = Modifier.height(when {
            fontScale > 1.5f -> 4.dp
            fontScale > 1.3f -> 6.dp
            else -> 10.dp
        }))
        
        Text(
            text = "No medications to take right now",
            fontSize = when {
                fontScale > 1.5f -> 12.sp
                fontScale > 1.3f -> 14.sp
                else -> 18.sp
            },
            color = Color(0xFF6B7280),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = when {
                fontScale > 1.5f -> 16.sp
                fontScale > 1.3f -> 18.sp
                else -> 24.sp
            }
        )
        
        Spacer(modifier = Modifier.height(when {
            fontScale > 1.5f -> 4.dp
            fontScale > 1.3f -> 6.dp
            else -> 8.dp
        }))
        
        Text(
            text = "Keep up the healthy lifestyle!",
            fontSize = when {
                fontScale > 1.5f -> 10.sp
                fontScale > 1.3f -> 12.sp
                else -> 16.sp
            },
            color = Color(0xFF9CA3AF),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = when {
                fontScale > 1.5f -> 16.sp
                fontScale > 1.3f -> 18.sp
                else -> 20.sp
            }
        )
        
        Spacer(modifier = Modifier.height(cardSpacing))
        
        // Decorative card with tips
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFFFF3E0),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (fontScale > 1.3f) 12.dp else 16.dp,
                    vertical = if (fontScale > 1.3f) 12.dp else 16.dp
                ),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFFF9800),
                    modifier = Modifier.size(if (fontScale > 1.3f) 24.dp else 28.dp)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Reminders",
                        fontSize = when {
                            fontScale > 1.5f -> 12.sp
                            fontScale > 1.3f -> 14.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2C3E50),
                        lineHeight = when {
                            fontScale > 1.5f -> 16.sp
                            fontScale > 1.3f -> 18.sp
                            else -> 20.sp
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "We'll notify you when there's a new medication reminder",
                        fontSize = when {
                            fontScale > 1.5f -> 11.sp
                            fontScale > 1.3f -> 12.sp
                            else -> 14.sp
                        },
                        color = Color(0xFF6B7280),
                        lineHeight = when {
                            fontScale > 1.5f -> 15.sp
                            fontScale > 1.3f -> 17.sp
                            else -> 19.sp
                        }
                    )
                }
            }
        }

    }
}

@Composable
fun StatusCard(
    count: Int,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    backgroundColor: Color,
    iconColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    val cardHeight = when {
        fontScale > 1.5f -> 90.dp
        fontScale > 1.3f -> 100.dp
        else -> 110.dp
    }
    
    Surface(
        modifier = modifier.height(cardHeight),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(if (fontScale > 1.3f) 20.dp else 24.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = count.toString(),
                fontSize = when {
                    fontScale > 1.5f -> 24.sp
                    fontScale > 1.3f -> 28.sp
                    else -> 32.sp
                },
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = when {
                    fontScale > 1.5f -> 11.sp
                    fontScale > 1.3f -> 13.sp
                    else -> 15.sp
                },
                fontWeight = FontWeight.Medium,
                color = textColor
            )
        }
    }
}

@Composable
fun ReminderItemCard(reminder: ReminderItem) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    val (backgroundColor, borderColor, statusColor, statusText, statusIcon) = when (reminder.status) {
        ReminderStatus.TAKEN -> ReminderCardColors(
            background = Color(0xFFE8F5E9),
            border = Color(0xFF4CAF50),
            statusColor = Color(0xFF4CAF50),
            statusText = "Taken",
            icon = Icons.Default.Check
        )
        ReminderStatus.PENDING -> ReminderCardColors(
            background = Color(0xFFE3F2FD),
            border = Color(0xFF2196F3),
            statusColor = Color(0xFF2196F3),
            statusText = "Pending",
            icon = Icons.Default.Schedule
        )
        ReminderStatus.MISSED -> ReminderCardColors(
            background = Color(0xFFFFEBEE),
            border = Color(0xFFE53935),
            statusColor = Color(0xFFE53935),
            statusText = "Missed",
            icon = Icons.Default.Close
        )
        ReminderStatus.SKIPPED -> ReminderCardColors(
            background = Color(0xFFFFF3E0),
            border = Color(0xFFFF9800),
            statusColor = Color(0xFFFF9800),
            statusText = "Skipped",
            icon = Icons.Default.Remove
        )
    }
    
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        border = androidx.compose.foundation.BorderStroke(2.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(if (fontScale > 1.3f) 28.dp else 32.dp)
                    )
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reminder.time,
                            fontSize = when {
                                fontScale > 1.5f -> 18.sp
                                fontScale > 1.3f -> 20.sp
                                else -> 24.sp
                            },
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF2C3E50)
                        )
                        
                        Spacer(modifier = Modifier.height(6.dp))
                        
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.MedicalServices,
                                contentDescription = null,
                                modifier = Modifier.size(if (fontScale > 1.3f) 14.dp else 16.dp),
                                tint = Color.Gray
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = reminder.medicationName,
                                fontSize = when {
                                    fontScale > 1.5f -> 13.sp
                                    fontScale > 1.3f -> 14.sp
                                    else -> 16.sp
                                },
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF2C3E50),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        
                        Spacer(modifier = Modifier.height(4.dp))
                        
                        Text(
                            text = reminder.dosage,
                            fontSize = when {
                                fontScale > 1.5f -> 12.sp
                                fontScale > 1.3f -> 13.sp
                                else -> 14.sp
                            },
                            color = Color.Gray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                Spacer(modifier = Modifier.width(8.dp))
                
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.1f)
                ) {
                    Text(
                        text = statusText,
                        fontSize = when {
                            fontScale > 1.5f -> 12.sp
                            fontScale > 1.3f -> 13.sp
                            else -> 14.sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

// Local BottomNavigationBar removed in favor of shared SeniorBottomNavigationBar

private data class ReminderCardColors(
    val background: Color,
    val border: Color,
    val statusColor: Color,
    val statusText: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun formatDate(date: java.time.LocalDate): String {
    val formatter = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)
    return date.format(formatter)
}
