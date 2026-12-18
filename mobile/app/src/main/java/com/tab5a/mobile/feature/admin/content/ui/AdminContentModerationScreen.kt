package com.tab5a.mobile.feature.admin.content.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.AdminMenuItemDto
import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.feature.admin.content.AdminContentModerationUiState
import com.tab5a.mobile.feature.admin.content.AdminContentModerationViewModel
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio
import java.util.Locale

@Composable
fun AdminContentModerationScreen(
    viewModel: AdminContentModerationViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var itemToRemove by remember { mutableStateOf<AdminMenuItemDto?>(null) }
    var removalReason by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.loadMenuItems() }
    BackHandler(enabled = state.selectedKitchenId != null) { viewModel.closeKitchen() }

    LaunchedEffect(state.menuActionMessage) {
        if (state.menuActionMessage != null) {
            itemToRemove = null
            removalReason = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        Text(
            text = "Content moderation",
            color = Tab5aTextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 3.dp)
        )
        Text(
            text = "Review live dishes and inspect kitchens across Tab5a.",
            color = Tab5aTextSecondary,
            fontSize = 13.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 3.dp)
        )
        TabRow(selectedTabIndex = selectedTab, containerColor = Color.White) {
            Tab(
                selected = selectedTab == 0,
                onClick = {
                    selectedTab = 0
                    if (state.menuItems.isEmpty() && !state.isLoadingMenu) viewModel.loadMenuItems()
                },
                text = { Text("Live Menus & Dishes") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = {
                    selectedTab = 1
                    if (state.kitchens.isEmpty() && !state.isLoadingKitchens) viewModel.loadKitchens()
                },
                text = { Text("Kitchens") }
            )
        }

        if (selectedTab == 0) {
            MenuItemsTab(
                state = state,
                viewModel = viewModel,
                onRemoveClick = {
                    itemToRemove = it
                    removalReason = ""
                },
                modifier = Modifier.weight(1f)
            )
        } else if (state.selectedKitchenId != null) {
            KitchenInspectionTab(
                state = state,
                onBack = viewModel::closeKitchen,
                onRetry = { state.selectedKitchenId?.let(viewModel::openKitchen) },
                modifier = Modifier.weight(1f)
            )
        } else {
            KitchensTab(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
        }
    }

    itemToRemove?.let { item ->
        AlertDialog(
            onDismissRequest = {
                if (state.removingMenuItemId != item.id) itemToRemove = null
            },
            title = { Text("Remove this dish?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("\"${item.name}\" will be removed from active menus. Add a reason for the kitchen.")
                    OutlinedTextField(
                        value = removalReason,
                        onValueChange = { removalReason = it.take(500) },
                        label = { Text("Removal reason") },
                        placeholder = { Text("Explain why this dish is being removed") },
                        supportingText = { Text("${removalReason.length}/500") },
                        minLines = 3,
                        maxLines = 5,
                        enabled = state.removingMenuItemId != item.id,
                        modifier = Modifier.fillMaxWidth()
                    )
                    state.menuErrorMessage?.let { message ->
                        Text(message, color = Tab5aOnError, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.removeMenuItem(item.id, removalReason)
                        itemToRemove = null
                    },
                    enabled = removalReason.isNotBlank() && state.removingMenuItemId != item.id,
                    colors = ButtonDefaults.buttonColors(containerColor = Tab5aOnError)
                ) {
                    if (state.removingMenuItemId == item.id) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Remove dish")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { itemToRemove = null },
                    enabled = state.removingMenuItemId != item.id
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MenuItemsTab(
    state: AdminContentModerationUiState,
    viewModel: AdminContentModerationViewModel,
    onRemoveClick: (AdminMenuItemDto) -> Unit,
    modifier: Modifier = Modifier
) {
    val menuErrorMessage = state.menuErrorMessage
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.menuSearchQuery,
                onValueChange = viewModel::onMenuSearchChange,
                label = { Text("Search dishes, kitchens, vendors") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.loadMenuItems() }),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.loadMenuItems() }) {
                Icon(Icons.Default.Search, contentDescription = "Search menu items", tint = PomegranateRuby)
            }
            IconButton(onClick = { viewModel.loadMenuItems() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh menu items", tint = PomegranateRuby)
            }
        }
        if (state.menuActionMessage != null) {
            FeedbackCard(state.menuActionMessage, isError = false, modifier = Modifier.padding(top = 8.dp))
        }
        menuErrorMessage?.takeIf { state.menuItems.isNotEmpty() }?.let { message ->
            FeedbackCard(message, isError = true, modifier = Modifier.padding(top = 8.dp))
        }
        when {
            state.isLoadingMenu && state.menuItems.isEmpty() -> LoadingState("Loading active dishes…", Modifier.weight(1f))
            menuErrorMessage != null && state.menuItems.isEmpty() -> ErrorState(
                message = menuErrorMessage,
                onRetry = { viewModel.loadMenuItems() },
                modifier = Modifier.weight(1f)
            )
            state.menuItems.isEmpty() -> EmptyState("No active dishes found.", Modifier.weight(1f))
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.menuItems, key = { it.id }) { item ->
                    AdminMenuItemCard(
                        item = item,
                        isRemoving = state.removingMenuItemId == item.id,
                        onRemove = { onRemoveClick(item) }
                    )
                }
                if (state.menuHasNext) {
                    item {
                        OutlinedButton(
                            onClick = { viewModel.loadMenuItems(loadNextPage = true) },
                            enabled = !state.isLoadingMoreMenu,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.isLoadingMoreMenu) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Load more dishes")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminMenuItemCard(
    item: AdminMenuItemDto,
    isRemoving: Boolean,
    onRemove: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (item.imageUrl != null) {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(
                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp)).background(Tab5aBackground),
                    contentAlignment = Alignment.Center
                ) { Text("No image", color = Tab5aTextSecondary, fontSize = 10.sp) }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    item.name,
                    color = Tab5aTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(item.description, color = Tab5aTextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${formatPrice(item.price)} · ${item.category}", color = PomegranateRuby, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text("Kitchen: ${item.kitchenName ?: "Not listed"}", color = Tab5aTextPrimary, fontSize = 12.sp)
                Text(
                    "Vendor: ${item.vendorName ?: "Vendor ${item.vendorId}"}${item.vendorEmail?.let { " · $it" } ?: ""}",
                    color = Tab5aTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = onRemove, enabled = !isRemoving, contentPadding = PaddingValues(horizontal = 0.dp)) {
                    if (isRemoving) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Tab5aOnError)
                    else Text("Remove dish", color = Tab5aOnError)
                }
            }
        }
    }
}

