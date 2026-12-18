package com.tab5a.mobile.feature.menu.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.feature.kitchen.MenuOffers
import com.tab5a.mobile.feature.menu.VendorMenuUiState
import com.tab5a.mobile.feature.menu.VendorMenuViewModel
import com.tab5a.mobile.ui.theme.*
import java.time.Instant
import java.util.Locale
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.tab5a.mobile.ui.components.DishImage

private val WarmBackground = Color(0xFFFAF8F5)
private val WarmBorder = Color(0xFFECE6DF)
private val WarmChipSelected = Color(0xFF1A1614)
private val WarmPriceBg = Color(0xFFFDF2EC)
private val WarmIconBg = Color(0xFFFCE9DF)
private val SoldOutCardBg = Color(0xFFF1EFEA)
private val KitchenGreen = Color(0xFF15803D)
private val SoldOutRed = Color(0xFFDC2626)
private val SoldOutOverlay = Color(0x991F2937)

// main vendor menu screen with pull-to-refresh and reload (menu-10)
@Composable
fun VendorMenuScreen(
    viewModel: VendorMenuViewModel,
    kitchenName: String,
    onAnalyticsClick: () -> Unit = {},
    onAddDishClick: () -> Unit = {},
    onEditDishClick: (MenuItemDto) -> Unit = {},
    onAddCategoryClick: () -> Unit = {},
    onLogoutClick: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    VendorMenuContent(
        uiState = uiState,
        kitchenName = kitchenName,
        onRefresh = { viewModel.loadMenu(isRefresh = true) },
        onRetry = { viewModel.loadMenu(isRefresh = false) },
        onSelectCategory = viewModel::selectCategory,
        onAddCategoryClick = onAddCategoryClick,
        onAnalyticsClick = onAnalyticsClick,
        onAddDishClick = onAddDishClick,
        onEditDishClick = onEditDishClick,
        onDeleteDishConfirm = { item -> viewModel.deleteMenuItem(item.id) },
        onToggleAvailability = { item, isAvailable -> viewModel.toggleAvailability(item.id, isAvailable) },
        onLogoutClick = onLogoutClick
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorMenuContent(
    uiState: VendorMenuUiState,
    kitchenName: String,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onAddCategoryClick: () -> Unit = {},
    onAnalyticsClick: () -> Unit = {},
    onAddDishClick: () -> Unit = {},
    onEditDishClick: (MenuItemDto) -> Unit = {},
    onDeleteDishConfirm: (MenuItemDto) -> Unit = {},
    onToggleAvailability: (MenuItemDto, Boolean) -> Unit = { _, _ -> },
    onLogoutClick: () -> Unit = {}
) {
    var itemToDelete by remember { mutableStateOf<MenuItemDto?>(null) }

    val categories = buildList {
        add(VendorMenuUiState.ALL_CATEGORIES)
        (uiState.categories + uiState.items.map { it.category }).distinct().forEach { add(it) }
    }

    val displayedItems = if (uiState.selectedCategory == VendorMenuUiState.ALL_CATEGORIES) {
        uiState.items
    } else {
        uiState.items.filter { it.category == uiState.selectedCategory }
    }

    Tab5aTheme {
        Scaffold(
            containerColor = WarmBackground
        ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    KitchenHeaderCard(
                        kitchenName = kitchenName.ifBlank { "My Kitchen" },
                        onLogoutClick = onLogoutClick
                    )
                }


                if (!uiState.isVendorApproved) {
                    item {
                        VendorApprovalBannerCard(
                            message = uiState.vendorApprovalMessage
                                ?: "Only approved vendors can manage menu items",
                            onRefreshClick = onRetry
                        )
                    }
                } else {
                    item {
                        AnalyticsActionCard(onClick = onAnalyticsClick)
                    }

                    item {
                        AddDishActionCard(onAddDishClick = onAddDishClick)
                    }

                    item {
                        MenuSectionHeader(
                            isLoading = uiState.isLoading || uiState.isRefreshing,
                            onReloadClick = onRefresh
                        )
                    }

                    item {
                        CategoryFilterRow(
                            categories = categories,
                            items = uiState.items,
                            selectedCategory = uiState.selectedCategory,
                            onSelectCategory = onSelectCategory,
                            onAddCategoryClick = onAddCategoryClick
                        )
                    }

                    if (uiState.errorMessage != null) {
                        item {
                            ErrorBanner(
                                message = uiState.errorMessage,
                                onRetry = onRetry
                            )
                        }
                    }

                    if (uiState.isLoading && uiState.items.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = HarissaRed)
                            }
                        }
                    } else if (displayedItems.isEmpty() && uiState.errorMessage == null) {
                        item {
                            EmptyMenuCard(onAddDishClick = onAddDishClick)
                        }
                    } else {
                        items(displayedItems, key = { it.id }) { item ->
                            MenuItemCard(
                                item = item,
                                onEditClick = { onEditDishClick(item) },
                                onDeleteClick = { itemToDelete = item },
                                onToggleAvailability = { checked -> onToggleAvailability(item, checked) }
                            )
                        }
                    }
                }
            }
        }
    }
    }

    itemToDelete?.let { pendingItem ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = {
                Text(
                    text = "Delete Dish",
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
            },
            text = {
                Text(
                    text = "Remove \"${pendingItem.name}\" from your menu?",
                    color = Tab5aTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDishConfirm(pendingItem)
                        itemToDelete = null
                    }
                ) {
                    Text("Delete", color = SoldOutRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("Cancel", color = Tab5aTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AnalyticsActionCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Analytics", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("View your kitchen performance", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = HarissaRed)
        }
    }
}

@Composable
private fun KitchenHeaderCard(
    kitchenName: String,
    onLogoutClick: () -> Unit = {}
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(WarmIconBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = kitchenName.take(1).uppercase(Locale.getDefault()),
                    color = HarissaRed,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = kitchenName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Vendor Menu Management",
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary
                )
            }
            IconButton(onClick = onLogoutClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                    contentDescription = "Sign out",
                    tint = HarissaRed
                )
            }
        }
    }
}

