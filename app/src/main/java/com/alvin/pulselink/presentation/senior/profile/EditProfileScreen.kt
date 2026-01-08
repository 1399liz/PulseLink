package com.alvin.pulselink.presentation.senior.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.alvin.pulselink.presentation.common.components.LoadingScreen
import com.alvin.pulselink.presentation.common.theme.scaledSp
import com.alvin.pulselink.util.AvatarHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    viewModel: EditProfileViewModel = hiltViewModel(),
    onNavigateBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    
    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.selectCustomAvatar(it)
            viewModel.uploadCustomAvatar(it)
        }
    }
    
    // Show error snackbar
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = error,
                    duration = SnackbarDuration.Short
                )
            }
            viewModel.clearError()
        }
    }
    
    Scaffold(
        containerColor = Color(0xFFF5F7FA),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Edit Profile",
                        fontSize = 20.scaledSp(),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // Save button
                    TextButton(
                        onClick = {
                            viewModel.saveProfile {
                                onNavigateBack()
                            }
                        },
                        enabled = !uiState.isSaving && !uiState.isUploadingAvatar
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Save",
                                fontSize = 16.scaledSp(),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.White
                )
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { paddingValues ->
        if (uiState.isLoading) {
            LoadingScreen()
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))
                
                // Avatar Section
                AvatarSection(
                    uiState = uiState,
                    onAvatarClick = { viewModel.toggleAvatarPicker() },
                    onSelectCustomAvatar = { imagePickerLauncher.launch("image/*") }
                )
                
                Spacer(modifier = Modifier.height(32.dp))
                
                // Avatar Picker Dialog
                if (uiState.showAvatarPicker) {
                    AvatarPickerSection(
                        currentAvatarType = uiState.avatarType,
                        onSelectAvatar = { viewModel.selectAvatarType(it) },
                        onSelectCustom = { imagePickerLauncher.launch("image/*") },
                        onDismiss = { viewModel.toggleAvatarPicker() }
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }
                
                // Name Field
                OutlinedTextField(
                    value = uiState.userName,
                    onValueChange = { viewModel.updateName(it) },
                    label = { Text("Name", fontSize = 14.scaledSp()) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.scaledSp())
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Age Field
                OutlinedTextField(
                    value = if (uiState.age > 0) uiState.age.toString() else "",
                    onValueChange = { 
                        val age = it.toIntOrNull() ?: 0
                        if (age in 0..120) {
                            viewModel.updateAge(age)
                        }
                    },
                    label = { Text("Age", fontSize = 14.scaledSp()) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.scaledSp())
                )
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // Gender Selection
                GenderSelectionCard(
                    selectedGender = uiState.gender,
                    onSelectGender = { viewModel.updateGender(it) }
                )
                
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun AvatarSection(
    uiState: EditProfileUiState,
    onAvatarClick: () -> Unit,
    onSelectCustomAvatar: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(Color(0xFFE3F2FD))
                .border(3.dp, Color(0xFF2196F3), CircleShape)
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center
        ) {
            when {
                uiState.isUploadingAvatar -> {
                    CircularProgressIndicator(
                        progress = uiState.uploadProgress,
                        modifier = Modifier.size(80.dp),
                        strokeWidth = 6.dp,
                        color = Color(0xFF2196F3)
                    )
                }
                uiState.customAvatarUri != null -> {
                    AsyncImage(
                        model = uiState.customAvatarUri,
                        contentDescription = "Custom Avatar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                uiState.customAvatarUrl.isNotEmpty() -> {
                    AsyncImage(
                        model = uiState.customAvatarUrl,
                        contentDescription = "Custom Avatar",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                else -> {
                    Text(
                        text = uiState.avatarEmoji,
                        fontSize = 64.scaledSp()
                    )
                }
            }
            
            // Edit icon overlay
            if (!uiState.isUploadingAvatar) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 10.dp, y = 10.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF2196F3)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Change Avatar",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))
        
        Text(
            text = "Tap to change avatar",
            fontSize = 14.scaledSp(),
            color = Color(0xFF64748B)
        )
        
        if (uiState.isUploadingAvatar) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Uploading... ${(uiState.uploadProgress * 100).toInt()}%",
                fontSize = 12.scaledSp(),
                color = Color(0xFF2196F3)
            )
        }
    }
}

@Composable
private fun AvatarPickerSection(
    currentAvatarType: String,
    onSelectAvatar: (String) -> Unit,
    onSelectCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Choose Avatar",
                    fontSize = 18.scaledSp(),
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close"
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Emoji avatars grid
            val avatarTypes = listOf(
                "elderly_male", "elderly_female",
                "middle_aged_male", "middle_aged_female",
                "young_male", "young_female"
            )
            
            avatarTypes.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { type ->
                        val emoji = AvatarHelper.getAvatarEmoji(type)
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .clip(CircleShape)
                                .background(
                                    if (currentAvatarType == type)
                                        Color(0xFF2196F3).copy(alpha = 0.2f)
                                    else
                                        Color(0xFFF5F5F5)
                                )
                                .border(
                                    width = if (currentAvatarType == type) 3.dp else 0.dp,
                                    color = Color(0xFF2196F3),
                                    shape = CircleShape
                                )
                                .clickable { onSelectAvatar(type) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 40.scaledSp()
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            // Custom avatar button
            Button(
                onClick = onSelectCustom,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2196F3)
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Upload Custom Photo",
                    fontSize = 16.scaledSp()
                )
            }
        }
    }
}

@Composable
private fun GenderSelectionCard(
    selectedGender: String,
    onSelectGender: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = "Gender",
                fontSize = 16.scaledSp(),
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2C3E50)
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Male option
                GenderOption(
                    label = "Male",
                    icon = "👨",
                    isSelected = selectedGender == "Male",
                    onClick = { onSelectGender("Male") },
                    modifier = Modifier.weight(1f)
                )
                
                // Female option
                GenderOption(
                    label = "Female",
                    icon = "👩",
                    isSelected = selectedGender == "Female",
                    onClick = { onSelectGender("Female") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun GenderOption(
    label: String,
    icon: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(100.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) Color(0xFF2196F3).copy(alpha = 0.1f) else Color(0xFFF5F7FA)
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.dp, Color(0xFF2196F3))
        } else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = icon,
                fontSize = 32.scaledSp()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                fontSize = 14.scaledSp(),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) Color(0xFF2196F3) else Color(0xFF64748B)
            )
        }
    }
}