@Composable
private fun KitchensTab(
    state: AdminContentModerationUiState,
    viewModel: AdminContentModerationViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.kitchenSearchQuery,
                onValueChange = viewModel::onKitchenSearchChange,
                label = { Text("Search kitchens") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.loadKitchens() }),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { viewModel.loadKitchens() }) {
                Icon(Icons.Default.Search, contentDescription = "Search kitchens", tint = PomegranateRuby)
            }
        }
        when {
            state.isLoadingKitchens && state.kitchens.isEmpty() -> LoadingState("Loading kitchens…", Modifier.weight(1f))
            state.kitchenErrorMessage != null && state.kitchens.isEmpty() -> ErrorState(
                state.kitchenErrorMessage,
                onRetry = { viewModel.loadKitchens() },
                modifier = Modifier.weight(1f)
            )
            state.kitchens.isEmpty() -> EmptyState("No active kitchens are available.", Modifier.weight(1f))
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.kitchens, key = { it.id }) { kitchen ->
                    KitchenCard(kitchen = kitchen, onClick = { viewModel.openKitchen(kitchen.id) })
                }
                if (state.kitchenHasNext) {
                    item {
                        OutlinedButton(
                            onClick = { viewModel.loadKitchens(loadNextPage = true) },
                            enabled = !state.isLoadingMoreKitchens,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.isLoadingMoreKitchens) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Text("Load more kitchens")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KitchenCard(kitchen: PopularKitchenDto, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (kitchen.imageUrl != null) {
                AsyncImage(
                    model = kitchen.imageUrl,
                    contentDescription = kitchen.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))
                )
            } else {
                Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Tab5aBackground))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(kitchen.name, color = Tab5aTextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(kitchen.neighborhoodArea, color = Tab5aTextSecondary, fontSize = 12.sp)
                Text(kitchen.primaryCategory, color = PomegranateRuby, fontSize = 12.sp)
                Text("Open kitchen details and menu", color = ToastedPistachio, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun KitchenInspectionTab(
    state: AdminContentModerationUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        TextButton(onClick = onBack, modifier = Modifier.padding(start = 8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("All kitchens")
        }
        when {
            state.isLoadingKitchenDetail -> LoadingState("Loading kitchen details and menu…", Modifier.weight(1f))
            state.kitchenDetailErrorMessage != null -> ErrorState(
                state.kitchenDetailErrorMessage,
                onRetry = onRetry,
                modifier = Modifier.weight(1f)
            )
            state.selectedKitchen != null -> KitchenDetailsContent(
                kitchen = state.selectedKitchen,
                state = state,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KitchenDetailsContent(
    kitchen: KitchenDetailsDto,
    state: AdminContentModerationUiState,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            KitchenInfoCard(kitchen)
            Text(
                text = "Menu · ${state.selectedKitchenMenu?.sections?.sumOf { it.items.size } ?: 0} dishes",
                color = Tab5aTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }
        val vendorItemsById = state.selectedKitchenAdminItems.associateBy { it.id }
        val sections = state.selectedKitchenMenu?.sections.orEmpty()
        if (sections.isEmpty()) {
            item { EmptyState("This kitchen has no active dishes.", Modifier.fillMaxWidth().height(150.dp)) }
        } else {
            sections.forEach { section ->
                item(key = "section-${section.key}") {
                    Text(section.title, color = PomegranateRuby, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                items(section.items, key = { it.id }) { dish ->
                    KitchenMenuDishCard(dish = dish, adminDish = vendorItemsById[dish.id])
                }
            }
        }
    }
}

@Composable
private fun KitchenInfoCard(kitchen: KitchenDetailsDto) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(kitchen.name, color = Tab5aTextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Kitchen #${kitchen.id} · ${kitchen.neighborhoodArea}", color = Tab5aTextSecondary, fontSize = 12.sp)
            Text("${kitchen.primaryCategory} · ${kitchen.dishCount} active dishes", color = PomegranateRuby, fontSize = 12.sp)
            Text("Kitchen phone: ${kitchen.phoneNumber}", color = Tab5aTextSecondary, fontSize = 12.sp)
            kitchen.bio?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = Tab5aTextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

@Composable
private fun KitchenMenuDishCard(dish: CustomerMenuItemDto, adminDish: AdminMenuItemDto?) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (dish.imageUrl != null) {
                AsyncImage(
                    model = dish.imageUrl,
                    contentDescription = dish.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(dish.name, color = Tab5aTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(formatPrice(dish.price), color = PomegranateRuby, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Text(
                    adminDish?.let { owner ->
                        "Vendor: ${owner.vendorName ?: "Vendor ${owner.vendorId}"}${owner.vendorEmail?.let { " · $it" } ?: ""}"
                    } ?: "Vendor details unavailable",
                    color = Tab5aTextSecondary,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CircularProgressIndicator(color = PomegranateRuby)
            Text(message, color = Tab5aTextSecondary, fontSize = 13.sp)
        }
    }
}

@Composable
private fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(message, color = Tab5aTextSecondary, fontSize = 14.sp)
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(message, color = Tab5aOnError, fontSize = 13.sp)
        OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun FeedbackCard(message: String, isError: Boolean, modifier: Modifier = Modifier) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) Tab5aErrorContainer else PistachioWash
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            message,
            color = if (isError) Tab5aOnError else ToastedPistachio,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        )
    }
}

private fun formatPrice(price: Double): String = String.format(Locale.US, "EGP %.2f", price)
