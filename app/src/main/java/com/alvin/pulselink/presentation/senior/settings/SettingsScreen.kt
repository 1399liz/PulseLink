package com.alvin.pulselink.presentation.senior.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alvin.pulselink.data.local.FontSize
import com.alvin.pulselink.presentation.common.components.SeniorBottomNavigationBar
import com.alvin.pulselink.presentation.common.theme.scaledSp

/**
 * 老人端设置界面
 * - Display: 字体大小选择
 * - Privacy & Data: 数据分享开关、清除聊天记录
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit,
    onNavigateHome: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearChatDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    
    // 监听账号删除成功状态，自动导航到登录页
    LaunchedEffect(uiState.accountDeletionSuccess) {
        if (uiState.accountDeletionSuccess) {
            onNavigateToLogin()
            viewModel.clearAccountDeletionSuccess()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontSize = 24.scaledSp(),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2C3E50)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF2C3E50)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF5F7FA))
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Display Section
            SettingsSection(
                icon = Icons.Default.Window,
                iconColor = Color(0xFF448AFF),
                title = "Display"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Font Size",
                        fontSize = 16.scaledSp(),
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF5F6F7E)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Standard
                    FontSizeOption(
                        label = "Standard",
                        isSelected = uiState.fontSize == FontSize.STANDARD,
                        onClick = { viewModel.setFontSize(FontSize.STANDARD) }
                    )

                    // Large
                    FontSizeOption(
                        label = "Large",
                        isSelected = uiState.fontSize == FontSize.LARGE,
                        onClick = { viewModel.setFontSize(FontSize.LARGE) }
                    )

                    // Extra Large
                    FontSizeOption(
                        label = "Extra Large",
                        isSelected = uiState.fontSize == FontSize.EXTRA_LARGE,
                        onClick = { viewModel.setFontSize(FontSize.EXTRA_LARGE) }
                    )
                }
            }

            // Account Security Section
            SettingsSection(
                icon = Icons.Default.Lock,
                iconColor = Color(0xFF8B5CF6),
                title = "Account Security"
            ) {
                ChangePasswordSection(
                    newPassword = uiState.newPassword,
                    confirmPassword = uiState.confirmPassword,
                    newPasswordError = uiState.newPasswordError,
                    confirmPasswordError = uiState.confirmPasswordError,
                    isLoading = uiState.isLoading,
                    successMessage = uiState.successMessage,
                    errorMessage = uiState.errorMessage,
                    onNewPasswordChanged = viewModel::onNewPasswordChanged,
                    onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
                    onChangePassword = viewModel::changePassword
                )
            }

            // Privacy & Data Section
            SettingsSection(
                icon = Icons.Default.Shield,
                iconColor = Color(0xFF9C27B0),
                title = "Privacy & Data"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Allow AI to read personal information (health / medication / reminders, etc.)
                    SettingToggleItem(
                        icon = Icons.Default.SmartToy,
                        title = "Allow AI chat to read personal information",
                        checked = uiState.allowAiReadPersonalData,
                        onCheckedChange = viewModel::toggleAllowAiReadPersonalData
                    )

                    // Share Data with Caregiver (master)
                    SettingToggleItem(
                        icon = Icons.Default.Shield,
                        title = "Share Data with Caregiver",
                        checked = uiState.shareDataWithCaregiver,
                        onCheckedChange = viewModel::toggleShareDataWithCaregiver
                    )

                    // Health Data
                    SettingToggleItem(
                        icon = null,
                        title = "Health Data",
                        checked = uiState.shareHealthDataWithCaregiver,
                        onCheckedChange = viewModel::toggleShareHealthDataWithCaregiver,
                        modifier = Modifier.padding(start = 40.dp),
                        enabled = uiState.shareDataWithCaregiver
                    )

                    // Reminder Data
                    SettingToggleItem(
                        icon = null,
                        title = "Reminder Data",
                        checked = uiState.shareReminderDataWithCaregiver,
                        onCheckedChange = viewModel::toggleShareReminderDataWithCaregiver,
                        modifier = Modifier.padding(start = 40.dp),
                        enabled = uiState.shareDataWithCaregiver
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Clear Chat History Button
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showClearChatDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFFEBEE)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = Color(0xFFE53935),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Clear Chat History",
                                fontSize = 16.scaledSp(),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFE53935)
                            )
                        }
                    }
                }
            }

            // Account Management Section
            SettingsSection(
                icon = Icons.Default.ManageAccounts,
                iconColor = Color(0xFFDC2626),
                title = "Account Management"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 调试按钮：检查认证状态
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.refreshAuthState() },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFE0F2FE)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.BugReport,
                                contentDescription = null,
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Check Auth Status (Debug)",
                                fontSize = 14.scaledSp(),
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF0284C7)
                            )
                        }
                    }
                    
                    // Delete Account Button
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDeleteAccountDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFFEE2E2)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Delete Account",
                                fontSize = 16.scaledSp(),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                    
                    // 显示错误信息
                    uiState.accountDeletionError?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 14.scaledSp(),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }

    // Clear Chat History Confirmation Dialog
    if (showClearChatDialog) {
        AlertDialog(
            onDismissRequest = { showClearChatDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Icon with circular background
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(
                                color = Color(0xFFFFE5E5),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = Color(0xFFFF3B30),
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Title
                    Text(
                        text = "Clear Chat History?",
                        fontSize = 22.scaledSp(),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2C3E50),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description
                    Text(
                        text = "This will permanently delete all your chat messages. This action cannot be undone.",
                        fontSize = 16.scaledSp(),
                        color = Color(0xFF6B7280),
                        textAlign = TextAlign.Center,
                        lineHeight = 24.scaledSp()
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    // Clear Button (Red)
                    Button(
                        onClick = {
                            viewModel.clearChatHistory()
                            showClearChatDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF3B30),
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "Clear",
                            fontSize = 17.scaledSp(),
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Cancel Button (Gray)
                    Button(
                        onClick = { showClearChatDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE5E7EB),
                            contentColor = Color(0xFF2C3E50)
                        )
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 17.scaledSp(),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            dismissButton = {}
        )
    }
    
    // Delete Account Confirmation Dialog
    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            title = null,
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Icon with circular background
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .background(
                                color = Color(0xFFFEE2E2),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Title
                    Text(
                        text = "Delete Account?",
                        fontSize = 22.scaledSp(),
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2C3E50),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Description
                    Text(
                        text = "This will permanently delete your account and all associated data. This action cannot be undone.",
                        fontSize = 16.scaledSp(),
                        color = Color(0xFF6B7280),
                        textAlign = TextAlign.Center,
                        lineHeight = 24.scaledSp()
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    // Warning note
                    Text(
                        text = "⚠️ You must ensure all caregivers have removed you from their list first.",
                        fontSize = 14.scaledSp(),
                        color = Color(0xFFDC2626),
                        textAlign = TextAlign.Center,
                        lineHeight = 20.scaledSp(),
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    // Delete Button (Red)
                    Button(
                        onClick = {
                            viewModel.deleteSeniorAccount()
                            showDeleteAccountDialog = false
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        enabled = !uiState.isDeletingAccount
                    ) {
                        if (uiState.isDeletingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = Color.White
                            )
                        } else {
                            Text(
                                text = "Delete Permanently",
                                fontSize = 17.scaledSp(),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Cancel Button (Gray)
                    Button(
                        onClick = { showDeleteAccountDialog = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE5E7EB),
                            contentColor = Color(0xFF2C3E50)
                        ),
                        enabled = !uiState.isDeletingAccount
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 17.scaledSp(),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            },
            dismissButton = {}
        )
    }
}

@Composable
private fun SettingsSection(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Section Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = iconColor.copy(alpha = 0.1f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = title,
                fontSize = 20.scaledSp(),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2C3E50)
            )
        }

        // Content Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            elevation = CardDefaults.cardElevation(2.dp)
        ) {
            Box(modifier = Modifier.padding(20.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun FontSizeOption(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF448AFF) else Color(0xFFF9FAFB)
        ),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.TextFields,
                contentDescription = null,
                tint = if (isSelected) Color.White else Color(0xFF5F6F7E),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                fontSize = 16.scaledSp(),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isSelected) Color.White else Color(0xFF2C3E50),
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ChangePasswordSection(
    newPassword: String,
    confirmPassword: String,
    newPasswordError: String?,
    confirmPasswordError: String?,
    isLoading: Boolean,
    successMessage: String?,
    errorMessage: String?,
    onNewPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onChangePassword: () -> Unit
) {
    var newPasswordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Change your password to keep your account secure",
            fontSize = 14.scaledSp(),
            color = Color(0xFF6B7280),
            lineHeight = 20.sp
        )

        // Success Message
        successMessage?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFD1FAE5)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF059669)
                    )
                    Text(
                        text = message,
                        fontSize = 14.scaledSp(),
                        color = Color(0xFF059669)
                    )
                }
            }
        }

        // Error Message
        errorMessage?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFEE2E2)
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = Color(0xFFDC2626)
                    )
                    Text(
                        text = message,
                        fontSize = 14.scaledSp(),
                        color = Color(0xFFDC2626)
                    )
                }
            }
        }

        // New Password
        Text(
            text = "New Password",
            fontSize = 14.scaledSp(),
            fontWeight = FontWeight.Medium,
            color = Color(0xFF64748B)
        )
        OutlinedTextField(
            value = newPassword,
            onValueChange = onNewPasswordChanged,
            placeholder = { 
                Text(
                    "Enter new password",
                    color = Color(0xFFBDBDBD),
                    fontSize = 14.scaledSp()
                ) 
            },
            visualTransformation = if (newPasswordVisible) 
                VisualTransformation.None 
            else 
                PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                    Icon(
                        imageVector = if (newPasswordVisible) 
                            Icons.Default.Visibility 
                        else 
                            Icons.Default.VisibilityOff,
                        contentDescription = "Toggle password visibility",
                        tint = Color(0xFF9CA3AF)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFF9FAFB),
                focusedContainerColor = Color.White,
                unfocusedBorderColor = Color(0xFFE5E7EB),
                focusedBorderColor = Color(0xFF8B5CF6)
            ),
            isError = newPasswordError != null
        )
        newPasswordError?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.scaledSp()
            )
        }

        // Confirm New Password
        Text(
            text = "Confirm New Password",
            fontSize = 14.scaledSp(),
            fontWeight = FontWeight.Medium,
            color = Color(0xFF64748B)
        )
        OutlinedTextField(
            value = confirmPassword,
            onValueChange = onConfirmPasswordChanged,
            placeholder = { 
                Text(
                    "Confirm new password",
                    color = Color(0xFFBDBDBD),
                    fontSize = 14.scaledSp()
                ) 
            },
            visualTransformation = if (confirmPasswordVisible) 
                VisualTransformation.None 
            else 
                PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                    Icon(
                        imageVector = if (confirmPasswordVisible) 
                            Icons.Default.Visibility 
                        else 
                            Icons.Default.VisibilityOff,
                        contentDescription = "Toggle password visibility",
                        tint = Color(0xFF9CA3AF)
                    )
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xFFF9FAFB),
                focusedContainerColor = Color.White,
                unfocusedBorderColor = Color(0xFFE5E7EB),
                focusedBorderColor = Color(0xFF8B5CF6)
            ),
            isError = confirmPasswordError != null
        )
        confirmPasswordError?.let { error ->
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.scaledSp()
            )
        }

        // Change Password Button
        Button(
            onClick = onChangePassword,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF8B5CF6),
                disabledContainerColor = Color(0xFFD1D5DB)
            ),
            enabled = !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White
                )
            } else {
                Text(
                    text = "Change Password",
                    fontSize = 16.scaledSp(),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SettingToggleItem(
    icon: ImageVector?,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = Color(0xFF5F6F7E),
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                fontSize = 16.scaledSp(),
                fontWeight = FontWeight.Normal,
                color = if (enabled) Color(0xFF2C3E50) else Color(0xFF9E9E9E),
                modifier = Modifier.weight(1f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF9C27B0),
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFE0E0E0)
            )
        )
    }
}
