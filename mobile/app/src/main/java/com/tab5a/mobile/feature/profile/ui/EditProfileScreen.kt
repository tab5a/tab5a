package com.tab5a.mobile.feature.profile.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.location.EgyptLocations
import com.tab5a.mobile.core.network.UserProfileDto
import com.tab5a.mobile.feature.profile.EditProfileViewModel
import com.tab5a.mobile.feature.profile.HandleCheckStatus
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    profile: UserProfileDto,
    viewModel: EditProfileViewModel,
    isUploadingAvatar: Boolean,
    onUploadAvatar: (PickedAvatarData, onDone: () -> Unit) -> Unit,
    onRemoveAvatar: (onDone: () -> Unit) -> Unit,
    onSaved: (UserProfileDto) -> Unit,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showDiscardDialog by remember { mutableStateOf(false) }
    var govDropdownExpanded by remember { mutableStateOf(false) }
    var showAvatarDialog by remember { mutableStateOf(false) }
    var pendingAvatar by remember { mutableStateOf<PickedAvatarData?>(null) }

    LaunchedEffect(profile) {
        viewModel.initialize(profile)
    }

    val launchPicker = rememberGalleryAvatarPicker(
        onPicked = { picked ->
            pendingAvatar = picked
            showAvatarDialog = true
        },
        onError = { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    )

    val attemptBack: () -> Unit = {
        if (uiState.isDirty && !uiState.isSaving) {
            showDiscardDialog = true
        } else if (!uiState.isSaving) {
            viewModel.clearDraft()
            onNavigateBack()
        }
    }

    BackHandler(onBack = attemptBack)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Tab5aSurface,
        unfocusedContainerColor = Tab5aSurface,
        disabledContainerColor = Tab5aFieldBackground,
        focusedBorderColor = PomegranateRuby,
        unfocusedBorderColor = Tab5aBorder,
        disabledBorderColor = Tab5aBorder.copy(alpha = 0.6f),
        cursorColor = PomegranateRuby,
        focusedLabelColor = PomegranateRuby
    )

    Scaffold(
        containerColor = Tab5aBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Tab5aSurface),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(onClick = attemptBack, enabled = !uiState.isSaving) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "Edit profile",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )
                    },
                    actions = {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                color = PomegranateRuby,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier
                                    .padding(end = 16.dp)
                                    .size(20.dp)
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    viewModel.save { updated ->
                                        Toast.makeText(context, "Profile updated.", Toast.LENGTH_SHORT).show()
                                        onSaved(updated)
                                    }
                                },
                                enabled = uiState.canSave
                            ) {
                                Text(
                                    text = "Save",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (uiState.canSave) PomegranateRuby else Tab5aTextSecondary.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                )
                HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Avatar header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            if (profile.profileImageUrl.isNullOrBlank()) {
                                launchPicker()
                            } else {
                                showAvatarDialog = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(
                        name = uiState.name.ifBlank { profile.name },
                        imageUrl = profile.profileImageUrl,
                        size = 92.dp,
                        ringPadding = 3.dp
                    )
                    if (isUploadingAvatar) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .background(Tab5aTextPrimary.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Tab5aSurface,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = launchPicker, enabled = !isUploadingAvatar) {
                        Text(
                            text = if (profile.profileImageUrl.isNullOrBlank()) "Add photo" else "Change photo",
                            color = PomegranateRuby,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (uiState.submitError != null) {
                Surface(
                    color = Tab5aErrorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.submitError ?: "",
                        color = Tab5aOnError,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Display name
            OutlinedTextField(
                value = uiState.name,
                onValueChange = viewModel::onNameChange,
                label = { Text("Display name") },
                singleLine = true,
                isError = uiState.nameError != null,
                supportingText = {
                    if (uiState.nameError != null) {
                        Text(uiState.nameError ?: "", color = Tab5aOnError)
                    } else {
                        Text("${uiState.name.trim().length}/${EditProfileViewModel.MAX_NAME_LENGTH}", color = Tab5aTextSecondary)
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Username (@handle)
            OutlinedTextField(
                value = uiState.handle,
                onValueChange = viewModel::onHandleChange,
                label = { Text("Username") },
                prefix = { Text("@", color = Tab5aTextSecondary, fontWeight = FontWeight.SemiBold) },
                singleLine = true,
                isError = uiState.handleError != null,
                trailingIcon = {
                    when (uiState.handleCheckStatus) {
                        HandleCheckStatus.CHECKING -> CircularProgressIndicator(
                            color = PomegranateRuby,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        HandleCheckStatus.AVAILABLE -> Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Available",
                            tint = ToastedPistachio
                        )
                        HandleCheckStatus.UNAVAILABLE -> Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Unavailable",
                            tint = Tab5aOnError
                        )
                        HandleCheckStatus.IDLE -> Unit
                    }
                },
                supportingText = {
                    when {
                        uiState.handleError != null -> Text(uiState.handleError ?: "", color = Tab5aOnError)
                        uiState.handleCheckStatus == HandleCheckStatus.CHECKING -> Text("Checking availability…", color = Tab5aTextSecondary)
                        uiState.handleCheckStatus == HandleCheckStatus.AVAILABLE -> Text("Username is available", color = ToastedPistachio)
                        else -> Text("Optional. Letters, numbers, dots, and underscores.", color = Tab5aTextSecondary)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Bio
            OutlinedTextField(
                value = uiState.bio,
                onValueChange = viewModel::onBioChange,
                label = { Text("Bio") },
                placeholder = { Text("Share what you love cooking or eating…") },
                minLines = 3,
                maxLines = 5,
                isError = uiState.bioError != null,
                supportingText = {
                    if (uiState.bioError != null) {
                        Text(uiState.bioError ?: "", color = Tab5aOnError)
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text("${uiState.bio.length}/${EditProfileViewModel.MAX_BIO_LENGTH}", color = Tab5aTextSecondary)
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Location: Governorate + Area
            Text(
                text = "Location",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Tab5aTextPrimary
            )

            ExposedDropdownMenuBox(
                expanded = govDropdownExpanded,
                onExpandedChange = { govDropdownExpanded = !govDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = uiState.governorate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Governorate") },
                    placeholder = { Text("Select a governorate") },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.governorate.isNotEmpty()) {
                                IconButton(
                                    onClick = { viewModel.onGovernorateChange("") },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear governorate",
                                        tint = Tab5aTextSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = govDropdownExpanded)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = govDropdownExpanded,
                    onDismissRequest = { govDropdownExpanded = false }
                ) {
                    EgyptLocations.GOVERNORATES.forEach { gov ->
                        DropdownMenuItem(
                            text = { Text(gov) },
                            onClick = {
                                viewModel.onGovernorateChange(gov)
                                govDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.area,
                onValueChange = viewModel::onAreaChange,
                label = { Text("Area / Neighborhood (optional)") },
                placeholder = { Text("e.g. Maadi, Dokki, Mansoura") },
                singleLine = true,
                isError = uiState.locationError != null,
                supportingText = {
                    if (uiState.locationError != null) {
                        Text(uiState.locationError ?: "", color = Tab5aOnError)
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                ),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            // Read-only email
            OutlinedTextField(
                value = uiState.email.ifBlank { profile.email },
                onValueChange = {},
                enabled = false,
                readOnly = true,
                label = { Text("Email") },
                supportingText = { Text("Managed by your sign-in account", color = Tab5aTextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("You have unsaved edits to your profile.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        viewModel.clearDraft()
                        onNavigateBack()
                    }
                ) {
                    Text("Discard", color = Tab5aOnError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Keep editing")
                }
            }
        )
    }

    if (showAvatarDialog) {
        AvatarViewerDialog(
            displayName = uiState.name.ifBlank { profile.name },
            imageUrl = profile.profileImageUrl,
            pendingAvatar = pendingAvatar,
            isOwnProfile = true,
            isUploading = isUploadingAvatar,
            onDismiss = {
                pendingAvatar = null
                showAvatarDialog = false
            },
            onChangePhotoClick = launchPicker,
            onConfirmPending = { picked ->
                onUploadAvatar(picked) {
                    pendingAvatar = null
                    showAvatarDialog = false
                }
            },
            onCancelPending = {
                pendingAvatar = null
                if (profile.profileImageUrl.isNullOrBlank()) {
                    showAvatarDialog = false
                }
            },
            onRemovePhotoClick = {
                onRemoveAvatar {
                    pendingAvatar = null
                    showAvatarDialog = false
                }
            }
        )
    }
}
