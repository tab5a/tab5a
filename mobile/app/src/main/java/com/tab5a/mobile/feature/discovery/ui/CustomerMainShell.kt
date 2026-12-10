package com.tab5a.mobile.feature.discovery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.auth.ui.RoleHomeScreen
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme

enum class CustomerBottomTab {
    HOME,
    COMMUNITY,
    PROFILE
}

/**
 * Persistent bottom navigation shell for logged-in CUSTOMER users:
 * Home (Discovery, with the kitchen page opened from it), Community (placeholder for upcoming feature), and Profile (RoleHomeScreen).
 */
@Composable
fun CustomerMainShell(
    authViewModel: AuthViewModel,
    onboardingViewModel: VendorOnboardingViewModel,
    customerHomeViewModel: CustomerHomeViewModel,
    kitchenDetailsViewModel: KitchenDetailsViewModel,
    cartItemCount: Int = 0,
    onOpenCartClick: () -> Unit = {},
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(CustomerBottomTab.HOME) }
    // Kitchen page opened from Home (KIT-01); null shows the Home list.
    var openKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }

    Tab5aTheme {
        Scaffold(
            containerColor = Tab5aBackground,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = selectedTab == CustomerBottomTab.HOME,
                        onClick = {
                            // tapping Home again from a kitchen page returns to the list
                            if (selectedTab == CustomerBottomTab.HOME) openKitchenId = null
                            selectedTab = CustomerBottomTab.HOME
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "Home"
                            )
                        },
                        label = { Text("Home") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HarissaRed,
                            selectedTextColor = HarissaRed,
                            indicatorColor = SteamCream.copy(alpha = 0.45f),
                            unselectedIconColor = Tab5aTextSecondary,
                            unselectedTextColor = Tab5aTextSecondary
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == CustomerBottomTab.COMMUNITY,
                        onClick = { selectedTab = CustomerBottomTab.COMMUNITY },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "Community"
                            )
                        },
                        label = { Text("Community") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HarissaRed,
                            selectedTextColor = HarissaRed,
                            indicatorColor = SteamCream.copy(alpha = 0.45f),
                            unselectedIconColor = Tab5aTextSecondary,
                            unselectedTextColor = Tab5aTextSecondary
                        )
                    )
                    NavigationBarItem(
                        selected = selectedTab == CustomerBottomTab.PROFILE,
                        onClick = { selectedTab = CustomerBottomTab.PROFILE },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile"
                            )
                        },
                        label = { Text("Profile") },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HarissaRed,
                            selectedTextColor = HarissaRed,
                            indicatorColor = SteamCream.copy(alpha = 0.45f),
                            unselectedIconColor = Tab5aTextSecondary,
                            unselectedTextColor = Tab5aTextSecondary
                        )
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    CustomerBottomTab.HOME -> {
                        val kitchenId = openKitchenId
                        if (kitchenId != null) {
                            BackHandler { openKitchenId = null }
                            KitchenDetailsScreen(
                                kitchenId = kitchenId,
                                viewModel = kitchenDetailsViewModel,
                                onBack = { openKitchenId = null }
                            )
                        } else {
                            CustomerHomeScreen(
                                viewModel = customerHomeViewModel,
                                onKitchenClick = { kitchen -> openKitchenId = kitchen.id }
                            )
                        }
                    }

                    CustomerBottomTab.COMMUNITY -> {
                        CommunityPlaceholderScreen()
                    }

                    CustomerBottomTab.PROFILE -> {
                        RoleHomeScreen(
                            viewModel = authViewModel,
                            onboardingViewModel = onboardingViewModel,
                            cartItemCount = cartItemCount,
                            onOpenCartClick = onOpenCartClick,
                            onBecomeVendorClick = onBecomeVendorClick,
                            onEnterVendorMode = onEnterVendorMode,
                            onLogout = onLogout
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityPlaceholderScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Favorite,
                contentDescription = null,
                tint = HarissaRed,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Community Feed",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Text(
                text = "Follow your favorite Alexandria home kitchens and explore updates here soon.",
                fontSize = 13.5.sp,
                color = Tab5aTextSecondary
            )
        }
    }
}
