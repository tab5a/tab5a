package com.tab5a.mobile.feature.kitchen.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.feature.discovery.KitchenAvailabilityLabels
import com.tab5a.mobile.feature.discovery.ui.GreyedOut
import com.tab5a.mobile.feature.discovery.ui.KitchenAvailabilityBadge
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.KitchenDetailsDto
import com.tab5a.mobile.core.network.KitchenMenuDto
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.feature.kitchen.CartSelection
import com.tab5a.mobile.feature.kitchen.CustomerLocationProvider
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.kitchen.MenuListLayout
import com.tab5a.mobile.ui.components.Tab5aStatusBadge
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import kotlinx.coroutines.launch
import java.util.Locale

private val RatingAmber = SaffronGold
private val SkeletonGrey = Tab5aFieldBackground

/**
 * Customer kitchen page (KIT-01 / TAB-180): profile header, stats, delivery chips and contact actions.
 * Layout follows the Stitch kitchen page; colours follow the app theme.
 */
@Composable
fun KitchenDetailsScreen(
    kitchenId: Long,
    viewModel: KitchenDetailsViewModel,
    onBack: () -> Unit,
    // CART-06: sends the chosen dish, options and quantity to the cart and calls onAdded once it is
    // there; until then (an error, or "Start a new cart?" still open) the dish page stays open
    onAddToCart: (selection: CartSelection, onAdded: () -> Unit) -> Unit = { _, onAdded -> onAdded() },
    // true while the cart is saving, so Add to cart can't be tapped twice
    isAddingToCart: Boolean = false,
    onComplaintClick: () -> Unit = {},
    reviewsViewModel: KitchenReviewsViewModel,
    // the customer shell shows its own shared top bar (TAB-185)
    showTopBar: Boolean = true,
    // Dual-role: true when the signed-in vendor is viewing their own kitchen storefront
    isOwnKitchen: Boolean = false,
    onManageKitchen: () -> Unit = {},
    onFollowStatusChanged: (ownerUserId: Long, status: String?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    // dish opened from the menu: full page when it has options, bottom sheet when not.
    // Only its id is saved, so it stays open after a rotation; the dish is looked up in the menu.
    var openItemId by rememberSaveable(kitchenId) { mutableStateOf<Long?>(null) }
    val addToCart: (CartSelection) -> Unit = { selection ->
        if (isOwnKitchen) {
            Toast.makeText(context, "You can't order from your own kitchen", Toast.LENGTH_SHORT).show()
        } else {
            onAddToCart(selection) {
                if (openItemId == selection.menuItemId) openItemId = null
            }
        }
    }
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState.followMessage) {
        uiState.followMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearFollowMessage()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        scope.launch {
            viewModel.updateLocation(kitchenId, CustomerLocationProvider.currentLocation(context))
        }
    }

    LaunchedEffect(kitchenId) {
        // load right away; the delivery quote is refreshed once the location is ready (up to 6 s)
        viewModel.open(kitchenId)
        when {
            CustomerLocationProvider.hasPermission(context) ->
                viewModel.updateLocation(kitchenId, CustomerLocationProvider.currentLocation(context))

            !CustomerLocationProvider.permissionPromptShown -> {
                CustomerLocationProvider.permissionPromptShown = true
                permissionLauncher.launch(CustomerLocationProvider.permissions)
            }
        }
    }

    // only use state that belongs to this kitchen; anything else (e.g. a previous kitchen's error) shows the skeleton
    val state = uiState.takeIf { it.kitchenId == kitchenId }
    val details = state?.details
    // ORD-01 (TAB-311): set while the kitchen isn't taking orders; Add to cart shows it instead
    val closedLabel = if (isOwnKitchen) "Your kitchen" else KitchenAvailabilityLabels.badge(details?.availability)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Tab5aBackground)
        ) {
            if (showTopBar) {
                KitchenTopBar(title = details?.name.orEmpty(), onBack = onBack)
            }

            when {
                state?.isNotFound == true -> KitchenNotFound(onBack = onBack)
                details != null -> KitchenProfileContent(
                    details = details,
                    menu = state.menu?.takeIf { it.kitchenId == kitchenId },
                    isMenuLoading = state.isMenuLoading,
                    menuErrorMessage = state.menuErrorMessage,
                    isOwnKitchen = isOwnKitchen,
                    isUpdatingFollow = state.isUpdatingFollow,
                    onManageKitchen = onManageKitchen,
                    onFollowClick = { viewModel.toggleFollow(onFollowStatusChanged) },
                    onRetryMenu = viewModel::retryMenu,
                    onComplaintClick = onComplaintClick,
                    reviewsViewModel = reviewsViewModel,
                    onMenuItemClick = { item -> if (!item.isSoldOut) openItemId = item.id }
                )
                state?.errorMessage != null -> KitchenLoadError(
                    message = state.errorMessage,
                    onRetry = viewModel::retry
                )
                else -> KitchenProfileSkeleton()
            }
        }

        val item = openItemId?.let { id ->
            state?.menu?.sections.orEmpty().flatMap { it.items }.firstOrNull { it.id == id }
        }
        if (item != null && item.hasOptions) {
            // drawn over the kitchen page so the menu keeps its scroll position
            BackHandler { openItemId = null }
            ItemOptionsPage(
                item = item,
                onClose = { openItemId = null },
                onAddToCart = addToCart,
                isAddingToCart = isAddingToCart,
                closedLabel = closedLabel,
                modifier = Modifier.fillMaxSize()
            )
        } else if (item != null) {
            ItemBottomSheet(
                item = item,
                onDismiss = { openItemId = null },
                onAddToCart = addToCart,
                isAddingToCart = isAddingToCart,
                closedLabel = closedLabel
            )
        }
    }
}

