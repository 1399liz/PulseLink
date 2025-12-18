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
    onNavigateToPermissionManagement: () -> Unit = {}, // ⭐ 新增权限管理导航
    onNavigateHome: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onAccountDeleted: () -> Unit = {} // 添加账户删除回调
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearChatDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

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
                            tint = Color(0xFF448AFF)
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
            // ⭐ Permission Management Section
            SettingsSection(
                icon = Icons.Default.Security,
                iconColor = Color(0xFFFF6B6B),
                title = "权限管理"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "管理护理者的访问权限和审批权限",
                        fontSize = 14.scaledSp(),
                        color = Color(0xFF5F6F7E),
                        lineHeight = 20.scaledSp()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // 进入权限管理页面的按钮
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNavigateToPermissionManagement() },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFFF0F4FF)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ManageAccounts,
                                    contentDescription = null,
                                    tint = Color(0xFF448AFF),
                                    modifier = Modifier.size(24.dp)
                                )
                                Text(
                                    text = "管理护理者权限",
                                    fontSize = 16.scaledSp(),
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF2C3E50)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color(0xFF5F6F7E)
                            )
                        }
                    }
                }
            }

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

            // Privacy & Data Section
            SettingsSection(
                icon = Icons.Default.Shield,
                iconColor = Color(0xFF9C27B0),
                title = "Privacy & Data"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Share Data with Family
                    SettingToggleItem(
                        icon = Icons.Default.Shield,
                        title = "Share Data with Family",
                        checked = uiState.shareDataWithFamily,
                        onCheckedChange = viewModel::toggleShareDataWithFamily
                    )

                    // Health Data
                    SettingToggleItem(
                        icon = null,
                        title = "Health Data",
                        checked = uiState.healthData,
                        onCheckedChange = viewModel::toggleHealthData,
                        modifier = Modifier.padding(start = 40.dp)
                    )

                    // Activity Data
                    SettingToggleItem(
                        icon = null,
                        title = "Activity Data",
                        checked = uiState.activityData,
                        onCheckedChange = viewModel::toggleActivityData,
                        modifier = Modifier.padding(start = 40.dp)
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

            // Delete Account Section
            SettingsSection(
                icon = Icons.Default.Warning,
                iconColor = Color(0xFFEF4444),
                title = "Delete Account"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // 警告信息
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF2F2),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFECACA))
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Warning: This action is permanent!",
                                    fontSize = 16.scaledSp(),
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Text(
                                text = "Deleting your account will:",
                                fontSize = 14.scaledSp(),
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF991B1B)
                            )
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            // 列出删除的内容
                            listOf(
                                "Remove all your personal data",
                                "Delete all caregiver connections",
                                "Erase all health records and reports",
                                "Cannot be undone or recovered"
                            ).forEach { item ->
                                Row(
                                    modifier = Modifier.padding(start = 8.dp, top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "•",
                                        fontSize = 14.scaledSp(),
                                        color = Color(0xFF991B1B)
                                    )
                                    Text(
                                        text = item,
                                        fontSize = 13.scaledSp(),
                                        color = Color(0xFF991B1B),
                                        lineHeight = 18.scaledSp()
                                    )
                                }
                            }
                        }
                    }
                    
                    // Delete Button
                    Button(
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444)
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Delete My Account",
                            fontSize = 16.scaledSp(),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    // Delete Account Confirmation Dialog
    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(48.dp)
                )
            },
            title = {
                Text(
                    text = "Delete Account?",
                    fontSize = 20.scaledSp(),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Are you absolutely sure you want to delete your account? This action cannot be undone and all your data will be permanently removed.",
                    fontSize = 14.scaledSp(),
                    lineHeight = 20.scaledSp()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        viewModel.deleteAccount {
                            onAccountDeleted()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626)
                    )
                ) {
                    Text("Yes, Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel", color = Color(0xFF64748B))
                }
            },
            containerColor = Color.White,
            shape = RoundedCornerShape(16.dp)
        )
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
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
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
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = Color(0xFF2C3E50)
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF9C27B0),
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFE0E0E0)
            )
        )
    }
}
