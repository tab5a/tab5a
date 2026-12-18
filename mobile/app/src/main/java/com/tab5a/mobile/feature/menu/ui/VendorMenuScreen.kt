package com.tab5a.mobile.feature.menu.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.kitchen.MenuOffers
import com.tab5a.mobile.feature.menu.VendorMenuUiState
import com.tab5a.mobile.feature.menu.VendorMenuViewModel
import com.tab5a.mobile.feature.notifications.VendorNotificationsUiState
import com.tab5a.mobile.feature.notifications.VendorRemovalNotificationsCard
import com.tab5a.mobile.ui.components.DishImage
import com.tab5a.mobile.ui.components.Tab5aCard
import com.tab5a.mobile.ui.components.Tab5aEmptyStateCard
import com.tab5a.mobile.ui.components.Tab5aErrorStateCard
import com.tab5a.mobile.ui.components.Tab5aFilterPill
import com.tab5a.mobile.ui.components.Tab5aSkeletonBox
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateDark
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.ui.theme.ToastedPistachio
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val FILTER_SOLD_OUT = "__SOLD_OUT__"
private val HOURS_FORMATTER = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorMenuScreen(
    viewModel: VendorMenuViewModel,
    kitchenName: String,
    kitchenBio: String? = null,
    kitchenImageUrl: String? = null,
    isVerified: Boolean = false,
    availability: VendorKitchenAvailabilityDto? = null,
    isUpdatingAvailability: Boolean = false,
    activeOrdersCount: Int = 0,
    opensAt: String? = null,
    closesAt: String? = null,
    isSavingHours: Boolean = false,
    notificationState: VendorNotificationsUiState = VendorNotificationsUiState(),
    needsLocationReminder: Boolean = false,
    onRefreshNotifications: () -> Unit = {},
    onToggleTakingOrders: (Boolean) -> Unit = {},
    onPreviewKitchen: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenActiveOrders: () -> Unit = {},
    onAddDishClick: () -> Unit,
    onEditDishClick: (MenuItemDto) -> Unit,
    onSaveHours: (opensAt: String, closesAt: String, onDone: (String?) -> Unit) -> Unit = { _, _, done -> done(null) },
    onRefreshLiveOrders: () -> Unit = {},
    onKitchenPhotoClick: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.actionMessage) {
        state.actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    var deletingItem by remember { mutableStateOf<MenuItemDto?>(null) }
    var quickPriceItem by remember { mutableStateOf<MenuItemDto?>(null) }
    var showFlashOfferSheet by rememberSaveable { mutableStateOf(false) }
    var showEditHoursDialog by rememberSaveable { mutableStateOf(false) }

    val now = remember(state.items) { Instant.now() }
    val activeDishesCount = remember(state.items) { state.items.count { it.isAvailable && !it.isSoldOut } }
    val soldOutCount = remember(state.items) { state.items.count { !it.isAvailable || it.isSoldOut } }
    val liveOffersCount = remember(state.items, now) { state.items.count { it.hasActiveOffer(now) } }

    val filterPills = remember(state.items, state.categories) {
        val base = mutableListOf(
            MenuFilterPill(VendorMenuUiState.ALL_CATEGORIES, "All Dishes", state.items.size),
            MenuFilterPill("Trays & Feasts", "Trays & Feasts", state.items.count { it.category.equals("Trays & Feasts", true) }),
            MenuFilterPill("Single Portions", "Single Portions", state.items.count { it.category.equals("Single Portions", true) }),
            MenuFilterPill(FILTER_SOLD_OUT, "Sold Out", soldOutCount)
        )
        val extras = (state.categories + state.items.map { it.category })
            .map { it.trim() }
            .filter { cat ->
                cat.isNotEmpty() &&
                    !cat.equals("Trays & Feasts", true) &&
                    !cat.equals("Single Portions", true)
            }
            .distinct()
        extras.forEach { cat ->
            val count = state.items.count { it.category.equals(cat, true) }
            if (count > 0 || state.categories.contains(cat)) {
                base.add(MenuFilterPill(cat, cat, count))
            }
        }
        base
    }

    val visibleItems = remember(state.items, state.selectedCategory) {
        when (state.selectedCategory) {
            VendorMenuUiState.ALL_CATEGORIES -> state.items
            FILTER_SOLD_OUT -> state.items.filter { !it.isAvailable || it.isSoldOut }
            else -> state.items.filter { it.category.equals(state.selectedCategory, ignoreCase = true) }
        }
    }

    val isTakingOrders = availability?.chosenStatus?.equals("CLOSED", ignoreCase = true)?.not() ?: true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                viewModel.loadMenu(isRefresh = true)
                onRefreshLiveOrders()
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = Tab5aTokens.ScreenContentPadding,
                verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
            ) {
                item(key = "notifications") {
                    VendorRemovalNotificationsCard(
                        state = notificationState,
                        onRefresh = onRefreshNotifications
                    )
                }

                if (needsLocationReminder) {
                    item(key = "location_reminder") {
                        Surface(
                            color = TahiniIvory,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SteamCream),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenSettings)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = PotBrown,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Set your kitchen location in Settings so customers can order.",
                                    color = PotBrown,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = PotBrown,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (!state.isVendorApproved) {
                    item(key = "approval_banner") {
                        Surface(
                            color = TahiniIvory,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, SteamCream),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = SaffronGold,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = state.vendorApprovalMessage ?: "Your vendor application is pending approval.",
                                    color = PotBrown,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // 1. Kitchen Profile & Status Card
                item(key = "profile_card") {
                    KitchenProfileStatusCard(
                        kitchenName = kitchenName,
                        kitchenBio = kitchenBio,
                        kitchenImageUrl = kitchenImageUrl,
                        isVerified = isVerified,
                        isTakingOrders = isTakingOrders,
                        isUpdatingAvailability = isUpdatingAvailability,
                        availability = availability,
                        onToggleTakingOrders = onToggleTakingOrders,
                        onPreviewKitchen = onPreviewKitchen,
                        onOpenCommunity = onOpenCommunity,
                        onOpenSettings = onOpenSettings,
                        onKitchenPhotoClick = onKitchenPhotoClick
                    )
                }

                // 2. Quick Actions (+ New Dish & + Flash Offer)
                item(key = "quick_actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 118.dp)
                                .clip(RoundedCornerShape(Tab5aTokens.CardRadius))
                                .background(Brush.linearGradient(listOf(PomegranateRuby, PomegranateDark)))
                                .clickable(enabled = state.isVendorApproved, onClick = onAddDishClick)
                                .padding(14.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Tab5aSurface.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = Tab5aSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Tab5aSurface.copy(alpha = 0.75f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "+ New Dish",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Tab5aSurface
                                    )
                                    Text(
                                        text = "Publish item or tray",
                                        fontSize = 12.sp,
                                        color = Tab5aSurface.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            color = Tab5aSurface,
                            shape = RoundedCornerShape(Tab5aTokens.CardRadius),
                            border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
                            shadowElevation = Tab5aTokens.CardElevation,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 118.dp)
                                .clip(RoundedCornerShape(Tab5aTokens.CardRadius))
                                .clickable(
                                    enabled = state.isVendorApproved && state.items.isNotEmpty(),
                                    onClick = { showFlashOfferSheet = true }
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(TahiniIvory),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_local_fire_department),
                                            contentDescription = null,
                                            tint = SaffronGold,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Surface(color = SteamCream, shape = CircleShape) {
                                        Text(
                                            text = "PROMO",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PotBrown,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "+ Flash Offer",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Tab5aTextPrimary
                                    )
                                    Text(
                                        text = if (state.items.isEmpty()) "Add a dish first" else "Timed meal discounts",
                                        fontSize = 12.sp,
                                        color = Tab5aTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 3-Column Live KPI Strip
                item(key = "kpi_strip") {
                    Surface(
                        color = Tab5aSurface,
                        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
                        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
                        shadowElevation = Tab5aTokens.CardElevation,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KpiTile(
                                label = "ACTIVE DISHES",
                                value = activeDishesCount.toString(),
                                valueColor = Tab5aTextPrimary,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            Surface(
                                color = RosewaterWash,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenActiveOrders)
                                    .semantics { contentDescription = "Active orders: $activeOrdersCount. Tap to view." }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "ACTIVE ORDERS",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.4.sp,
                                        color = PomegranateDark,
                                        maxLines = 1
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = activeOrdersCount.toString(),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = PomegranateRuby
                                        )
                                        Icon(
                                            imageVector = Icons.Default.ShoppingCart,
                                            contentDescription = null,
                                            tint = PomegranateRuby,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            KpiTile(
                                label = "LIVE OFFERS",
                                value = liveOffersCount.toString(),
                                valueColor = ToastedPistachio,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }

                // 4. My Dishes & Trays header + filter pills
                item(key = "dishes_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My Dishes & Trays",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Surface(color = Tab5aFieldBackground, shape = CircleShape) {
                                Text(
                                    text = "${state.items.size} total",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Tab5aTextSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterPills.forEach { pill ->
                                Tab5aFilterPill(
                                    label = "${pill.label} (${pill.count})",
                                    selected = state.selectedCategory == pill.key,
                                    onClick = { viewModel.selectCategory(pill.key) }
                                )
                            }
                        }
                    }
                }

                // States: Loading / Error / Empty / List
                when {
                    state.isLoading && state.items.isEmpty() -> {
                        items(2) { VendorDishSkeletonCard() }
                    }

                    state.errorMessage != null && state.items.isEmpty() -> {
                        item(key = "menu_error") {
                            Tab5aErrorStateCard(
                                title = "Could not load your menu",
                                message = state.errorMessage!!,
                                onRetry = { viewModel.loadMenu(isRefresh = false) }
                            )
                        }
                    }

                    visibleItems.isEmpty() -> {
                        item(key = "menu_empty") {
                            Tab5aEmptyStateCard(
                                iconRes = R.drawable.ic_restaurant_menu,
                                title = if (state.items.isEmpty()) "No dishes published yet" else "No dishes in this filter",
                                subtitle = if (state.items.isEmpty()) {
                                    "Add your first homemade dish or family tray to start receiving orders."
                                } else {
                                    "Try another category filter or publish a new dish."
                                },
                                actionLabel = if (state.items.isEmpty() && state.isVendorApproved) "+ New Dish" else null,
                                onAction = if (state.items.isEmpty() && state.isVendorApproved) onAddDishClick else null
                            )
                        }
                    }

                    else -> {
                        items(visibleItems, key = { it.id }) { item ->
                            VendorDishCard(
                                item = item,
                                now = now,
                                enabled = state.isVendorApproved && !state.isSubmitting,
                                onEdit = { onEditDishClick(item) },
                                onDelete = { deletingItem = item },
                                onQuickPriceClick = { quickPriceItem = item },
                                onToggleAvailable = { next -> viewModel.toggleAvailability(item.id, next) }
                            )
                        }
                    }
                }

                // 5. Operating Hours Footer Card
                item(key = "operating_hours") {
                    OperatingHoursCard(
                        opensAt = opensAt,
                        closesAt = closesAt,
                        isTakingOrders = isTakingOrders,
                        onEditClick = { showEditHoursDialog = true }
                    )
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }

    deletingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = Tab5aSurface,
            title = { Text("Delete dish?", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary) },
            text = {
                Text(
                    "\"${target.name}\" will be removed from your menu. Past orders that included it will remain intact.",
                    color = Tab5aTextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.id
                        deletingItem = null
                        viewModel.deleteMenuItem(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Tab5aOnError)
                ) {
                    Text("Delete", color = Tab5aSurface)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingItem = null }) {
                    Text("Cancel", color = Tab5aTextSecondary)
                }
            }
        )
    }

    quickPriceItem?.let { target ->
        QuickPriceDialog(
            item = target,
            isSubmitting = state.isSubmitting,
            onDismiss = { if (!state.isSubmitting) quickPriceItem = null },
            onSave = { priceText, onErr ->
                viewModel.updateQuickPrice(
                    itemId = target.id,
                    priceText = priceText,
                    version = target.version,
                    onSuccess = { quickPriceItem = null },
                    onError = onErr
                )
            }
        )
    }

    if (showFlashOfferSheet) {
        FlashOfferBottomSheet(
            items = state.items,
            isSubmitting = state.isSubmitting,
            onDismiss = { if (!state.isSubmitting) showFlashOfferSheet = false },
            onSaveOffer = { item, offerPrice, offerEndsAt, onErr ->
                viewModel.updateQuickOffer(
                    itemId = item.id,
                    regularPrice = item.price,
                    offerPriceText = offerPrice,
                    offerEndsAtText = offerEndsAt,
                    version = item.version,
                    onSuccess = { showFlashOfferSheet = false },
                    onError = onErr
                )
            }
        )
    }

    if (showEditHoursDialog) {
        EditOperatingHoursDialog(
            initialOpensAt = opensAt,
            initialClosesAt = closesAt,
            isSaving = isSavingHours,
            onDismiss = { if (!isSavingHours) showEditHoursDialog = false },
            onOpenFullSettings = {
                showEditHoursDialog = false
                onOpenSettings()
            },
            onSave = { openStr, closeStr, onErr ->
                onSaveHours(openStr, closeStr) { err ->
                    if (err == null) {
                        showEditHoursDialog = false
                    } else {
                        onErr(err)
                    }
                }
            }
        )
    }
}

private data class MenuFilterPill(val key: String, val label: String, val count: Int)

private fun MenuItemDto.hasActiveOffer(now: Instant): Boolean {
    val offer = offerPrice ?: return false
    if (offer <= 0.0 || offer >= price) return false
    val ends = MenuOffers.parseEndsAt(offerEndsAt)
    return ends == null || ends.isAfter(now)
}

@Composable
private fun VendorDishSkeletonCard() {
    Tab5aCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab5aSkeletonBox(shape = RoundedCornerShape(12.dp), modifier = Modifier.size(76.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.65f).height(16.dp))
                Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.9f).height(12.dp))
                Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.4f).height(14.dp))
            }
        }
    }
}