@Composable
private fun KitchenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Tab5aBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(shape = CircleShape, color = Tab5aFieldBackground, modifier = Modifier.size(40.dp)) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Tab5aTextPrimary
                )
            }
        }
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Tab5aTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KitchenProfileContent(
    details: KitchenDetailsDto,
    menu: KitchenMenuDto?,
    isMenuLoading: Boolean,
    menuErrorMessage: String?,
    isOwnKitchen: Boolean,
    isUpdatingFollow: Boolean,
    onManageKitchen: () -> Unit,
    onFollowClick: () -> Unit,
    onRetryMenu: () -> Unit,
    onComplaintClick: () -> Unit,
    reviewsViewModel: KitchenReviewsViewModel,
    onMenuItemClick: (CustomerMenuItemDto) -> Unit
) {
    val reviewState by reviewsViewModel.state.collectAsState()
    LaunchedEffect(details.id) { reviewsViewModel.load(details.id) }
    var selectedOrderId by remember(details.id, reviewState.eligibility?.eligibleOrderIds) {
        mutableStateOf(reviewState.eligibility?.eligibleOrderIds?.firstOrNull())
    }
    var orderMenuExpanded by remember { mutableStateOf(false) }
    var reviewRating by remember(details.id) { mutableIntStateOf(5) }
    var reviewText by remember(details.id) { mutableStateOf("") }
    var editingReviewId by remember(details.id) { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sections = menu?.sections.orEmpty()
    // list = profile, sticky tabs, then sections
    val layout = remember(sections) { MenuListLayout(sections, firstSectionIndex = 2) }
    var tabBarHeight by remember { mutableIntStateOf(0) }
    // offer countdowns (KIT-04) tick with this
    val now = rememberTickingNow()

    // the section under the tab bar is highlighted; at the very bottom the last one is
    val selectedSection by remember(layout) {
        derivedStateOf {
            if (sections.isEmpty()) return@derivedStateOf 0
            if (!listState.canScrollForward && listState.firstVisibleItemIndex > 0) return@derivedStateOf sections.lastIndex
            val underTabs = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                it.index >= layout.firstSectionIndex && it.offset + it.size > tabBarHeight
            }
            layout.sectionAt(underTabs?.index ?: 0)
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "profile") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AvatarAndStats(details)
                KitchenIdentity(details = details, isOwnKitchen = isOwnKitchen)
                InfoChips(details)
                ContactActions(
                    details = details,
                    isOwnKitchen = isOwnKitchen,
                    isUpdatingFollow = isUpdatingFollow,
                    onManageKitchen = onManageKitchen,
                    onFollowClick = onFollowClick
                )
                if (!isOwnKitchen) {
                    TextButton(
                        onClick = onComplaintClick,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = "Report a problem with this kitchen",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Tab5aTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        when {
            sections.isNotEmpty() -> menuSections(
                sections = sections,
                selectedSection = selectedSection,
                onTabClick = { index ->
                    scope.launch {
                        // land the section header just below the pinned tab bar
                        listState.animateScrollToItem(layout.headerIndices[index], -tabBarHeight)
                    }
                },
                onTabBarHeight = { tabBarHeight = it },
                onItemClick = onMenuItemClick,
                now = now
            )
            isMenuLoading -> item(key = "menu-loading") { MenuSkeleton() }
            menuErrorMessage != null -> item(key = "menu-error") {
                MenuMessage(message = menuErrorMessage, onRetry = onRetryMenu)
            }
            menu != null -> item(key = "menu-empty") { MenuMessage(message = "No items yet") }
        }
        item(key = "kitchen-reviews") {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Tab5aBorder)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Customer reviews", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary, fontSize = 17.sp)
                            val average = reviewState.summary?.averageRating ?: details.rating.toDouble()
                            val count = reviewState.summary?.reviewCount ?: details.ratingCount.toLong()
                            Text("★ ${"%.1f".format(Locale.US, average)} · $count reviews", color = Tab5aTextSecondary, fontSize = 13.sp)
                        }
                        IconButton(onClick = { reviewsViewModel.load(details.id) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh reviews", tint = HarissaRed)
                        }
                    }
                    if (reviewState.isLoading && reviewState.summary == null) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = HarissaRed, strokeWidth = 2.dp)
                    } else if (reviewState.error != null && reviewState.summary == null) {
                        Text(reviewState.error.orEmpty(), color = HarissaRed, fontSize = 12.sp)
                        OutlinedButton(onClick = { reviewsViewModel.load(details.id) }) { Text("Retry") }
                    } else {
                        val reviews = reviewState.summary?.reviews.orEmpty()
                        if (reviews.isEmpty()) Text("No reviews yet.", color = Tab5aTextSecondary, fontSize = 13.sp)
                        reviews.forEach { review ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(review.customerName, fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary, fontSize = 13.sp)
                                    Text("★ ${review.rating}", color = RatingAmber, fontWeight = FontWeight.Bold)
                                }
                                review.reviewText?.takeIf { it.isNotBlank() }?.let { Text(it, color = Tab5aTextSecondary, fontSize = 13.sp) }
                                if (review.isMine) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            editingReviewId = review.id
                                            reviewRating = review.rating
                                            reviewText = review.reviewText.orEmpty()
                                        }) { Text("Edit") }
                                        TextButton(onClick = { reviewsViewModel.delete(details.id, review.id) }) { Text("Delete", color = HarissaRed) }
                                    }
                                    if (editingReviewId == review.id) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            (1..5).forEach { rating ->
                                                FilterChip(selected = reviewRating == rating, onClick = { reviewRating = rating }, label = { Text("★ $rating") })
                                            }
                                        }
                                        OutlinedTextField(value = reviewText, onValueChange = { reviewText = it.take(1000) }, label = { Text("Your review (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = { reviewsViewModel.update(details.id, review.id, reviewRating, reviewText); editingReviewId = null }, enabled = !reviewState.isSaving) { Text("Save") }
                                            TextButton(onClick = { editingReviewId = null }) { Text("Cancel") }
                                        }
                                    }
                                }
                                HorizontalDivider(color = Tab5aBorder)
                            }
                        }
                        if (!isOwnKitchen) {
                            val eligibleOrders = reviewState.eligibility?.eligibleOrderIds.orEmpty()
                            if (eligibleOrders.isNotEmpty()) {
                                Text("Rate this kitchen", fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
                                Box {
                                    OutlinedButton(onClick = { orderMenuExpanded = true }) {
                                        Text("Order #${selectedOrderId ?: eligibleOrders.first()}")
                                    }
                                    DropdownMenu(expanded = orderMenuExpanded, onDismissRequest = { orderMenuExpanded = false }) {
                                        eligibleOrders.forEach { orderId ->
                                            DropdownMenuItem(text = { Text("Order #$orderId") }, onClick = { selectedOrderId = orderId; orderMenuExpanded = false })
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    (1..5).forEach { rating ->
                                        FilterChip(selected = reviewRating == rating, onClick = { reviewRating = rating }, label = { Text("★ $rating") })
                                    }
                                }
                                OutlinedTextField(value = reviewText, onValueChange = { reviewText = it.take(1000) }, label = { Text("Review (optional)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                                Button(
                                    onClick = { selectedOrderId?.let { reviewsViewModel.submit(details.id, it, reviewRating, reviewText) }; reviewText = "" },
                                    enabled = !reviewState.isSaving && selectedOrderId != null,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                                ) { Text(if (reviewState.isSaving) "Submitting…" else "Submit review") }
                            } else if (reviewState.eligibility != null && reviewState.eligibility?.ownReviews.isNullOrEmpty()) {
                                Text("A delivered order is required before you can review this kitchen.", color = Tab5aTextSecondary, fontSize = 12.sp)
                            }
                        }
                        reviewState.error?.let { Text(it, color = HarissaRed, fontSize = 12.sp) }
                        reviewState.message?.let { Text(it, color = Tab5aTextSecondary, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarAndStats(details: KitchenDetailsDto) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(SteamCream, HarissaRed)))
                .padding(3.dp)
                .clip(CircleShape)
                .background(Tab5aSurface)
                .padding(2.dp)
                .clip(CircleShape)
                .background(TahiniIvory),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = details.name.take(1).uppercase(Locale.getDefault()),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = HarissaRed
            )
            val resolvedImageUrl = remember(details.imageUrl) { MediaUrlResolver.resolve(details.imageUrl) }
            if (!resolvedImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = resolvedImageUrl,
                    contentDescription = details.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (KitchenAvailabilityLabels.isOpen(details.availability)) null else GreyedOut,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }

        Row(modifier = Modifier.weight(1f)) {
            StatColumn(
                value = KitchenFormatters.compactCount(details.dishCount),
                label = "Dishes",
                modifier = Modifier.weight(1f)
            )
            StatColumn(
                value = KitchenFormatters.compactCount(details.followerCount.toLong()),
                label = "Followers",
                modifier = Modifier.weight(1f)
            )
            StatColumn(
                value = KitchenFormatters.rating(details.rating),
                label = "(${KitchenFormatters.compactCount(details.ratingCount.toLong())})",
                leadingIcon = Icons.Default.Star,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatColumn(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = RatingAmber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(text = value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
        }
        Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextSecondary)
    }
}

@Composable
private fun KitchenIdentity(details: KitchenDetailsDto, isOwnKitchen: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = details.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Surface(color = SteamCream.copy(alpha = 0.6f), shape = RoundedCornerShape(50)) {
                Text(
                    text = CulinaryCategoryOption.fromApiValue(details.primaryCategory).title,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = PotBrown,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        val availabilityBadge = KitchenAvailabilityLabels.badge(details.availability)
        if (isOwnKitchen || availabilityBadge != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isOwnKitchen) {
                    Tab5aStatusBadge(
                        text = "Your Kitchen",
                        containerColor = RosewaterWash,
                        contentColor = HarissaRed
                    )
                }
                availabilityBadge?.let { KitchenAvailabilityBadge(text = it) }
            }
        }
        if (!details.bio.isNullOrBlank()) {
            Text(text = details.bio, fontSize = 14.sp, lineHeight = 20.sp, color = Tab5aTextSecondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InfoChips(details: KitchenDetailsDto) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        InfoChip(
            text = KitchenFormatters.areaChip(details.neighborhoodArea, details.delivery),
            icon = Icons.Default.LocationOn,
            containerColor = Tab5aFieldBackground,
            contentColor = Tab5aTextSecondary
        )
        InfoChip(
            text = KitchenFormatters.deliveryChip(details.delivery),
            icon = null,
            containerColor = if (details.delivery.outOfRange) Tab5aFieldBackground else TahiniIvory,
            contentColor = if (details.delivery.outOfRange) Tab5aTextSecondary else PotBrown
        )
    }
}

@Composable
private fun InfoChip(text: String, icon: ImageVector?, containerColor: Color, contentColor: Color) {
    Surface(color = containerColor, shape = RoundedCornerShape(50)) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, tint = HarissaRed, modifier = Modifier.size(15.dp))
            }
            Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = contentColor)
        }
    }
}

