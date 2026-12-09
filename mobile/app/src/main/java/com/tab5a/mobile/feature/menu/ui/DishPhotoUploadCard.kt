package com.tab5a.mobile.feature.menu.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import com.tab5a.mobile.R
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

// Exact Stitch colors
private val StitchDropzoneBg = Color(0xFFF8F5F4)
private val StitchPrimaryContainer = Color(0xFFFF5A00)
private val StitchPrimaryFixed = Color(0xFFFFDBCF)
private val StitchOnSurface = Color(0xFF1B1B1C)
private val StitchOnSurfaceVariant = Color(0xFF5B4137)
private val StitchSecondaryContainer = Color(0xFFFEB700)
private val StitchError = Color(0xFFBA1A1A)
private val StitchErrorContainer = Color(0xFFFFDAD6)
private val StitchOnErrorContainer = Color(0xFF93000A)

@Composable
fun DishPhotoUploadCard(
    selectedImageUri: Uri?,
    existingImageUrl: String? = null,
    imageError: String?,
    enabled: Boolean = true,
    onPickImageClick: () -> Unit
) {
    val context = LocalContext.current
    val previewBitmap = remember(selectedImageUri) {
        selectedImageUri?.let { uri ->
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = StitchDropzoneBg,
            border = if (imageError != null) BorderStroke(1.5.dp, StitchError) else null,
            shadowElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = enabled, onClick = onPickImageClick)
        ) {
            if (previewBitmap != null || !existingImageUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Selected dish photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = existingImageUrl,
                            contentDescription = "Dish photo",
                            contentScale = ContentScale.Crop,
                            onError = { state ->
                                android.util.Log.e("COIL_DEBUG", "URL=$existingImageUrl | ERR=${state.result.throwable}")
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Change Photo",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val stepPx = 12.dp.toPx()
                            val radiusPx = 0.85.dp.toPx()
                            var y = stepPx / 2f
                            while (y < size.height) {
                                var x = stepPx / 2f
                                while (x < size.width) {
                                    drawCircle(
                                        color = StitchPrimaryContainer,
                                        radius = radiusPx,
                                        center = Offset(x, y)
                                    )
                                    x += stepPx
                                }
                                y += stepPx
                            }
                        }
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = StitchPrimaryFixed,
                        shape = CircleShape,
                        shadowElevation = 1.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add_a_photo),
                                contentDescription = "Upload Dish Photo",
                                tint = StitchPrimaryContainer,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Upload Dish Photo",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = StitchOnSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "High-resolution appetizing photo (JPEG, PNG up to 5MB)",
                        fontSize = 12.sp,
                        color = StitchOnSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 240.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(50),
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_lightbulb),
                                contentDescription = null,
                                tint = StitchSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Natural lighting, steam & fresh herbs pop best!",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = StitchOnSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (imageError != null) {
            Surface(
                color = StitchErrorContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_error_outline),
                        contentDescription = null,
                        tint = StitchOnErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = imageError,
                        color = StitchOnErrorContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}