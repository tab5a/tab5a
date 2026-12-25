package com.tab5a.mobile.feature.profile.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.VendorApplicationResponseDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.ui.theme.ToastedPistachio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    isPrivate: Boolean,
    isUpdatingPrivacy: Boolean,
    privacyAvailable: Boolean,
    isVendor: Boolean,
    latestApplication: VendorApplicationResponseDto?,
    onTogglePrivacy: () -> Unit,
    onBecomeVendorClick: () -> Unit,
    onOpenKitchenSettings: () -> Unit,
    onOpenPersonalOrders: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Tab5aSurface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Settings",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Tab5aTextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Private Account",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = "Require approval before others follow you",
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary
                    )
                }
                Switch(
                    checked = isPrivate,
                    onCheckedChange = { onTogglePrivacy() },
                    enabled = privacyAvailable && !isUpdatingPrivacy,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Tab5aSurface,
                        checkedTrackColor = PomegranateRuby,
                        uncheckedThumbColor = Tab5aSurface,
                        uncheckedTrackColor = Tab5aBorder
                    )
                )
            }

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            if (isVendor) {
                SettingsActionRow(
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_storefront),
                            contentDescription = null,
                            tint = ToastedPistachio,
                            modifier = Modifier.padding(10.dp)
                        )
                    },
                    iconBg = PistachioWash,
                    title = "My Kitchen Settings",
                    subtitle = "Manage hours, delivery area, and kitchen info",
                    onClick = {
                        onDismiss()
                        onOpenKitchenSettings()
                    }
                )
                SettingsActionRow(
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_receipt_long),
                            contentDescription = null,
                            tint = PomegranateRuby,
                            modifier = Modifier.padding(10.dp)
                        )
                    },
                    iconBg = RosewaterWash,
                    title = "My Personal Orders",
                    subtitle = "Track orders you placed at other kitchens",
                    onClick = {
                        onDismiss()
                        onOpenPersonalOrders()
                    }
                )
            } else {
                val (badgeText, badgeBg, badgeFg) = when (latestApplication?.status?.uppercase()) {
                    VendorApplicationStatuses.PENDING -> Triple("Pending", TahiniIvory, PotBrown)
                    VendorApplicationStatuses.APPROVED -> Triple("Approved", PistachioWash, ToastedPistachio)
                    VendorApplicationStatuses.REJECTED -> Triple("Needs Updates", Tab5aErrorContainer, Tab5aOnError)
                    VendorApplicationStatuses.WITHDRAWN -> Triple("Withdrawn", Tab5aFieldBackground, Tab5aTextSecondary)
                    else -> Triple(null, Color.Transparent, Color.Transparent)
                }
                SettingsActionRow(
                    icon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_storefront),
                            contentDescription = null,
                            tint = PomegranateRuby,
                            modifier = Modifier.padding(10.dp)
                        )
                    },
                    iconBg = RosewaterWash,
                    title = if (latestApplication == null) "Become a Vendor" else "Kitchen Application",
                    subtitle = if (latestApplication == null) {
                        "Share your homemade dishes on tabخa"
                    } else {
                        "Track ${latestApplication.kitchenName}"
                    },
                    badgeText = badgeText,
                    badgeBg = badgeBg,
                    badgeFg = badgeFg,
                    onClick = {
                        onDismiss()
                        onBecomeVendorClick()
                    }
                )
            }

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            Text(
                text = "Help & Support",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
            )

            SettingsActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = PotBrown,
                        modifier = Modifier.padding(10.dp)
                    )
                },
                iconBg = TahiniIvory,
                title = "Support",
                subtitle = "Contact platform support & track requests",
                onClick = {
                    onDismiss()
                    onOpenSupport()
                }
            )

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))

            SettingsActionRow(
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = Tab5aOnError,
                        modifier = Modifier.padding(10.dp)
                    )
                },
                iconBg = Tab5aErrorContainer,
                title = "Sign Out",
                titleColor = Tab5aOnError,
                subtitle = "Log out of your tabخa account",
                showChevron = false,
                onClick = {
                    onDismiss()
                    onLogout()
                }
            )

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: @Composable () -> Unit,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    titleColor: Color = Tab5aTextPrimary,
    badgeText: String? = null,
    badgeBg: Color = Color.Transparent,
    badgeFg: Color = Color.Transparent,
    showChevron: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            color = iconBg,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.size(40.dp),
            content = icon
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
                if (badgeText != null) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = Tab5aTextSecondary
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = Tab5aTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
