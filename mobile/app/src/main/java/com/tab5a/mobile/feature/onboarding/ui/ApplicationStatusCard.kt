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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CardWarmBorder = Color(0xFFECE6DF)
private val CardSoftSurface = Color(0xFFF7F4F0)
private val PendingPillBg = Color(0xFFFEF3C7)
private val PendingPillText = Color(0xFFB45309)
private val ApprovedPillBg = Color(0xFFD1FAE5)
private val ApprovedPillText = Color(0xFF047857)
private val RejectedPillBg = Color(0xFFFEE2E2)
private val WithdrawnPillBg = Color(0xFFE5E7EB)
private val WithdrawnPillText = Color(0xFF4B5563)

internal fun formatApplicationDate(isoTimestamp: String?): String {
    if (isoTimestamp.isNullOrBlank()) return ""
    return try {
        val instant = Instant.parse(isoTimestamp)
        val formatter = DateTimeFormatter.ofPattern("MMM dd, yyyy • hh:mm a", Locale.US)
            .withZone(ZoneId.systemDefault())
        formatter.format(instant)
    } catch (_: Exception) {
        isoTimestamp.take(10)
    }
}

// vend-03 (TAB-55 / TAB-164): status tracker card for PENDING / APPROVED / REJECTED / WITHDRAWN
@Composable
fun ApplicationStatusCard(
    application: VendorApplicationResponseDto,
    isWithdrawing: Boolean = false,
    onRefreshClick: () -> Unit = {},
    onWithdrawClick: () -> Unit = {},
    onReapplyClick: () -> Unit = {},
    onEnterVendorMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val status = application.status.uppercase()
    val category = CulinaryCategoryOption.fromApiValue(application.primaryCategory)

    val (badgeLabel, badgeBg, badgeText) = when (status) {
        VendorApplicationStatuses.PENDING -> Triple("Pending Review", PendingPillBg, PendingPillText)
        VendorApplicationStatuses.APPROVED -> Triple("Approved", ApprovedPillBg, ApprovedPillText)
        VendorApplicationStatuses.REJECTED -> Triple("Not Approved", RejectedPillBg, Tab5aOnError)
        VendorApplicationStatuses.WITHDRAWN -> Triple("Withdrawn", WithdrawnPillBg, WithdrawnPillText)
        else -> Triple(status, WithdrawnPillBg, WithdrawnPillText)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, CardWarmBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badgeLabel,
                            color = badgeText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "#APP-${application.applicationId}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextSecondary
                    )
                }
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh status",
                        tint = Tab5aTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RosewaterWash),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = category.emoji, fontSize = 22.sp)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = application.kitchenName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = category.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = HarissaRed
                    )
                }
            }

            Surface(
                color = CardSoftSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = HarissaRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = application.neighborhoodArea,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Tab5aTextPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = application.phoneNumber,
                            fontSize = 13.sp,
                            color = Tab5aTextPrimary
                        )
                        if (!application.phoneVerifiedAt.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(color = ApprovedPillBg, shape = CircleShape) {
                                Text(
                                    text = "WhatsApp Verified",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ApprovedPillText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (application.hasNationalIdFront && application.hasNationalIdBack && application.hasSelfie) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = ApprovedPillText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "National ID & selfie submitted for review",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApprovedPillText
                            )
                        }
                    }
                    if (!application.kitchenBio.isNullOrBlank()) {
                        HorizontalDivider(color = CardWarmBorder)
                        Text(
                            text = application.kitchenBio,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                    HorizontalDivider(color = CardWarmBorder)
                    Text(
                        text = "Submitted: ${formatApplicationDate(application.submittedAt)}",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary
                    )
                    if (!application.reviewedAt.isNullOrBlank()) {
                        Text(
                            text = "Reviewed: ${formatApplicationDate(application.reviewedAt)}",
                            fontSize = 11.5.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                }
            }

            if (status == VendorApplicationStatuses.PENDING) {
                PendingReviewTimeline()
            }

            when (status) {
                VendorApplicationStatuses.PENDING -> {
                    OutlinedButton(
                        onClick = onWithdrawClick,
                        enabled = !isWithdrawing,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = Tab5aOnError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (isWithdrawing) "Withdrawing..." else "Withdraw Application",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }

                VendorApplicationStatuses.APPROVED -> {
                    Button(
                        onClick = onEnterVendorMode,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ApprovedPillText,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = "Open My Kitchen",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                VendorApplicationStatuses.REJECTED, VendorApplicationStatuses.WITHDRAWN -> {
                    Button(
                        onClick = onReapplyClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarissaRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(
                            text = if (status == VendorApplicationStatuses.REJECTED) {
                                "Re-apply With Updated Details"
                            } else {
                                "Start New Application"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PendingReviewTimeline() {
    Surface(
        color = Color(0xFFD1FAE5).copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "What happens next?",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = ApprovedPillText
            )
            TimelineStepRow(
                completed = true,
                active = false,
                label = "Application received by Tab5a Alexandria"
            )
            TimelineStepRow(
                completed = false,
                active = true,
                label = "10-minute WhatsApp hygiene check & admin review"
            )
            TimelineStepRow(
                completed = false,
                active = false,
                label = "Kitchen goes live & Vendor Mode unlocks"
            )
        }
    }
}

@Composable
private fun TimelineStepRow(
    completed: Boolean,
    active: Boolean,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(
                    when {
                        completed -> ApprovedPillText
                        active -> HarissaRed
                        else -> Color(0xFFD1D5DB)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            } else if (active) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (active || completed) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active || completed) Tab5aTextPrimary else Tab5aTextSecondary
        )
    }
}