@Composable
private fun AddDishActionCard(onAddDishClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color(0xFFE25525), HarissaRed)
                )
            )
            .clickable(onClick = onAddDishClick)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Dish",
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = "+ New Dish",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Publish item or tray to your menu",
                        color = Color(0xFFFFE5D9),
                        fontSize = 12.sp
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun MenuSectionHeader(
    isLoading: Boolean,
    onReloadClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "My Dishes & Trays",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp,
            color = Tab5aTextPrimary
        )
        TextButton(
            onClick = onReloadClick,
            enabled = !isLoading
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = "Reload menu",
                tint = HarissaRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Reload",
                color = HarissaRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CategoryFilterRow(
    categories: List<String>,
    items: List<MenuItemDto>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onAddCategoryClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { category ->
            val count = if (category == VendorMenuUiState.ALL_CATEGORIES) {
                items.size
            } else {
                items.count { it.category == category }
            }
            val selected = category == selectedCategory
            FilterChip(
                selected = selected,
                onClick = { onSelectCategory(category) },
                shape = RoundedCornerShape(50),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = WarmBorder,
                    selectedBorderColor = WarmChipSelected
                ),
                label = {
                    Text(
                        text = "$category ($count)",
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = WarmChipSelected,
                    selectedLabelColor = Color.White,
                    containerColor = Color.White,
                    labelColor = Tab5aTextPrimary
                )
            )
        }
        AssistChip(
            onClick = onAddCategoryClick,
            shape = RoundedCornerShape(50),
            label = {
                Text(
                    text = "+ Category",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HarissaRed
                )
            }
        )
    }
}

