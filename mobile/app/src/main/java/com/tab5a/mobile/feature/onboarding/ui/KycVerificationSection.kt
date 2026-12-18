package com.tab5a.mobile.feature.onboarding.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.feature.onboarding.KycDocumentSlotState
import com.tab5a.mobile.feature.onboarding.PhoneVerificationUiState
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio

private val WhatsAppGreen = Color(0xFF16A34A)
private val WhatsAppGreenDark = Color(0xFF065F46)
private val DevAmberBg = Color(0xFFFEF3C7)
private val DevAmberText = Color(0xFF92400E)

@Composable
internal fun WhatsAppVerificationCard(
    normalizedPhone: String,
    isPhoneFormatValid: Boolean,
    state: PhoneVerificationUiState,
    fieldError: String?,
    onStartVerification: () -> Unit,
    onOpenWhatsApp: (String) -> Unit,
    onCheckStatus: () -> Unit,
    onSimulateVerify: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            state.isVerifiedFor(normalizedPhone) -> {
                Surface(
                    color = PistachioWash,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ToastedPistachio.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = WhatsAppGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Verified via WhatsApp ($normalizedPhone)",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WhatsAppGreenDark
                        )
                    }
                }
            }

            state.isPending -> {
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "WhatsApp Verification",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Surface(color = Color.White, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = state.code.orEmpty(),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PomegranateRuby,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (!state.isSimulated && !state.whatsappUrl.isNullOrBlank()) {
                            Text(
                                text = "Tap below to open WhatsApp and hit Send from ${state.phoneNumber}. We'll automatically confirm once received.",
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = Tab5aTextSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenWhatsApp(state.whatsappUrl) },
                                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open WhatsApp", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = onCheckStatus,
                                    enabled = !state.isChecking,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    if (state.isChecking) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Check status",
                                            tint = Tab5aTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Check", fontSize = 12.5.sp, color = Tab5aTextPrimary)
                                    }
                                }
                            }
                        } else {
                            Surface(
                                color = DevAmberBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Dev Mode: Meta WhatsApp webhook is not configured. Expected message: \"VERIFY ${state.code}\"",
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp,
                                        color = DevAmberText
                                    )
                                    Button(
                                        onClick = onSimulateVerify,
                                        enabled = !state.isChecking,
                                        colors = ButtonDefaults.buttonColors(containerColor = DevAmberText),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (state.isChecking) {
                                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                        } else {
                                            Text("Simulate WhatsApp Verification", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Waiting for confirmation...",
                                fontSize = 11.sp,
                                color = Tab5aTextSecondary
                            )
                            TextButton(
                                onClick = onStartVerification,
                                enabled = !state.isStarting,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("New code", fontSize = 11.5.sp, color = PomegranateRuby, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            else -> {
                OutlinedButton(
                    onClick = onStartVerification,
                    enabled = isPhoneFormatValid && !state.isStarting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isPhoneFormatValid) WhatsAppGreen else Tab5aBorder
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = WhatsAppGreen,
                        disabledContentColor = Tab5aTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.isStarting) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = WhatsAppGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Preparing WhatsApp code...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isExpired) "Code Expired — Verify via WhatsApp" else "Verify via WhatsApp",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        val err = state.errorMessage ?: fieldError
        if (!err.isNullOrBlank()) {
            Text(
                text = err,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Tab5aOnError
            )
        }
    }
}

@Composable
internal fun KycDocumentUploadCard(
    title: String,
    subtitle: String,
    slotState: KycDocumentSlotState?,
    fieldError: String?,
    allowGallery: Boolean,
    enabled: Boolean,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isUploaded = slotState?.isUploaded == true
    val isUploading = slotState?.isUploading == true
    val error = slotState?.errorMessage ?: fieldError

    val borderColor = when {
        error != null -> Tab5aOnError
        isUploaded -> WhatsAppGreen
        else -> Tab5aBorder
    }

    Surface(
        color = Tab5aFieldBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "$title *",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Tab5aTextSecondary
                    )
                }
                if (isUploaded) {
                    Surface(color = PistachioWash, shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Uploaded",
                                tint = WhatsAppGreen,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Uploaded",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WhatsAppGreenDark
                            )
                        }
                    }
                }
            }

            if (!slotState?.localPreviewUri.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = slotState!!.localPreviewUri,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isUploading) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                                Text("Uploading securely...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (allowGallery) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onTakePhotoClick,
                        enabled = enabled && !isUploading,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PomegranateRuby),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PomegranateRuby),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isUploaded) "Retake" else "Camera",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onPickGalleryClick,
                        enabled = enabled && !isUploading,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Tab5aBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tab5aTextPrimary),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isUploaded) "Replace" else "Gallery",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Button(
                    onClick = onTakePhotoClick,
                    enabled = enabled && !isUploading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isUploaded) Color(0xFF1A1614) else PomegranateRuby,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isUploaded) "Retake Selfie (Camera Only)" else "Take Selfie (Camera Only)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Surface(
                    color = Tab5aErrorContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Tab5aOnError,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
