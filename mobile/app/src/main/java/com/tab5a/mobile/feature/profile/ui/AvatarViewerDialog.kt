package com.tab5a.mobile.feature.profile.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.feature.profile.AvatarImagePreparer
import com.tab5a.mobile.feature.profile.AvatarPrepareResult
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PickedAvatarData(
    val uri: Uri,
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PickedAvatarData) return false
        return uri == other.uri &&
            bytes.contentEquals(other.bytes) &&
            fileName == other.fileName &&
            mimeType == other.mimeType
    }

    override fun hashCode(): Int {
        var result = uri.hashCode()
        result = 31 * result + bytes.contentHashCode()
        result = 31 * result + fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        return result
    }
}

enum class AvatarPreviewShape {
    CIRCLE,
    BANNER
}

@Composable
fun rememberGalleryAvatarPicker(
    onPicked: (PickedAvatarData) -> Unit,
    onError: (String) -> Unit,
    cropSquare: Boolean = true
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)
    val currentOnError by rememberUpdatedState(onError)
    var isPreparing by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null || isPreparing) return@rememberLauncherForActivityResult
        isPreparing = true
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { AvatarImagePreparer.prepare(context, uri, cropSquare = cropSquare) }) {
                    is AvatarPrepareResult.Success -> currentOnPicked(result.data)
                    is AvatarPrepareResult.Failure -> currentOnError(result.message)
                }
            } finally {
                isPreparing = false
            }
        }
    }
    return remember(launcher) {
        {
            if (!isPreparing) {
                try {
                    launcher.launch("image/*")
                } catch (_: ActivityNotFoundException) {
                    currentOnError("No image picker is available on this device.")
                }
            }
        }
    }
}

@Composable
fun AvatarViewerDialog(
    displayName: String,
    imageUrl: String?,
    pendingAvatar: PickedAvatarData?,
    isOwnProfile: Boolean,
    isUploading: Boolean,
    onDismiss: () -> Unit,
    onChangePhotoClick: () -> Unit = {},
    onConfirmPending: (PickedAvatarData) -> Unit = {},
    onCancelPending: () -> Unit = {},
    onRemovePhotoClick: () -> Unit = {},
    photoLabel: String = "profile photo",
    cropShape: AvatarPreviewShape = AvatarPreviewShape.CIRCLE,
    pendingHint: String = "Your photo will be center-cropped into a square.",
    removeConfirmMessage: String = "Your profile will show your initial until you upload a new photo.",
    onViewProfile: (() -> Unit)? = null
) {
    var showRemoveConfirm by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onPreviewKeyEvent { event ->
                    if (!isUploading && event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                        onDismiss()
                        true
                    } else {
                        false
                    }
                }
        ) {
            if (pendingAvatar != null) {
                AvatarCropPreview(
                    bytes = pendingAvatar.bytes,
                    cropShape = cropShape,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!imageUrl.isNullOrBlank()) {
                ZoomableAvatarImage(
                    displayName = displayName,
                    imageUrl = imageUrl,
                    contentDescription = "$displayName $photoLabel",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    UserAvatar(
                        name = displayName,
                        imageUrl = null,
                        size = 180.dp,
                        ringPadding = 4.dp
                    )
                }
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (pendingAvatar != null) "Preview photo" else displayName,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
                IconButton(
                    onClick = { if (!isUploading) onDismiss() },
                    enabled = !isUploading
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = CircleShape,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }

            // Bottom action bar
            if (isOwnProfile) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (pendingAvatar != null) {
                        Text(
                            text = pendingHint,
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onCancelPending,
                                enabled = !isUploading,
                                shape = CircleShape,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel", fontWeight = FontWeight.SemiBold)
                            }
                            Button(
                                onClick = { onConfirmPending(pendingAvatar) },
                                enabled = !isUploading,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PomegranateRuby,
                                    contentColor = Tab5aSurface
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Use photo", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            Button(
                                onClick = onChangePhotoClick,
                                enabled = !isUploading,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PomegranateRuby,
                                    contentColor = Tab5aSurface
                                ),
                                modifier = Modifier.height(46.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_camera_alt),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (imageUrl.isNullOrBlank()) "Add photo" else "Change photo",
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (!imageUrl.isNullOrBlank()) {
                                OutlinedButton(
                                    onClick = { showRemoveConfirm = true },
                                    enabled = !isUploading,
                                    shape = CircleShape,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFB4AB)),
                                    modifier = Modifier.height(46.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Remove", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else if (onViewProfile != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 28.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onViewProfile()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("View Profile", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (isUploading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Tab5aSurface)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Updating photo…",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove $photoLabel?") },
            text = { Text(removeConfirmMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirm = false
                        onRemovePhotoClick()
                    }
                ) {
                    Text("Remove", color = Tab5aOnError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ZoomableAvatarImage(
    displayName: String,
    imageUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedUrl = remember(imageUrl) { MediaUrlResolver.resolve(imageUrl) ?: imageUrl }
    var retryKey by remember(resolvedUrl) { mutableIntStateOf(0) }
    var scale by remember(resolvedUrl) { mutableFloatStateOf(1f) }
    var offset by remember(resolvedUrl) { mutableStateOf(Offset.Zero) }

    val request = remember(resolvedUrl, retryKey) {
        ImageRequest.Builder(context)
            .data(resolvedUrl)
            .setParameter("retry", retryKey)
            .listener(
                onError = { _, result ->
                    Log.w("ZoomableAvatarImage", "Failed to load profile photo: $resolvedUrl", result.throwable)
                }
            )
            .build()
    }

    Box(
        modifier = modifier
            .pointerInput(resolvedUrl) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.4f
                        }
                    }
                )
            }
            .pointerInput(resolvedUrl) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = nextScale
                    offset = if (nextScale <= 1f) {
                        Offset.Zero
                    } else {
                        val maxX = (size.width * (nextScale - 1f)) / 2f
                        val maxY = (size.height * (nextScale - 1f)) / 2f
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            loading = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            },
            error = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        UserAvatar(
                            name = displayName,
                            imageUrl = null,
                            size = 140.dp,
                            ringPadding = 4.dp
                        )
                        Text(
                            text = "Couldn't load profile photo",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        OutlinedButton(
                            onClick = { retryKey++ },
                            shape = CircleShape,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun AvatarCropPreview(
    bytes: ByteArray,
    cropShape: AvatarPreviewShape = AvatarPreviewShape.CIRCLE,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(bytes) {
        ImageRequest.Builder(context)
            .data(bytes)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .diskCachePolicy(CachePolicy.DISABLED)
            .listener(
                onError = { _, result ->
                    Log.w("AvatarCropPreview", "Failed to render pending avatar preview", result.throwable)
                }
            )
            .build()
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val previewModifier = when (cropShape) {
            AvatarPreviewShape.CIRCLE -> {
                val diameter = minOf(300.dp, minOf(maxWidth, maxHeight) * 0.88f)
                Modifier
                    .size(diameter)
                    .clip(CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            }
            AvatarPreviewShape.BANNER -> {
                val bannerShape = RoundedCornerShape(16.dp)
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(16f / 7f)
                    .clip(bannerShape)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), bannerShape)
            }
        }
        SubcomposeAsyncImage(
            model = request,
            contentDescription = "Selected photo preview",
            contentScale = ContentScale.Crop,
            loading = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            },
            error = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Couldn't preview photo",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            modifier = previewModifier
        )
    }
}
