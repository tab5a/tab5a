package com.tab5a.mobile.feature.onboarding.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

private val ApprovedBg = Color(0xFFECFDF5)
private val ApprovedBorder = Color(0xFFA7F3D0)
private val ApprovedAccent = Color(0xFF047857)
private val RejectedBg = Color(0xFFFEF2F2)
private val RejectedBorder = Color(0xFFFECACA)

// vend-06 (TAB-58 / TAB-168): in-app decision notification banner for APPROVED / REJECTED applications
@Composable
fun VendorDecisionBanner(
    application: VendorApplicationResponseDto,
    onEnterVendorMode: () -> Unit = {},
    onReapplyClick: () -> Unit = {},
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when (application.status.uppercase()) {
        VendorApplicationStatuses.APPROVED -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = ApprovedBg),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, ApprovedBorder),
                modifier = modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ApprovedAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Approved",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kitchen Approved!",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = ApprovedAccent
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "\"${application.kitchenName}\" passed review. Welcome to the Tab5a Alexandria partner family!",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Tab5aTextPrimary
                            )
                        }
                        if (onDismiss != null) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onEnterVendorMode,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApprovedAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Enter Vendor Mode (My Kitchen)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        VendorApplicationStatuses.REJECTED -> {
            Card(
                colors = CardDefaults.cardColors(containerColor = RejectedBg),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, RejectedBorder),
                modifier = modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Tab5aOnError),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Not Approved",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Application Not Approved",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aOnError
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Your application for \"${application.kitchenName}\" needs updates before activation.",
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                color = Tab5aTextPrimary
                            )
                        }
                        if (onDismiss != null) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss notification",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val reason = application.rejectionReason?.trim()
                    if (!reason.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, RejectedBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "ADMIN FEEDBACK",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aOnError,
                                    letterSpacing = 0.6.sp
                                )
                                Text(
                                    text = reason,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = Tab5aTextPrimary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onReapplyClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarissaRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Update Details & Re-apply",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}