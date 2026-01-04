package com.alvin.pulselink.presentation.senior.reminder

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvin.pulselink.presentation.common.theme.scaledSp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(
    onNavigateBack: () -> Unit,
    viewModel: ReminderViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reminders") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            uiState.medicationBatch?.let { batch ->
                MedicationBatchCard(
                    batch = batch,
                    onToggleMedication = { index ->
                        viewModel.toggleMedicationCheck(index)
                    },
                    onConfirm = {
                        viewModel.confirmBatchTaken()
                        onNavigateBack()
                    },
                    onCancel = onNavigateBack
                )
            } ?: run {
                EmptyReminderState()
            }
        }
    }
}

@Composable
fun MedicationBatchCard(
    batch: MedicationBatch,
    onToggleMedication: (Int) -> Unit,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    val cardPadding = when {
        fontScale > 1.5f -> 12.dp
        fontScale > 1.3f -> 16.dp
        else -> 24.dp
    }
    
    val contentPadding = when {
        fontScale > 1.5f -> 16.dp
        fontScale > 1.3f -> 20.dp
        else -> 32.dp
    }
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(cardPadding),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 4.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
        ) {
            // 时钟图标
            val iconSize = when {
                fontScale > 1.5f -> 70.dp
                fontScale > 1.3f -> 80.dp
                else -> 100.dp
            }
            
            val iconInnerSize = when {
                fontScale > 1.5f -> 35.dp
                fontScale > 1.3f -> 40.dp
                else -> 50.dp
            }
            
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .align(Alignment.CenterHorizontally)
                    .clip(CircleShape)
                    .background(Color(0xFFFFE8D6)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Medicine",
                    modifier = Modifier.size(iconInnerSize),
                    tint = Color(0xFFFF8C42)
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // 大标题：该吃药了�?
            Text(
                text = "Time to Take Medicine!",
                fontSize = when {
                    fontScale > 1.5f -> 18.sp
                    fontScale > 1.3f -> 22.sp
                    else -> 26.sp
                },
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2C3E50),
                modifier = Modifier.align(Alignment.CenterHorizontally),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // 时间段标�?
            Text(
                text = "${batch.timeLabel} Period (around ${batch.primaryTime})",
                fontSize = when {
                    fontScale > 1.5f -> 13.sp
                    fontScale > 1.3f -> 15.sp
                    else -> 18.sp
                },
                color = Color.Gray,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 16.dp else if (fontScale > 1.3f) 24.dp else 32.dp))
            
            // 药物清单
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFAF9F6)
            ) {
                Column(
                    modifier = Modifier.padding(
                        when {
                            fontScale > 1.5f -> 12.dp
                            fontScale > 1.3f -> 16.dp
                            else -> 20.dp
                        }
                    )
                ) {
                    Text(
                        text = "Today's Medication List",
                        fontSize = when {
                            fontScale > 1.5f -> 13.sp
                            fontScale > 1.3f -> 14.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2C3E50)
                    )
                    
                    Spacer(modifier = Modifier.height(if (fontScale > 1.3f) 8.dp else 16.dp))
                    
                    batch.medications.forEachIndexed { index, medication ->
                        MedicationCheckItem(
                            medication = medication,
                            onToggle = { onToggleMedication(index) }
                        )
                        
                        if (index < batch.medications.size - 1) {
                            Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 6.dp else if (fontScale > 1.3f) 8.dp else 12.dp))
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 16.dp else if (fontScale > 1.3f) 24.dp else 32.dp))
            
            // 底部按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (fontScale > 1.3f) 8.dp else 12.dp)
            ) {
                // 取消按钮
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .weight(1f)
                        .height(
                            when {
                                fontScale > 1.5f -> 48.dp
                                fontScale > 1.3f -> 52.dp
                                else -> 56.dp
                            }
                        ),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.Gray
                    )
                ) {
                    Text(
                        text = "Later",
                        fontSize = when {
                            fontScale > 1.5f -> 13.sp
                            fontScale > 1.3f -> 14.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.Medium
                    )
                }
                
                // 确认全部服用按钮
                Button(
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(2f)
                        .height(
                            when {
                                fontScale > 1.5f -> 48.dp
                                fontScale > 1.3f -> 52.dp
                                else -> 56.dp
                            }
                        ),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(
                            when {
                                fontScale > 1.5f -> 18.dp
                                fontScale > 1.3f -> 20.dp
                                else -> 24.dp
                            }
                        )
                    )
                    Spacer(modifier = Modifier.width(if (fontScale > 1.5f) 4.dp else 8.dp))
                    Text(
                        text = "Confirm",
                        fontSize = when {
                            fontScale > 1.5f -> 14.sp
                            fontScale > 1.3f -> 16.sp
                            else -> 18.sp
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun MedicationCheckItem(
    medication: MedicationItem,
    onToggle: () -> Unit
) {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (medication.isChecked) Color(0xFFE8F5E9) else Color.White)
            .padding(
                when {
                    fontScale > 1.5f -> 8.dp
                    fontScale > 1.3f -> 12.dp
                    else -> 16.dp
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 复选框
        Checkbox(
            checked = medication.isChecked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = Color(0xFF4CAF50),
                uncheckedColor = Color.Gray
            )
        )
        
        Spacer(modifier = Modifier.width(if (fontScale > 1.5f) 6.dp else if (fontScale > 1.3f) 8.dp else 12.dp))
        
        // 药片图标
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(
                when {
                    fontScale > 1.5f -> 24.dp
                    fontScale > 1.3f -> 28.dp
                    else -> 32.dp
                }
            ),
            tint = if (medication.isChecked) Color(0xFF4CAF50) else Color.Gray
        )
        
        Spacer(modifier = Modifier.width(if (fontScale > 1.5f) 6.dp else if (fontScale > 1.3f) 8.dp else 12.dp))
        
        // 药物信息
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = medication.name,
                fontSize = when {
                    fontScale > 1.5f -> 14.sp
                    fontScale > 1.3f -> 16.sp
                    else -> 18.sp
                },
                fontWeight = FontWeight.SemiBold,
                color = if (medication.isChecked) Color(0xFF2C3E50) else Color.Gray,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${medication.dosage} · ${medication.time}",
                fontSize = when {
                    fontScale > 1.5f -> 11.sp
                    fontScale > 1.3f -> 12.sp
                    else -> 14.sp
                },
                color = Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EmptyReminderState() {
    val density = LocalDensity.current
    val fontScale = density.fontScale
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(
                when {
                    fontScale > 1.5f -> 24.dp
                    fontScale > 1.3f -> 32.dp
                    else -> 48.dp
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // 大图�?
        Box(
            modifier = Modifier
                .size(
                    when {
                        fontScale > 1.5f -> 100.dp
                        fontScale > 1.3f -> 130.dp
                        else -> 160.dp
                    }
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFE8F5E9),
                            Color(0xFFC8E6C9)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(
                    when {
                        fontScale > 1.5f -> 50.dp
                        fontScale > 1.3f -> 65.dp
                        else -> 80.dp
                    }
                ),
                tint = Color(0xFF4CAF50)
            )
        }
        
        Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 16.dp else if (fontScale > 1.3f) 24.dp else 32.dp))
        
        // 主标�?
        Text(
            text = "All Done!",
            fontSize = when {
                fontScale > 1.5f -> 20.sp
                fontScale > 1.3f -> 24.sp
                else -> 28.sp
            },
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2C3E50)
        )
        
        Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 6.dp else 12.dp))
        
        // 副标�?
        Text(
            text = "No medications to take right now\nKeep up the healthy lifestyle!",
            fontSize = when {
                fontScale > 1.5f -> 13.sp
                fontScale > 1.3f -> 14.sp
                else -> 16.sp
            },
            color = Color.Gray,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = when {
                fontScale > 1.5f -> 18.sp
                fontScale > 1.3f -> 20.sp
                else -> 24.sp
            }
        )
        
        Spacer(modifier = Modifier.height(if (fontScale > 1.5f) 16.dp else if (fontScale > 1.3f) 24.dp else 32.dp))
        
        // 温馨提示卡片
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFFFFF3E0)
        ) {
            Row(
                modifier = Modifier.padding(
                    when {
                        fontScale > 1.5f -> 12.dp
                        fontScale > 1.3f -> 16.dp
                        else -> 20.dp
                    }
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFFF9800),
                    modifier = Modifier.size(
                        when {
                            fontScale > 1.5f -> 24.dp
                            fontScale > 1.3f -> 28.dp
                            else -> 32.dp
                        }
                    )
                )
                
                Spacer(modifier = Modifier.width(if (fontScale > 1.5f) 8.dp else if (fontScale > 1.3f) 12.dp else 16.dp))
                
                Column {
                    Text(
                        text = "Reminder",
                        fontSize = when {
                            fontScale > 1.5f -> 12.sp
                            fontScale > 1.3f -> 13.sp
                            else -> 14.sp
                        },
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2C3E50)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "We'll notify you when there's a new medication reminder",
                        fontSize = when {
                            fontScale > 1.5f -> 11.sp
                            fontScale > 1.3f -> 12.sp
                            else -> 13.sp
                        },
                        color = Color(0xFF616161),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Deprecated("使用 MedicationBatchCard 代替")
@Composable
fun MedicationReminderCard(
    reminder: MedicationReminder,
    onTaken: () -> Unit,
    onCannotTake: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 4.dp
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pill icon
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFE8D6)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check, // Using placeholder, ideally use pill icon
                    contentDescription = "Medicine",
                    modifier = Modifier.size(60.dp),
                    tint = Color(0xFFFF8C42)
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Title
            Text(
                text = "Time to Take Medicine",
                fontSize = 28.scaledSp(),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2C3E50)
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Medication details card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFAF9F6)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Medication",
                        fontSize = 14.scaledSp(),
                        color = Color.Gray
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = reminder.medicationName,
                        fontSize = 20.scaledSp(),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2C3E50)
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Dosage",
                                fontSize = 14.scaledSp(),
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = reminder.dosage,
                                fontSize = 18.scaledSp(),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF2C3E50)
                            )
                        }
                        
                        Column(
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Time",
                                fontSize = 14.scaledSp(),
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = reminder.time,
                                fontSize = 18.scaledSp(),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF2C3E50)
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Can't Take Now button
                Button(
                    onClick = onCannotTake,
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFF5252)
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Can't Take\nNow",
                            fontSize = 16.scaledSp(),
                            fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
                
                // Taken button
                Button(
                    onClick = onTaken,
                    modifier = Modifier
                        .weight(1f)
                        .height(72.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4CAF50)
                    )
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Taken",
                            fontSize = 16.scaledSp(),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
