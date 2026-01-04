package com.alvin.pulselink.presentation.senior.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alvin.pulselink.presentation.common.theme.scaledSp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alvin.pulselink.presentation.common.components.SeniorBottomNavigationBar
import com.alvin.pulselink.presentation.common.components.PulseLinkScaffold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthReportScreen(
    viewModel: HealthReportViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToAssistant: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedItem by remember { mutableStateOf(0) }
    
    // Reset saved state after showing Hero overlay
    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            viewModel.resetSavedState()
        }
    }
    
    PulseLinkScaffold(
        uiEventFlow = viewModel.uiEvent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Health Report",
                        fontSize = 24.scaledSp(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF00E676)
                )
            )
        },
        bottomBar = {
            SeniorBottomNavigationBar(
                selectedItem = selectedItem,
                onItemSelected = {
                    selectedItem = it
                    when (it) {
                        0 -> onNavigateToHome()
                        1 -> onNavigateToAssistant()
                        2 -> onNavigateToProfile()
                    }
                }
            )
        }
    ) { paddingValues ->
        // 获取屏幕配置和字体缩放
        val configuration = LocalConfiguration.current
        val density = LocalDensity.current
        val fontScale = density.fontScale
        val screenHeight = configuration.screenHeightDp
        
        // 动态计算间距，适配小屏和大字体
        val verticalSpacing = when {
            screenHeight < 700 || fontScale > 1.3f -> 12.dp
            screenHeight < 800 -> 16.dp
            else -> 24.dp
        }
        
        val topSpacing = when {
            screenHeight < 700 || fontScale > 1.3f -> 8.dp
            else -> 16.dp
        }
        
        val contentPadding = when {
            screenHeight < 700 -> 16.dp
            else -> 24.dp
        }
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF0F4F8),
                            Color(0xFFE8EEF2)
                        )
                    )
                )
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(topSpacing))
            
            // Instruction Text
            Text(
                text = "Enter your health information",
                fontSize = 20.scaledSp(),
                fontWeight = FontWeight.Medium,
                color = Color(0xFF2C3E50),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(verticalSpacing * 1.5f))
            
            // High Pressure (Systolic)
            HealthReportInputField(
                label = "High Pressure (Systolic)",
                value = uiState.systolicPressure,
                onValueChange = viewModel::onSystolicPressureChange,
                placeholder = "---"
            )
            
            Spacer(modifier = Modifier.height(verticalSpacing))
            
            // Low Pressure (Diastolic)
            HealthReportInputField(
                label = "Low Pressure (Diastolic)",
                value = uiState.diastolicPressure,
                onValueChange = viewModel::onDiastolicPressureChange,
                placeholder = "--"
            )
            
            Spacer(modifier = Modifier.height(verticalSpacing))
            
            // Heart Rate
            HealthReportInputField(
                label = "Heart Rate (bpm)",
                value = uiState.heartRate,
                onValueChange = viewModel::onHeartRateChange,
                placeholder = "--"
            )
            
            Spacer(modifier = Modifier.height(verticalSpacing * 2f))
            
            // Save Button
            val hasInput = uiState.systolicPressure.isNotEmpty() && 
                          uiState.diastolicPressure.isNotEmpty() && 
                          uiState.heartRate.isNotEmpty()
            
            Button(
                onClick = { viewModel.saveHealthData() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (hasInput) Color(0xFF00E676) else Color(0xFFD0D5DD),
                    contentColor = Color.White
                ),
                enabled = !uiState.isLoading
            ) {
                if (uiState.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save Record",
                        fontSize = 18.scaledSp(),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            
            // 底部额外空间，确保按钮上方有足够空间
            Spacer(modifier = Modifier.height(verticalSpacing))
        }
    }
}

@Composable
private fun HealthReportInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val screenHeight = configuration.screenHeightDp
    
    // 动态计算输入框高度
    val fieldHeight = when {
        screenHeight < 700 || fontScale > 1.3f -> 80.dp
        else -> 100.dp
    }
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            fontSize = 16.scaledSp(),
            fontWeight = FontWeight.Medium,
            color = Color(0xFF2C3E50),
            modifier = Modifier.padding(bottom = 12.dp)
        )
        
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = 24.scaledSp(),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD0D5DD),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier
                .fillMaxWidth()
                .height(fieldHeight),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color.White,
                focusedContainerColor = Color.White,
                unfocusedBorderColor = Color(0xFFD0D5DD),
                focusedBorderColor = Color(0xFF00E676)
            ),
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(
                fontSize = 24.scaledSp(),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = Color(0xFF2C3E50)
            )
        )
    }
}

// Local BottomNavigationBar removed in favor of shared SeniorBottomNavigationBar