@Composable
private fun ContactActions(
    details: KitchenDetailsDto,
    isOwnKitchen: Boolean,
    isUpdatingFollow: Boolean,
    onManageKitchen: () -> Unit,
    onFollowClick: () -> Unit
) {
    if (isOwnKitchen) {
        Button(
            onClick = onManageKitchen,
            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed, contentColor = Color.White),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_storefront),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Manage in My Kitchen",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }

    val context = LocalContext.current
    val comingSoon = { Toast.makeText(context, "Coming soon", Toast.LENGTH_SHORT).show() }
    val followStatus = details.followStatusByMe
    val followStyle = when (followStatus) {
        "ACCEPTED" -> FollowButtonStyle("Following", Tab5aFieldBackground, Tab5aTextPrimary, Tab5aBorder)
        "PENDING" -> FollowButtonStyle("Requested", Tab5aFieldBackground, Tab5aTextSecondary, Tab5aBorder)
        else -> FollowButtonStyle("Follow", Color.Transparent, HarissaRed, HarissaRed)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${details.phoneNumber}"))
                try {
                    context.startActivity(intent)
                } catch (e: ActivityNotFoundException) {
                    Toast.makeText(context, "No phone app found", Toast.LENGTH_SHORT).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed, contentColor = Color.White),
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            Icon(imageVector = Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "Call to Order",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                softWrap = false
            )
        }

        OutlinedButton(
            onClick = onFollowClick,
            enabled = !isUpdatingFollow && details.ownerUserId != null,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, followStyle.border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = followStyle.container,
                contentColor = followStyle.content
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
        ) {
            if (isUpdatingFollow) {
                CircularProgressIndicator(
                    color = followStyle.content,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Icon(
                    imageVector = if (followStatus == "ACCEPTED" || followStatus == "PENDING") {
                        Icons.Default.Check
                    } else {
                        Icons.Default.Add
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = followStyle.label,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Surface(
            onClick = comingSoon,
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .size(48.dp)
                .border(1.dp, Tab5aBorder, CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.MailOutline,
                    contentDescription = "Message kitchen (coming soon)",
                    tint = Tab5aTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private data class FollowButtonStyle(
    val label: String,
    val container: Color,
    val content: Color,
    val border: Color
)

@Composable
private fun KitchenProfileSkeleton() {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(SkeletonGrey)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                SkeletonLine(widthFraction = 1f, height = 20)
                SkeletonLine(widthFraction = 0.7f, height = 12)
            }
        }
        SkeletonLine(widthFraction = 0.5f, height = 16)
        SkeletonLine(widthFraction = 0.9f, height = 14)
        SkeletonLine(widthFraction = 0.6f, height = 24)
        SkeletonLine(widthFraction = 1f, height = 48)
    }
}

@Composable
private fun SkeletonLine(widthFraction: Float, height: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SkeletonGrey)
    )
}

@Composable
private fun KitchenLoadError(message: String, onRetry: () -> Unit) {
    CenteredMessage(
        title = "Something went wrong",
        message = message,
        actionLabel = "Retry",
        actionIcon = Icons.Default.Refresh,
        onAction = onRetry
    )
}

@Composable
private fun KitchenNotFound(onBack: () -> Unit) {
    CenteredMessage(
        title = "Kitchen not found",
        message = "This kitchen isn't available anymore.",
        actionLabel = "Back to Home",
        actionIcon = null,
        onAction = onBack
    )
}

@Composable
private fun CenteredMessage(
    title: String,
    message: String,
    actionLabel: String,
    actionIcon: ImageVector?,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = HarissaRed, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = message, fontSize = 14.sp, color = Tab5aTextSecondary, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed, contentColor = Color.White),
            shape = RoundedCornerShape(50)
        ) {
            if (actionIcon != null) {
                Icon(imageVector = actionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(text = actionLabel, fontWeight = FontWeight.Bold)
        }
    }
}