@Composable
private fun MenuItemCard(
    item: MenuItemDto,
    onEditClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    onToggleAvailability: (Boolean) -> Unit = {}
) {
    val isUnavailable = item.isSoldOut || !item.isAvailable

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isUnavailable) SoldOutCardBg else Color.White
        ),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, WarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TahiniIvory),
                contentAlignment = Alignment.Center
            ) {
                val displayThumb = item.thumbnailUrl?.takeIf { it.isNotBlank() } ?: item.imageUrl
                DishImage(
                    imageUrl = displayThumb,
                    contentDescription = item.name,
                    modifier = Modifier.fillMaxSize()
                )
                if (isUnavailable) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SoldOutOverlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = SoldOutRed,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "SOLD OUT",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUnavailable) Tab5aTextSecondary else Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit item",
                            tint = Tab5aTextSecondary,
                            modifier = Modifier
                                .clickable(onClick = onEditClick)
                                .padding(horizontal = 4.dp)
                                .size(18.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete item",
                            tint = Tab5aTextSecondary,
                            modifier = Modifier
                                .clickable(onClick = onDeleteClick)
                                .padding(start = 4.dp)
                                .size(18.dp)
                        )
                    }
                }

                if (item.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.description,
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.allergens.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Contains: " + item.allergens.joinToString(", ") {
                            it.lowercase(Locale.US).replaceFirstChar { ch -> ch.uppercaseChar() }
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = HarissaRedDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (item.dailyBatchLimit != null) {
                    val remaining = (item.remainingDailyPortions ?: (item.dailyBatchLimit - item.portionsOrderedToday)).coerceAtLeast(0)
                    val batchReached = remaining == 0
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        color = if (batchReached) Color(0xFFFEE2E2) else Color(0xFFFEF3C7),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (batchReached) {
                                "Daily batch: Sold out (${item.portionsOrderedToday}/${item.dailyBatchLimit} ordered)"
                            } else {
                                "Daily batch: $remaining/${item.dailyBatchLimit} left (${item.portionsOrderedToday} ordered)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (batchReached) SoldOutRed else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val now = Instant.now()
                val endsAt = MenuOffers.parseEndsAt(item.offerEndsAt)
                val hasValidOfferPrice = item.offerPrice != null && item.offerPrice > 0.0 && item.offerPrice < item.price
                val isOfferExpired = hasValidOfferPrice && endsAt != null && !endsAt.isAfter(now)
                val isOfferActive = hasValidOfferPrice && !isOfferExpired
                val endsInText = if (isOfferActive) MenuOffers.endsInLabel(endsAt, now) else null

                if (isOfferActive || isOfferExpired) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Surface(
                            color = if (isOfferActive) HarissaRed else Color(0xFFE5E7EB),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isOfferActive) "OFFER" else "OFFER ENDED",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isOfferActive) Color.White else Tab5aTextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (endsInText != null) {
                            Text(
                                text = endsInText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HarissaRedDark
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val displayPrice = if (isOfferActive) item.offerPrice!! else item.price
                        Surface(
                            color = if (isUnavailable) Color(0xFFE5E7EB) else WarmPriceBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.0f EGP", displayPrice),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnavailable) Tab5aTextSecondary else HarissaRed,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (isOfferActive) {
                            Text(
                                text = String.format(Locale.US, "%.0f EGP", item.price),
                                fontSize = 12.sp,
                                color = Tab5aTextSecondary,
                                textDecoration = TextDecoration.LineThrough
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (!isUnavailable) "In Stock" else "Unavailable",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!isUnavailable) KitchenGreen else SoldOutRed
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(
                            checked = !isUnavailable,
                            onCheckedChange = onToggleAvailability,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = KitchenGreen,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFFD1D5DB),
                                uncheckedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.scale(0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                color = Tab5aOnError,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetry) {
                Text("Retry", color = Tab5aOnError, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyMenuCard(onAddDishClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "No dishes in your menu yet",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Tap + New Dish to add your first item, or pull down to reload.",
                fontSize = 13.sp,
                color = Tab5aTextSecondary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onAddDishClick,
                colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("+ New Dish", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun VendorMenuScreenPreview() {
    val sampleItems = listOf(
        MenuItemDto(
            id = 1L,
            name = "Authentic Egyptian Meat Tagine",
            description = "Savory earthenware braised beef with onions",
            price = 190.0,
            category = "Single Portions",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = 4,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "",
            updatedAt = ""
        ),
        MenuItemDto(
            id = 2L,
            name = "Family Weekend Feast",
            description = "Serves 5-6 • Kofta, Rice & Dips",
            price = 480.0,
            category = "Trays & Feasts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = 2,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "",
            updatedAt = ""
        ),
        MenuItemDto(
            id = 3L,
            name = "Spiced Liver & Peppers",
            description = "Family tray with baladi bread",
            price = 150.0,
            category = "Trays & Feasts",
            imageUrl = null,
            thumbnailUrl = null,
            maxQuantityPerOrder = 2,
            isSoldOut = true,
            isAvailable = false,
            version = 0L,
            createdAt = "",
            updatedAt = ""
        )
    )

    VendorMenuContent(
        uiState = VendorMenuUiState(items = sampleItems),
        kitchenName = "Mama's Kitchen",
        onRefresh = {},
        onRetry = {},
        onSelectCategory = {}
    )
}

// banner shown when vendor application is pending or rejected (menu-08)
@Composable
private fun VendorApprovalBannerCard(
    message: String,
    onRefreshClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Kitchen Approval Required",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF92400E)
            )
            Text(
                text = message,
                fontSize = 13.sp,
                color = Color(0xFF78350F)
            )
            TextButton(
                onClick = onRefreshClick,
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = "Check Approval Status",
                    color = HarissaRed,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun VendorMenuUnapprovedPreview() {
    VendorMenuContent(
        uiState = VendorMenuUiState(
            isVendorApproved = false,
            vendorApprovalMessage = "Your vendor application is pending approval"
        ),
        kitchenName = "Mama's Kitchen",
        onRefresh = {},
        onRetry = {},
        onSelectCategory = {}
    )
}
