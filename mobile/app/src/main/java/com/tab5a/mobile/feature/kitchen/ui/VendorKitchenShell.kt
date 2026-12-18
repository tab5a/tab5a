package com.tab5a.mobile.feature.kitchen.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.ui.components.DishImage
import com.tab5a.mobile.ui.theme.PomegranateDark
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio
import kotlinx.coroutines.delay

enum class VendorKitchenTab(val label: String, val iconRes: Int) {
    MENU("My Menu", R.drawable.ic_restaurant_menu),
    ORDERS("My Orders", R.drawable.ic_receipt_long),
    ANALYTICS("My Analytics", R.drawable.ic_monitoring),
    BZYADA("Tab5a Bzyada", R.drawable.ic_volunteer_activism)
}

enum class VendorOrdersSubTab(val label: String) {
    ACTIVE("Active"),
    PAST("Past")
}

private const val LIVE_POLL_INTERVAL_MS = 30_000L

@Composable
fun VendorKitchenShell(
    kitchenName: String,
    kitchenImageUrl: String?,
    availability: VendorKitchenAvailabilityDto?,
    selectedTab: VendorKitchenTab,
    activeOrdersCount: Int,
    onSelectTab: (VendorKitchenTab) -> Unit,
    onEnterCustomerMode: () -> Unit,
    onPollLiveOrders: () -> Unit,
    content: @Composable (VendorKitchenTab) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, selectedTab) {
        if (selectedTab == VendorKitchenTab.MENU || selectedTab == VendorKitchenTab.ORDERS) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(LIVE_POLL_INTERVAL_MS)
                    onPollLiveOrders()
                }
            }
        }
    }

    val effectiveStatus = availability?.effectiveStatus?.uppercase() ?: "OPEN"
    val isOpen = effectiveStatus == "OPEN"
    val isBusy = effectiveStatus == "BUSY"
    val statusText = when {
        isOpen -> "OPEN · ACCEPTING ORDERS"
        isBusy -> "BUSY · PAUSED"
        availability?.closedReason == "OUTSIDE_HOURS" -> "PAUSED · OUTSIDE HOURS"
        else -> "PAUSED"
    }
    val statusColor = when {
        isOpen -> ToastedPistachio
        isBusy -> SaffronGold
        else -> Tab5aTextSecondary
    }

    val pulseAlpha = if (isOpen) {
        val transition = rememberInfiniteTransition(label = "KitchenStatusPulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "KitchenStatusDotAlpha"
        ).value
    } else {
        1f
    }

    val tabScrollState = rememberScrollState()
    LaunchedEffect(selectedTab) {
        val maxScroll = tabScrollState.maxValue
        if (maxScroll > 0) {
            val target = when (selectedTab) {
                VendorKitchenTab.MENU -> 0
                VendorKitchenTab.BZYADA -> maxScroll
                VendorKitchenTab.ORDERS -> maxScroll / 4
                VendorKitchenTab.ANALYTICS -> (maxScroll * 3) / 4
            }
            tabScrollState.animateScrollTo(target)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        // Persistent sticky top shell (zero geometry shift across tabs)
        Surface(
            color = Tab5aSurface,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!kitchenImageUrl.isNullOrBlank()) {
                        DishImage(
                            imageUrl = kitchenImageUrl,
                            contentDescription = kitchenName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(RosewaterWash),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_storefront),
                                contentDescription = null,
                                tint = PomegranateRuby,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = kitchenName.ifBlank { "My Kitchen" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusText,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = RosewaterWash,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, PomegranateRuby.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onEnterCustomerMode)
                            .semantics { contentDescription = "Switch to Customer Mode" }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_visibility),
                                contentDescription = null,
                                tint = PomegranateDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Customer Mode",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PomegranateDark,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Level-1 horizontally scrollable single-row underline tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(tabScrollState)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VendorKitchenTab.entries.forEach { tab ->
                        val isSelected = tab == selectedTab
                        val badgeCount = if (tab == VendorKitchenTab.ORDERS) activeOrdersCount else 0
                        KitchenUnderlineTabItem(
                            tab = tab,
                            selected = isSelected,
                            badgeCount = badgeCount,
                            onClick = { onSelectTab(tab) }
                        )
                    }
                }
                HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            content(selectedTab)
        }
    }
}

@Composable
private fun KitchenUnderlineTabItem(
    tab: VendorKitchenTab,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit
) {
    val contentColor = if (selected) PomegranateRuby else Tab5aTextSecondary
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
                contentDescription = if (badgeCount > 0) "${tab.label}, $badgeCount active" else tab.label
            }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                painter = painterResource(id = tab.iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = tab.label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .widthIn(min = 18.dp)
                        .height(18.dp)
                        .clip(CircleShape)
                        .background(PomegranateRuby)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                    .background(PomegranateRuby)
            )
        } else {
            Spacer(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .height(3.dp)
            )
        }
    }
}
