package com.tab5a.mobile.feature.admin.applications.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.AdminVendorApplicationDetailDto
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.feature.onboarding.ui.formatApplicationDate
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

private val DetailEmerald = Color(0xFF047857)
private val DetailWarmBg = Color(0xFFF7F5F2)
private val DetailWarmBorder = Color(0xFFECE6DF)
private val DetailPrivateBg = Color(0xFFFEF3D8)
private val DetailPrivateAccent = Color(0xFF92600A)
private val DetailDeclineBg = Color(0xFFFEE2E2)

// vend-04 (TAB-56 / TAB-166): modal bottom sheet showing full admin-only application details including exactAddress
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorApplicationDetailSheet(
    detail: AdminVendorApplicationDetailDto?,
    isLoading: Boolean,
    errorMessage: String?,
    isDeciding: Boolean,
    decisionErrorMessage: String?,
    onDismiss: () -> Unit,
    onApproveClick: (Long) -> Unit,
    onDeclineClick: (AdminVendorApplicationDetailDto) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = { if (!isDeciding) onDismiss() },
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (isLoading && detail == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PomegranateRuby)
                }
            } else if (errorMessage != null && detail == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage,
                        color = Tab5aOnError,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else if (detail != null) {
                val category = CulinaryCategoryOption.fromApiValue(detail.primaryCategory)
                val isPending = detail.status.equals(VendorApplicationStatuses.PENDING, ignoreCase = true)

                // Top title + close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "#APP-${detail.applicationId}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextSecondary
                            )
                            AdminStatusBadge(status = detail.status)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.kitchenName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )
                    }
                    IconButton(onClick = onDismiss, enabled = !isDeciding) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close details",
                            tint = Tab5aTextSecondary
                        )
                    }
                }

                if (decisionErrorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = decisionErrorMessage,
                            color = Tab5aOnError,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Category chip row
                Surface(
                    color = RosewaterWash,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = category.emoji, fontSize = 20.sp)
                        Column {
                            Text(
                                text = category.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Text(
                                text = category.subtitle,
                                fontSize = 12.sp,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                }

                // Applicant details card
                Surface(
                    color = DetailWarmBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, DetailWarmBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "APPLICANT INFORMATION",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Tab5aTextSecondary
                        )
                        DetailInfoRow(
                            icon = Icons.Default.Person,
                            label = "Applicant",
                            value = buildString {
                                append(detail.applicantName)
                                if (!detail.applicantRole.isNullOrBlank()) {
                                    append(" (${detail.applicantRole})")
                                }
                            }
                        )
                        DetailInfoRow(
                            icon = Icons.Default.Email,
                            label = "Email",
                            value = detail.applicantEmail.ifBlank { "Not provided" }
                        )
                        DetailInfoRow(
                            icon = Icons.Default.Phone,
                            label = "WhatsApp / Phone",
                            value = detail.phoneNumber
                        )
                    }
                }

                // Private Home Kitchen Address card (Admin-Only per TAB-56 / TAB-165)
                Surface(
                    color = DetailPrivateBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = DetailPrivateAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "PRIVATE HOME ADDRESS (ADMIN ONLY)",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = DetailPrivateAccent
                            )
                        }
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = PomegranateRuby,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(top = 1.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = detail.neighborhoodArea,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Text(
                                    text = detail.exactAddress,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = Tab5aTextPrimary
                                )
                            }
                        }
                    }
                }

                // Kitchen bio
                if (!detail.kitchenBio.isNullOrBlank()) {
                    Surface(
                        color = DetailWarmBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "KITCHEN BIO",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = Tab5aTextSecondary
                            )
                            Text(
                                text = detail.kitchenBio,
                                fontSize = 13.5.sp,
                                lineHeight = 19.sp,
                                color = Tab5aTextPrimary
                            )
                        }
                    }
                }

                // Audit metadata & rejection reason
                Surface(
                    color = DetailWarmBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SUBMISSION & ONBOARDING AUDIT LOG",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Tab5aTextSecondary
                        )
                        Text(
                            text = "Submitted: ${formatApplicationDate(detail.submittedAt)}",
                            fontSize = 12.5.sp,
                            color = Tab5aTextPrimary
                        )
                        Text(
                            text = "Partner Terms Accepted: ${if (detail.acceptedTerms) "Yes" else "No"}",
                            fontSize = 12.5.sp,
                            color = Tab5aTextPrimary
                        )
                        val reviewerLabel = formatReviewerLabel(
                            detail.reviewedByAdminName,
                            detail.reviewedByAdminId
                        )
                        val reviewTimestamp = detail.reviewedAt?.takeIf { it.isNotBlank() }
                        if (!detail.status.equals(VendorApplicationStatuses.PENDING, ignoreCase = true) &&
                            (reviewerLabel != null || reviewTimestamp != null)
                        ) {
                            HorizontalDivider(color = DetailWarmBorder)
                            val auditDetails = listOfNotNull(
                                reviewerLabel?.let { "Reviewed by $it" },
                                reviewTimestamp?.let(::formatApplicationDate)
                            ).joinToString(" • ")
                            Text(
                                text = auditDetails,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextPrimary
                            )
                        }
                        if (!detail.rejectionReason.isNullOrBlank()) {
                            HorizontalDivider(color = DetailWarmBorder)
                            Text(
                                text = "Decline Note: ${detail.rejectionReason}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Tab5aOnError
                            )
                        }
                    }
                }

                // Decision action buttons for PENDING applications
                if (isPending) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { onApproveClick(detail.applicationId) },
                        enabled = !isDeciding,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DetailEmerald,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        if (isDeciding) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Approve & Activate",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Button(
                        onClick = { onDeclineClick(detail) },
                        enabled = !isDeciding,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DetailDeclineBg,
                            contentColor = Tab5aOnError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Text(
                            text = "Decline Note",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Tab5aTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
        Column {
            Text(
                text = label,
                fontSize = 11.sp,
                color = Tab5aTextSecondary
            )
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Tab5aTextPrimary
            )
        }
    }
}