@Composable
private fun KitchenProfileStatusCard(
    kitchenName: String,
    kitchenBio: String?,
    kitchenImageUrl: String?,
    isVerified: Boolean,
    isTakingOrders: Boolean,
    isUpdatingAvailability: Boolean,
    availability: VendorKitchenAvailabilityDto?,
    onToggleTakingOrders: (Boolean) -> Unit,
    onPreviewKitchen: () -> Unit,
    onOpenCommunity: () -> Unit,
    onOpenSettings: () -> Unit,
    onKitchenPhotoClick: () -> Unit
) {
    val hasPhoto = !kitchenImageUrl.isNullOrBlank()
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        shadowElevation = Tab5aTokens.CardElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Banner photo matching Home's KitchenCard framing (118.dp, ContentScale.Crop)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(118.dp)
                    .background(Brush.linearGradient(listOf(RosewaterWash, TahiniIvory, SteamCream)))
                    .clickable(role = Role.Button, onClick = onKitchenPhotoClick)
                    .semantics {
                        contentDescription = if (hasPhoto) "Preview or edit kitchen photo" else "Add kitchen photo"
                    }
            ) {
                if (hasPhoto) {
                    DishImage(
                        imageUrl = kitchenImageUrl,
                        contentDescription = "$kitchenName photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Tab5aSurface.copy(alpha = 0.85f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_storefront),
                                contentDescription = null,
                                tint = PomegranateRuby,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Add a kitchen photo for Home & storefront",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = PotBrown.copy(alpha = 0.82f)
                        )
                    }
                }

                if (isVerified) {
                    Surface(
                        color = Tab5aSurface.copy(alpha = 0.94f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_verified),
                                contentDescription = null,
                                tint = ToastedPistachio,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Verified",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ToastedPistachio
                            )
                        }
                    }
                }

                Surface(
                    color = Tab5aSurface.copy(alpha = 0.94f),
                    shape = CircleShape,
                    shadowElevation = 2.dp,
                    border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_camera_alt),
                            contentDescription = null,
                            tint = PomegranateRuby,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hasPhoto) "Edit photo" else "Add photo",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(Tab5aTokens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = kitchenName.ifBlank { "My Kitchen" },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = kitchenBio?.takeIf { it.isNotBlank() } ?: "Home-cooked meals made fresh to order",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tab5aTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onOpenCommunity,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Tab5aFieldBackground)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_forum),
                            contentDescription = "Open Community Feed",
                            tint = Tab5aTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Tab5aFieldBackground)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Kitchen Settings",
                            tint = Tab5aTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Switch(
                                checked = isTakingOrders,
                                onCheckedChange = onToggleTakingOrders,
                                enabled = !isUpdatingAvailability,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Tab5aSurface,
                                    checkedTrackColor = ToastedPistachio,
                                    uncheckedThumbColor = Tab5aSurface,
                                    uncheckedTrackColor = Tab5aTextSecondary.copy(alpha = 0.45f)
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isTakingOrders) "Taking Orders" else "Kitchen Paused",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isTakingOrders) ToastedPistachio else Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        isUpdatingAvailability -> "Updating status..."
                                        isTakingOrders && availability?.effectiveStatus == "CLOSED" -> "Outside opening hours"
                                        isTakingOrders -> "Tap to pause rush"
                                        else -> "Tap to reopen kitchen"
                                    },
                                    fontSize = 10.5.sp,
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            color = Tab5aSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Tab5aBorder),
                            modifier = Modifier
                                .heightIn(min = Tab5aTokens.MinTouchTarget)
                                .clip(CircleShape)
                                .clickable(onClick = onPreviewKitchen)
                                .semantics { contentDescription = "Preview Kitchen storefront" }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_visibility),
                                    contentDescription = null,
                                    tint = PomegranateRuby,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Preview",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = Tab5aTextSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = valueColor,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun VendorDishCard(
    item: MenuItemDto,
    now: Instant,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onQuickPriceClick: () -> Unit,
    onToggleAvailable: (Boolean) -> Unit
) {
    val activeOffer = item.hasActiveOffer(now)
    val endsAt = remember(item.offerEndsAt) { MenuOffers.parseEndsAt(item.offerEndsAt) }
    val countdown = remember(endsAt, now) { MenuOffers.endsInLabel(endsAt, now) }
    val discountPct = remember(item.price, item.offerPrice, activeOffer) {
        if (!activeOffer || item.offerPrice == null || item.price <= 0.0) null
        else ((1.0 - item.offerPrice / item.price) * 100.0).roundToInt().coerceAtLeast(1)
    }
    val isUnavailable = !item.isAvailable || item.isSoldOut
    val isTray = item.category.contains("tray", ignoreCase = true)

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isUnavailable) 0.85f else 1f)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeOffer) {
                Surface(
                    color = TahiniIvory,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_timer),
                                contentDescription = null,
                                tint = PomegranateRuby,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = countdown?.let { "Flash Promo Live • $it" } ?: "Flash Promo Live",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PotBrown
                            )
                        }
                        if (discountPct != null) {
                            Text(
                                text = "-$discountPct% OFF",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PomegranateRuby
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Tab5aFieldBackground)
                ) {
                    DishImage(
                        imageUrl = item.thumbnailUrl ?: item.imageUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isTray && !isUnavailable) {
                        Surface(
                            color = Tab5aSurface.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                        ) {
                            Text(
                                text = "Tray",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (isUnavailable) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Tab5aTextPrimary.copy(alpha = 0.52f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(color = Tab5aOnError, shape = RoundedCornerShape(4.dp)) {
                                Text(
                                    text = "SOLD OUT",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Tab5aSurface,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.description.isNotBlank()) {
                                Text(
                                    text = item.description,
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val remaining = item.remainingDailyPortions
                            val limit = item.dailyBatchLimit
                            if (limit != null && remaining != null) {
                                Text(
                                    text = "$remaining of $limit left today",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (remaining == 0) Tab5aOnError else ToastedPistachio
                                )
                            }
                        }
                        IconButton(
                            onClick = onEdit,
                            enabled = enabled,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit ${item.name}",
                                tint = Tab5aTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            enabled = enabled,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete ${item.name}",
                                tint = Tab5aTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Tab5aFieldBackground,
                            shape = CircleShape,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = enabled, onClick = onQuickPriceClick)
                                .semantics { contentDescription = "Quick edit price for ${item.name}" }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (activeOffer && item.offerPrice != null) {
                                    Text(
                                        text = KitchenFormatters.money(item.offerPrice),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PomegranateRuby
                                    )
                                    Text(
                                        text = KitchenFormatters.money(item.price),
                                        fontSize = 11.sp,
                                        textDecoration = TextDecoration.LineThrough,
                                        color = Tab5aTextSecondary
                                    )
                                } else {
                                    Text(
                                        text = KitchenFormatters.money(item.price),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isUnavailable) Tab5aTextSecondary else PomegranateRuby
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isUnavailable) "Unavailable" else "In Stock",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnavailable) Tab5aOnError else ToastedPistachio
                            )
                            Switch(
                                checked = item.isAvailable && !item.isManuallySoldOut,
                                onCheckedChange = onToggleAvailable,
                                enabled = enabled,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Tab5aSurface,
                                    checkedTrackColor = ToastedPistachio,
                                    uncheckedThumbColor = Tab5aSurface,
                                    uncheckedTrackColor = Tab5aTextSecondary.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OperatingHoursCard(
    opensAt: String?,
    closesAt: String?,
    isTakingOrders: Boolean,
    onEditClick: () -> Unit
) {
    val formattedRange = remember(opensAt, closesAt) {
        if (opensAt.isNullOrBlank() || closesAt.isNullOrBlank()) {
            "Not set (always open)"
        } else {
            val open = runCatching { HOURS_FORMATTER.format(LocalTime.parse(opensAt.take(5))) }.getOrDefault(opensAt)
            val close = runCatching { HOURS_FORMATTER.format(LocalTime.parse(closesAt.take(5))) }.getOrDefault(closesAt)
            "$open – $close"
        }
    }
    Surface(
        color = Tab5aFieldBackground,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Tab5aSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_schedule),
                    contentDescription = null,
                    tint = PomegranateRuby,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Operating Hours",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Text(
                    text = formattedRange,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PomegranateRuby
                )
                Text(
                    text = if (isTakingOrders) "Kitchen accepting in-app orders" else "Kitchen is currently paused",
                    fontSize = 11.5.sp,
                    color = Tab5aTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = Tab5aSurface,
                shape = CircleShape,
                border = BorderStroke(1.dp, Tab5aBorder),
                modifier = Modifier
                    .heightIn(min = 38.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEditClick)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        tint = PomegranateRuby,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Edit",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPriceDialog(
    item: MenuItemDto,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, (String) -> Unit) -> Unit
) {
    val initial = if (item.price % 1.0 == 0.0) item.price.toLong().toString() else String.format(Locale.US, "%.2f", item.price)
    var priceText by remember(item.id) { mutableStateOf(initial) }
    var error by remember(item.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tab5aSurface,
        title = {
            Text(
                text = "Update Price",
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.name, fontSize = 13.sp, color = Tab5aTextSecondary)
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("Price (EGP)") },
                    singleLine = true,
                    isError = error != null,
                    enabled = !isSubmitting,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PomegranateRuby,
                        unfocusedBorderColor = Tab5aBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let {
                    Text(it, color = Tab5aOnError, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = { onSave(priceText) { error = it } },
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)
            ) {
                Text(if (isSubmitting) "Saving..." else "Save", color = Tab5aSurface)
            }
        },
        dismissButton = {
            TextButton(enabled = !isSubmitting, onClick = onDismiss) {
                Text("Cancel", color = Tab5aTextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlashOfferBottomSheet(
    items: List<MenuItemDto>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveOffer: (MenuItemDto, String, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedItemId by remember { mutableStateOf(items.firstOrNull()?.id) }
    val selectedItem = items.firstOrNull { it.id == selectedItemId } ?: items.firstOrNull()
    var offerPriceText by remember(selectedItem?.id) {
        mutableStateOf(
            selectedItem?.offerPrice?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else String.format(Locale.US, "%.2f", it)
            }.orEmpty()
        )
    }
    var offerEndsAtIso by remember(selectedItem?.id) { mutableStateOf(selectedItem?.offerEndsAt.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Tab5aSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Create Flash Offer", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            Text("Select a dish and set a discounted price below its regular price.", fontSize = 12.5.sp, color = Tab5aTextSecondary)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .background(Tab5aFieldBackground, RoundedCornerShape(12.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items.forEach { dish ->
                    val chosen = dish.id == selectedItem?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !isSubmitting) { selectedItemId = dish.id; error = null }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = chosen,
                            onClick = { selectedItemId = dish.id; error = null },
                            colors = RadioButtonDefaults.colors(selectedColor = PomegranateRuby)
                        )
                        Text(
                            text = dish.name,
                            fontSize = 13.sp,
                            fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = KitchenFormatters.money(dish.price),
                            fontSize = 12.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = offerPriceText,
                onValueChange = { offerPriceText = it; error = null },
                label = { Text("Offer Price (EGP)") },
                placeholder = { selectedItem?.let { Text("Less than ${KitchenFormatters.money(it.price)}") } },
                singleLine = true,
                enabled = !isSubmitting && selectedItem != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    val zone = ZoneId.systemDefault()
                    val init = runCatching { Instant.parse(offerEndsAtIso).atZone(zone) }
                        .getOrElse { ZonedDateTime.now(zone).plusHours(4) }
                    DatePickerDialog(context, { _, y, m, d ->
                        TimePickerDialog(context, { _, h, min ->
                            offerEndsAtIso = ZonedDateTime.of(LocalDate.of(y, m + 1, d), LocalTime.of(h, min), zone)
                                .toInstant().toString()
                            error = null
                        }, init.hour, init.minute, true).show()
                    }, init.year, init.monthValue - 1, init.dayOfMonth).show()
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(painter = painterResource(id = R.drawable.ic_timer), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                val label = offerEndsAtIso.takeIf { it.isNotBlank() }?.let { iso ->
                    runCatching {
                        val zdt = Instant.parse(iso).atZone(ZoneId.systemDefault())
                        "Ends ${DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US).format(zdt)}"
                    }.getOrNull()
                } ?: "Set Offer End Time (Optional)"
                Text(label, color = Tab5aTextPrimary)
            }

            error?.let { Text(it, color = Tab5aOnError, fontSize = 12.sp) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedItem?.offerPrice != null) {
                    OutlinedButton(
                        enabled = !isSubmitting,
                        onClick = { onSaveOffer(selectedItem, "", "") { error = it } },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Remove Offer", color = Tab5aOnError)
                    }
                }
                Button(
                    enabled = !isSubmitting && selectedItem != null,
                    onClick = {
                        selectedItem?.let { onSaveOffer(it, offerPriceText, offerEndsAtIso) { error = it } }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isSubmitting) "Saving..." else "Publish Offer", color = Tab5aSurface, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun EditOperatingHoursDialog(
    initialOpensAt: String?,
    initialClosesAt: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit,
    onSave: (String, String, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    var opensAt by remember { mutableStateOf(initialOpensAt?.take(5).orEmpty()) }
    var closesAt by remember { mutableStateOf(initialClosesAt?.take(5).orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun pickTime(current: String, defaultH: Int, onPicked: (String) -> Unit) {
        val parsed = runCatching { LocalTime.parse(current) }.getOrNull()
        TimePickerDialog(context, { _, h, m ->
            onPicked(String.format(Locale.US, "%02d:%02d", h, m))
            error = null
        }, parsed?.hour ?: defaultH, parsed?.minute ?: 0, false).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tab5aSurface,
        title = { Text("Operating Hours", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Daily kitchen hours (Cairo time).", fontSize = 12.5.sp, color = Tab5aTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isSaving) { pickTime(opensAt, 12) { opensAt = it } }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("OPENS AT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
                            Text(
                                text = opensAt.ifBlank { "Pick time" }.let {
                                    runCatching { HOURS_FORMATTER.format(LocalTime.parse(it)) }.getOrDefault(it)
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                        }
                    }
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isSaving) { pickTime(closesAt, 22) { closesAt = it } }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("CLOSES AT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
                            Text(
                                text = closesAt.ifBlank { "Pick time" }.let {
                                    runCatching { HOURS_FORMATTER.format(LocalTime.parse(it)) }.getOrDefault(it)
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    if (opensAt.isNotBlank() || closesAt.isNotBlank()) {
                        TextButton(
                            enabled = !isSaving,
                            onClick = { opensAt = ""; closesAt = ""; error = null },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text("Clear hours", color = Tab5aTextSecondary, fontSize = 12.sp)
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }
                    TextButton(
                        enabled = !isSaving,
                        onClick = onOpenFullSettings,
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text("Full Kitchen Settings", color = PomegranateRuby, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                error?.let { Text(it, color = Tab5aOnError, fontSize = 12.sp) }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = { onSave(opensAt, closesAt) { error = it } },
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)
            ) {
                Text(if (isSaving) "Saving..." else "Save", color = Tab5aSurface)
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancel", color = Tab5aTextSecondary)
            }
        }
    )
}
