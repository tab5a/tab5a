package com.tab5a.mobile.feature.auth.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.onboarding.VendorOnboardingUiState
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.onboarding.ui.VendorDecisionBanner
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import java.util.Locale

private val ProfileWarmBg = Color(0xFFFAF8F5)
private val ProfileBorder = Color(0xFFECE6DF)
private val ProfileBurntOrange = Color(0xFFB83B00)
private val ProfileBadgeAmberBg = Color(0xFFFEF3C7)
private val ProfileBadgeAmberText = Color(0xFF92400E)

/**
 * Customer Profile & Hub Screen (styled after Stitch TAB-55_user-profile.png)
 * Surfaces Vendor Onboarding CTA (VEND-01 / VEND-03) and in-app Decision Banner (VEND-06).
 */
@Composable
fun RoleHomeScreen(
    viewModel: AuthViewModel,
    onboardingViewModel: VendorOnboardingViewModel? = null,
    cartItemCount: Int = 0,
    onOpenCartClick: () -> Unit = {},
    onBecomeVendorClick: () -> Unit = {},
    onEnterVendorMode: () -> Unit = {},
    onLogout: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val onboardingState = onboardingViewModel?.uiState?.collectAsState()?.value
        ?: VendorOnboardingUiState()

    LaunchedEffect(uiState.isLoggedIn, uiState.userRole) {
        if (uiState.isLoggedIn && !uiState.userRole.equals("ADMIN", ignoreCase = true)) {
            onboardingViewModel?.loadLatestApplication(silent = true)
        }
    }

    val displayName = uiState.userName.ifBlank {
        uiState.userEmail.substringBefore("@").ifBlank { "Tab5a Foodie" }
    }
    val latestApp = onboardingState.latestApplication
    val decisionBannerApp = latestApp?.takeIf { app ->
        onboardingState.dismissedBannerAppId != app.applicationId &&
            (app.status.equals(VendorApplicationStatuses.APPROVED, ignoreCase = true) ||
                app.status.equals(VendorApplicationStatuses.REJECTED, ignoreCase = true))
    }

    Tab5aTheme {
        Scaffold(
            containerColor = ProfileWarmBg,
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "My Profile",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Surface(
                                color = ProfileBadgeAmberBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = uiState.userRole.ifBlank { "CUSTOMER" },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ProfileBadgeAmberText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onOpenCartClick) {
                                BadgedBox(
                                    badge = {
                                        if (cartItemCount > 0) {
                                            Badge(containerColor = HarissaRed) {
                                                Text(text = "$cartItemCount")
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ShoppingCart,
                                        contentDescription = "Cart",
                                        tint = Tab5aTextPrimary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.logout()
                                    onLogout()
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = "Sign out",
                                    tint = Tab5aTextPrimary
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (uiState.warningMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SteamCream),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.warningMessage ?: "",
                            color = PotBrown,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                // VEND-06 (TAB-58 / TAB-168): Surface admin decision notification banner in-app
                if (decisionBannerApp != null) {
                    VendorDecisionBanner(
                        application = decisionBannerApp,
                        onEnterVendorMode = onEnterVendorMode,
                        onReapplyClick = {
                            onboardingViewModel?.startReapply()
                            onBecomeVendorClick()
                        },
                        onDismiss = { onboardingViewModel?.dismissDecisionBanner(decisionBannerApp.applicationId) }
                    )
                }

                // Profile header card matching Stitch TAB-55_user-profile.png
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, ProfileBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFDF1EA)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = displayName.take(1).uppercase(Locale.getDefault()),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = ProfileBurntOrange
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (uiState.userEmail.isNotBlank()) {
                                Text(
                                    text = uiState.userEmail,
                                    fontSize = 13.sp,
                                    color = HarissaRed,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Alexandria, Egypt",
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                    }
                }

                // VEND-01 / VEND-03 Entry Card: Become a Vendor / Track Application Status
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFFFFEFE3), Color(0xFFFAF6F2))
                            )
                        )
                        .clickable(onClick = onBecomeVendorClick)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                color = Color(0xFFFDE4D6),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "\uD83C\uDF72  TAB5A PARTNER",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ProfileBurntOrange,
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            if (latestApp != null) {
                                val (statusText, statusBg, statusFg) = when (latestApp.status.uppercase()) {
                                    VendorApplicationStatuses.PENDING ->
                                        Triple("Pending Review", ProfileBadgeAmberBg, ProfileBadgeAmberText)
                                    VendorApplicationStatuses.APPROVED ->
                                        Triple("Approved", Color(0xFFD1FAE5), Color(0xFF047857))
                                    VendorApplicationStatuses.REJECTED ->
                                        Triple("Needs Updates", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                                    else ->
                                        Triple("Withdrawn", Color(0xFFE5E7EB), Color(0xFF4B5563))
                                }
                                Surface(color = statusBg, shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = statusText,
                                        color = statusFg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (latestApp == null) {
                                "Become a Vendor on Tab5a"
                            } else {
                                "Your Kitchen Application: ${latestApp.kitchenName}"
                            },
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )

                        Text(
                            text = if (latestApp == null) {
                                "Share your homemade Egyptian dishes with Alexandria neighbors and keep 88% of your earnings."
                            } else {
                                "Tap to view your application status, review timeline, or manage your submission."
                            },
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = Color(0xFF5C534E)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (latestApp == null) "Start Application" else "Track Application",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = ProfileBurntOrange
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = ProfileBurntOrange,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
