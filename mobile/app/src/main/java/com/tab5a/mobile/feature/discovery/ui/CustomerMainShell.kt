package com.tab5a.mobile.feature.discovery.ui

import com.tab5a.mobile.core.network.OrderStatuses
import androidx.activity.compose.BackHandler
import com.tab5a.mobile.feature.orders.CustomerOrdersViewModel
import com.tab5a.mobile.feature.orders.OrderTrackingViewModel
import com.tab5a.mobile.feature.orders.ui.CustomerOrdersScreen
import com.tab5a.mobile.feature.orders.ui.OrderTrackingScreen
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.cart.CartViewModel
import com.tab5a.mobile.feature.cart.ui.CartScreen
import com.tab5a.mobile.feature.cart.ui.SingleKitchenWarningDialog
import com.tab5a.mobile.feature.checkout.DeliveryDetailsScreen
import com.tab5a.mobile.feature.checkout.DeliveryDetailsViewModel
import com.tab5a.mobile.feature.checkout.PaymentMethodScreen
import com.tab5a.mobile.feature.checkout.PaymentMethodViewModel
import com.tab5a.mobile.feature.community.CommunityFeedScreen
import com.tab5a.mobile.feature.community.CommunityFeedViewModel
import com.tab5a.mobile.feature.community.CreatePostScreen
import com.tab5a.mobile.feature.community.PostDetailScreen
import com.tab5a.mobile.feature.community.QuotePostScreen
import com.tab5a.mobile.feature.community.components.PostShareSheet
import com.tab5a.mobile.feature.community.components.ShareSheetTarget
import com.tab5a.mobile.feature.community.components.toShareTarget
import com.tab5a.mobile.feature.community.toEditablePostResponse
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.ui.components.AnimatedTab5aLogo
import com.tab5a.mobile.ui.components.Tab5aSearchField
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.profile.FollowListViewModel
import com.tab5a.mobile.feature.profile.ProfileRoute
import com.tab5a.mobile.feature.profile.ProfileViewModel
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.profile.PublicProfileViewModel
import com.tab5a.mobile.feature.profile.ui.AvatarViewerDialog
import com.tab5a.mobile.feature.profile.ui.FollowListScreen
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.feature.support.VendorSupportViewModel
import com.tab5a.mobile.feature.support.ui.CustomerComplaintsScreen
import com.tab5a.mobile.feature.support.ui.VendorSupportScreen
import com.tab5a.mobile.feature.profile.ui.ProfileFlow
import com.tab5a.mobile.feature.profile.ui.PublicProfileScreen
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme

enum class MainShellTab {
    HOME,
    ORDERS,
    MY_KITCHEN,
    COMMUNITY,
    PROFILE,
    SUPPORT
}

/**
 * The tab to start on. [saved] is the tab the user was on before a full-screen form (add dish, new post, ...)
 * replaced this shell; without it a customer starts on Home and a vendor starts on My Kitchen.
 * A customer (or a vendor previewing Customer Mode) never lands on My Kitchen.
 */
internal fun bottomNavTabs(
    isVendor: Boolean,
    isCustomerPreview: Boolean = false
): List<MainShellTab> = if (isVendor && !isCustomerPreview) {
    listOf(MainShellTab.HOME, MainShellTab.MY_KITCHEN, MainShellTab.COMMUNITY, MainShellTab.PROFILE)
} else {
    listOf(MainShellTab.HOME, MainShellTab.ORDERS, MainShellTab.COMMUNITY, MainShellTab.PROFILE)
}

internal fun resolveStartTab(
    isVendor: Boolean,
    saved: MainShellTab?,
    isCustomerPreview: Boolean = false
): MainShellTab {
    val vendorShell = isVendor && !isCustomerPreview
    return when {
        saved == null -> if (vendorShell) MainShellTab.MY_KITCHEN else MainShellTab.HOME
        saved == MainShellTab.MY_KITCHEN && !vendorShell -> MainShellTab.HOME
        saved == MainShellTab.ORDERS && vendorShell -> MainShellTab.MY_KITCHEN
        else -> saved
    }
}

enum class CheckoutStep {
    NONE,
    CART,
    DELIVERY_DETAILS,
    PAYMENT_METHOD
}

data class PaymentReturnEvent(
    val success: Boolean,
    val orderId: Long?,
    val timestamp: Long = System.currentTimeMillis()
)

/** ORD-06 (TAB-329): an order notification was tapped. */
data class OrderPushOpenEvent(
    val orderId: Long?,
    val isNewOrderForVendor: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

/** Deep link `tab5a://community/posts/{postId}` received by MainActivity. */
data class PostDeepLinkEvent(
    val postId: Long,
    val timestamp: Long = System.currentTimeMillis()
)

private sealed interface CommunityOverlay {
    data class PostDetail(val postId: Long, val focusComposer: Boolean = false) : CommunityOverlay
    data class PublicProfile(val userId: Long) : CommunityOverlay
    data class FollowList(val route: ProfileRoute.FollowList) : CommunityOverlay
    data object Support : CommunityOverlay
}

private data class AvatarLightboxTarget(
    val displayName: String,
    val imageUrl: String?,
    val userId: Long
)

/**
 * Unified 4-tab bottom navigation shell shared by CUSTOMER and VENDOR accounts:
 * - Customer (or Vendor in Customer Mode): Home, Orders, Community, Profile (plus Cart & Checkout).
 * - Vendor: Home (browse & order from other kitchens), My Kitchen, Community, Profile.
 */
@Composable
fun CustomerMainShell(
    authViewModel: AuthViewModel,
    onboardingViewModel: VendorOnboardingViewModel,
    customerHomeViewModel: CustomerHomeViewModel,
    kitchenDetailsViewModel: KitchenDetailsViewModel,
    cartViewModel: CartViewModel,
    profileViewModel: ProfileViewModel,
    communityFeedViewModel: CommunityFeedViewModel,
    customerComplaintsViewModel: CustomerComplaintsViewModel,
    kitchenReviewsViewModel: KitchenReviewsViewModel,
    vendorSupportViewModel: VendorSupportViewModel,
    onOpenCreatePost: () -> Unit,
    isVendor: Boolean = false,
    cartItemCount: Int = 0,
    paymentReturnEvent: PaymentReturnEvent? = null,
    onPaymentReturnConsumed: () -> Unit = {},
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onLogout: () -> Unit,
    vendorKitchenContent: @Composable (
        openSettings: Boolean,
        onOpenSettingsChange: (Boolean) -> Unit,
        onOpenCommunity: () -> Unit
    ) -> Unit = { _, _, _ -> },
    // ORD-02 (TAB-314): the vendor's live order queue, their first tab
    vendorOrdersContent: @Composable () -> Unit = {},
    // ORD-05 (TAB-324 / TAB-325): the customer's orders and tracking
    customerOrdersViewModel: CustomerOrdersViewModel? = null,
    orderTrackingViewModel: OrderTrackingViewModel? = null,
    // ORD-06 (TAB-329): a tapped order notification
    orderPushOpenEvent: OrderPushOpenEvent? = null,
    onOrderPushOpenConsumed: () -> Unit = {},
    postDeepLinkEvent: PostDeepLinkEvent? = null,
    onPostDeepLinkConsumed: () -> Unit = {},
    // The caller keeps the tab while a full-screen form replaces this shell, so closing it returns to the same tab
    initialTab: MainShellTab? = null,
    onTabChange: (MainShellTab) -> Unit = {},
    // Customer Mode for vendor accounts (switches bottom nav to Customer 4-tab layout to track personal orders)
    isCustomerPreviewMode: Boolean = false,
    onEnterCustomerMode: () -> Unit = {},
    onExitCustomerPreviewMode: () -> Unit = {},
    ownedKitchenId: Long? = null,
    onVendorOrderPushOpen: () -> Unit = {}
) {
    val showVendorShell = isVendor && !isCustomerPreviewMode
    var selectedTab by rememberSaveable {
        mutableStateOf(resolveStartTab(isVendor, initialTab, isCustomerPreviewMode))
    }
    LaunchedEffect(selectedTab) { onTabChange(selectedTab) }
    var openVendorSettings by rememberSaveable { mutableStateOf(false) }
    var showProfileSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var isProfileSubRouteOpen by rememberSaveable { mutableStateOf(false) }
    // Kitchen page opened from Home (KIT-01); null shows the Home list.
    var openKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
    var complaintKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Order tracking opened from the Orders tab or after placing an order (ORD-05); null shows the list.
    var openOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Checkout flow state
    var checkoutStep by remember { mutableStateOf(CheckoutStep.NONE) }
    var checkoutCart by remember { mutableStateOf<CartDto?>(null) }
    var deliveryDetailsResponse by remember { mutableStateOf<DeliveryDetailsResponseDto?>(null) }
    var pendingDigitalOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isAwaitingBrowserReturn by rememberSaveable { mutableStateOf(false) }
    var previousIsVendor by remember { mutableStateOf<Boolean?>(null) }

    val deliveryDetailsViewModel = remember { DeliveryDetailsViewModel() }
    val paymentMethodViewModel = remember { PaymentMethodViewModel() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val authUiState by authViewModel.uiState.collectAsState()
    val profileUiState by profileViewModel.uiState.collectAsState()
    val communityUiState by communityFeedViewModel.uiState.collectAsState()
    val resolvedOwnedKitchenId = ownedKitchenId ?: profileUiState.profile?.ownedKitchen?.id
    val currentUserId = profileUiState.profile?.id?.takeIf { it > 0L }

    var overlayStack by remember { mutableStateOf<List<CommunityOverlay>>(emptyList()) }
    var shareSheetTarget by remember { mutableStateOf<ShareSheetTarget?>(null) }
    var quotePostTarget by remember { mutableStateOf<ShareSheetTarget?>(null) }
    var editingPostTarget by remember { mutableStateOf<PostResponse?>(null) }
    var postToDeleteId by remember { mutableStateOf<Long?>(null) }
    var avatarLightboxTarget by remember { mutableStateOf<AvatarLightboxTarget?>(null) }

    val openPostOverlay: (Long, Boolean) -> Unit = { postId, focusComposer ->
        overlayStack = overlayStack + CommunityOverlay.PostDetail(postId, focusComposer)
    }
    val openUserProfileOverlay: (Long) -> Unit = { userId ->
        if (currentUserId != null && userId == currentUserId) {
            overlayStack = emptyList()
            openKitchenId = null
            complaintKitchenId = null
            selectedTab = MainShellTab.PROFILE
        } else {
            overlayStack = overlayStack + CommunityOverlay.PublicProfile(userId)
        }
    }
    val openKitchenFromAnywhere: (Long) -> Unit = { kitchenId ->
        overlayStack = emptyList()
        complaintKitchenId = null
        openKitchenId = kitchenId
        selectedTab = MainShellTab.HOME
    }

    LaunchedEffect(postDeepLinkEvent?.timestamp) {
        val event = postDeepLinkEvent ?: return@LaunchedEffect
        onPostDeepLinkConsumed()
        checkoutStep = CheckoutStep.NONE
        openKitchenId = null
        complaintKitchenId = null
        overlayStack = overlayStack + CommunityOverlay.PostDetail(event.postId, focusComposer = false)
    }

    // Surface bookmark/repost toast & error feedback when triggered outside the Community tab (e.g. Profile/PostDetail)
    val communityScreenVisible = selectedTab == MainShellTab.COMMUNITY &&
        overlayStack.isEmpty() &&
        quotePostTarget == null &&
        editingPostTarget == null
    LaunchedEffect(communityUiState.toastMessage, communityScreenVisible) {
        if (!communityScreenVisible) {
            communityUiState.toastMessage?.let { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                communityFeedViewModel.clearToast()
            }
        }
    }
    LaunchedEffect(communityUiState.errorMessage, communityScreenVisible) {
        if (!communityScreenVisible) {
            communityUiState.errorMessage?.let { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                communityFeedViewModel.clearError()
            }
        }
    }

    val navigateToPlacedOrder: (Long?, Boolean) -> Unit = { placedOrderId, resetCart ->
        checkoutStep = CheckoutStep.NONE
        checkoutCart = null
        deliveryDetailsResponse = null
        if (isVendor && !isCustomerPreviewMode) {
            onEnterCustomerMode()
        }
        selectedTab = MainShellTab.ORDERS
        openOrderId = placedOrderId
        openKitchenId = null
        complaintKitchenId = null
        if (resetCart) {
            cartViewModel.reset()
        }
        cartViewModel.loadCart()
    }

    LaunchedEffect(isVendor, isCustomerPreviewMode) {
        val vendorShell = isVendor && !isCustomerPreviewMode
        if (!vendorShell && selectedTab == MainShellTab.MY_KITCHEN) {
            selectedTab = MainShellTab.HOME
        }
        if (vendorShell && selectedTab == MainShellTab.ORDERS) {
            selectedTab = MainShellTab.MY_KITCHEN
        }
        val prev = previousIsVendor
        previousIsVendor = isVendor
        if (prev != null && prev != isVendor) {
            profileViewModel.loadProfileAndActiveSegment(isRefresh = false)
        }
    }

    // ORD-06 (TAB-329): a tapped notification opens My Kitchen for incoming vendor NEW_ORDER pushes,
    // or Orders tracking (entering Customer Mode for vendors) for personal buyer order updates.
    // Only allowed outside checkout, so a half-filled checkout isn't thrown away.
    LaunchedEffect(orderPushOpenEvent?.timestamp) {
        val event = orderPushOpenEvent ?: return@LaunchedEffect
        onOrderPushOpenConsumed()
        if (checkoutStep != CheckoutStep.NONE) return@LaunchedEffect
        openKitchenId = null
        if (isVendor && event.isNewOrderForVendor) {
            if (isCustomerPreviewMode) onExitCustomerPreviewMode()
            selectedTab = MainShellTab.MY_KITCHEN
            onVendorOrderPushOpen()
        } else {
            if (isVendor && !isCustomerPreviewMode) onEnterCustomerMode()
            selectedTab = MainShellTab.ORDERS
            if (event.orderId != null) openOrderId = event.orderId
        }
    }

    // Handle direct deep-link return from Paymob (tab5a://payment-return?success=...&orderId=...)
    LaunchedEffect(paymentReturnEvent?.timestamp) {
        val event = paymentReturnEvent ?: return@LaunchedEffect
        onPaymentReturnConsumed()
        isAwaitingBrowserReturn = false
        pendingDigitalOrderId = null
        if (event.success) {
            navigateToPlacedOrder(event.orderId, true)
            Toast.makeText(
                context,
                "Payment confirmed! Your order is on its way.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                context,
                "Payment was not completed. You can retry or choose another method.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Single check on ON_RESUME in case user manually switched back after paying in browser
    DisposableEffect(isVendor, isCustomerPreviewMode, pendingDigitalOrderId, isAwaitingBrowserReturn, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cartViewModel.loadCart()
                val digitalOrderId = pendingDigitalOrderId
                if (digitalOrderId != null && isAwaitingBrowserReturn) {
                    paymentMethodViewModel.checkOrderStatusOnce(digitalOrderId) { status, _ ->
                        if (OrderStatuses.isPlaced(status)) {
                            isAwaitingBrowserReturn = false
                            pendingDigitalOrderId = null
                            navigateToPlacedOrder(digitalOrderId, true)
                            Toast.makeText(
                                context,
                                "Payment confirmed! Your order is on its way.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val cartState by cartViewModel.uiState.collectAsState()
    val effectiveCartItemCount = cartState.cart.itemCount

    // CART-06: a dish from another kitchen asks before replacing the cart
    cartState.pendingReplacement?.let { pending ->
        SingleKitchenWarningDialog(
            currentKitchenName = pending.currentKitchenName,
            isMutating = cartState.isMutating,
            onConfirmReplace = cartViewModel::confirmReplaceKitchenCart,
            onDismiss = cartViewModel::dismissReplaceKitchenModal
        )
    }
    // add-to-cart errors (e.g. the per-order limit) as a short message; the dish page stays open
    LaunchedEffect(cartState.batchLimitError) {
        cartState.batchLimitError?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            cartViewModel.clearBatchLimitError()
        }
    }

    if (!isAwaitingBrowserReturn) {
        pendingDigitalOrderId?.let { digitalOrderId ->
            var instaPayHandle by remember(digitalOrderId) { mutableStateOf("") }
            var isAuthorizing by remember(digitalOrderId) { mutableStateOf(false) }

            AlertDialog(
                onDismissRequest = { if (!isAuthorizing) pendingDigitalOrderId = null },
                title = { Text("InstaPay Transfer", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = deliveryDetailsResponse?.let {
                                String.format(
                                    java.util.Locale.US,
                                    "Send %.2f EGP to Tab5a (tab5a@instapay) to complete your order.",
                                    it.total
                                )
                            } ?: "Send payment to Tab5a (tab5a@instapay) to complete your order."
                        )
                        OutlinedTextField(
                            value = instaPayHandle,
                            onValueChange = { instaPayHandle = it },
                            label = { Text("Your InstaPay Address or Mobile") },
                            placeholder = { Text("name@instapay or 010xxxxxxxx") },
                            singleLine = true,
                            enabled = !isAuthorizing,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = instaPayHandle.isNotBlank() && !isAuthorizing,
                        onClick = {
                            isAuthorizing = true
                            paymentMethodViewModel.processSimulatedPayment(digitalOrderId, "SUCCESS") { success, msg ->
                                isAuthorizing = false
                                pendingDigitalOrderId = null
                                if (success) {
                                    navigateToPlacedOrder(digitalOrderId, true)
                                    Toast.makeText(context, "Payment confirmed! Your order is on its way.", Toast.LENGTH_LONG).show()
                                } else {
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                    ) {
                        if (isAuthorizing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Verifying...")
                        } else {
                            Text("Authorize & Pay")
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isAuthorizing,
                        onClick = { pendingDigitalOrderId = null }
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }
    }

    val navTabs = remember(isVendor, isCustomerPreviewMode) {
        bottomNavTabs(isVendor = isVendor, isCustomerPreview = isCustomerPreviewMode)
    }

    Tab5aTheme {
        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Tab5aBackground,
            topBar = {
                val hideTopBar = (checkoutStep == CheckoutStep.NONE && selectedTab == MainShellTab.MY_KITCHEN) ||
                    (checkoutStep == CheckoutStep.NONE && selectedTab == MainShellTab.HOME && complaintKitchenId != null) ||
                    (checkoutStep == CheckoutStep.NONE && showVendorShell && selectedTab == MainShellTab.ORDERS) ||
                    (checkoutStep == CheckoutStep.NONE && !showVendorShell && selectedTab == MainShellTab.ORDERS && openOrderId != null) ||
                    (checkoutStep == CheckoutStep.NONE && selectedTab == MainShellTab.PROFILE && isProfileSubRouteOpen)
                Column {
                    if (isVendor && isCustomerPreviewMode) {
                        CustomerPreviewModeBanner(
                            onBackToVendor = {
                                onExitCustomerPreviewMode()
                                selectedTab = MainShellTab.MY_KITCHEN
                            }
                        )
                    }
                    if (!hideTopBar) {
                        CustomerShellTopBar(
                        selectedTab = selectedTab,
                        openKitchenId = openKitchenId,
                        checkoutStep = checkoutStep,
                        kitchenDetailsViewModel = kitchenDetailsViewModel,
                        customerHomeViewModel = customerHomeViewModel,
                        profileLocation = profileUiState.profile?.location.orEmpty(),
                        cartItemCount = effectiveCartItemCount,
                        onOpenCartClick = { checkoutStep = CheckoutStep.CART },
                        onLocationClick = {
                            Toast.makeText(context, "Delivery location picker is coming soon.", Toast.LENGTH_SHORT).show()
                        },
                        onNotificationsClick = {
                            Toast.makeText(context, "Notifications are coming soon.", Toast.LENGTH_SHORT).show()
                        },
                        onBack = {
                            if (checkoutStep != CheckoutStep.NONE) {
                                checkoutStep = CheckoutStep.NONE
                                checkoutCart = null
                                deliveryDetailsResponse = null
                            } else if (complaintKitchenId != null) {
                                complaintKitchenId = null
                            } else {
                                openKitchenId = null
                            }
                        }
                        )
                    }
                }
            },
            bottomBar = {
                if (checkoutStep == CheckoutStep.NONE) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
                    NavigationBar(containerColor = Tab5aSurface, tonalElevation = 0.dp) {
                    val itemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = HarissaRed,
                        selectedTextColor = HarissaRed,
                        indicatorColor = RosewaterWash,
                        unselectedIconColor = Tab5aTextSecondary,
                        unselectedTextColor = Tab5aTextSecondary
                    )
                    navTabs.forEach { tab ->
                        val isSelected = selectedTab == tab && checkoutStep == CheckoutStep.NONE
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                if (checkoutStep != CheckoutStep.NONE) {
                                    checkoutStep = CheckoutStep.NONE
                                    checkoutCart = null
                                    deliveryDetailsResponse = null
                                }
                                if (tab != MainShellTab.HOME || selectedTab == MainShellTab.HOME) {
                                    complaintKitchenId = null
                                }
                                if (tab == MainShellTab.HOME && selectedTab == MainShellTab.HOME) {
                                    openKitchenId = null
                                }
                                selectedTab = tab
                            },
                            icon = {
                                when (tab) {
                                    MainShellTab.HOME -> Icon(
                                        painter = painterResource(id = R.drawable.ic_soup_kitchen),
                                        contentDescription = "Home",
                                        modifier = Modifier.size(23.dp)
                                    )
                                    MainShellTab.ORDERS -> Icon(
                                        painter = painterResource(id = R.drawable.ic_receipt_long),
                                        contentDescription = "Orders",
                                        modifier = Modifier.size(23.dp)
                                    )
                                    MainShellTab.MY_KITCHEN -> Icon(
                                        painter = painterResource(id = R.drawable.ic_storefront),
                                        contentDescription = "My Kitchen",
                                        modifier = Modifier.size(23.dp)
                                    )
                                    MainShellTab.COMMUNITY -> Icon(
                                        painter = painterResource(id = R.drawable.ic_groups),
                                        contentDescription = "Community",
                                        modifier = Modifier.size(23.dp)
                                    )
                                    MainShellTab.SUPPORT -> Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Support",
                                        modifier = Modifier.size(23.dp)
                                    )
                                    MainShellTab.PROFILE -> Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Profile",
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = when (tab) {
                                        MainShellTab.HOME -> "Home"
                                        MainShellTab.ORDERS -> "Orders"
                                        MainShellTab.MY_KITCHEN -> "My Kitchen"
                                        MainShellTab.COMMUNITY -> "Community"
                                        MainShellTab.SUPPORT -> "Support"
                                        MainShellTab.PROFILE -> "Profile"
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            },
                            colors = itemColors
                        )
                    }
                    }
                }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedContent(
                    targetState = checkoutStep,
                    transitionSpec = {
                        val forward = targetState.ordinal > initialState.ordinal
                        if (forward) {
                            (slideInHorizontally(animationSpec = tween(260)) { it / 3 } + fadeIn(tween(260))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeOut(tween(200)))
                        } else {
                            (slideInHorizontally(animationSpec = tween(260)) { -it / 3 } + fadeIn(tween(260))) togetherWith
                                (slideOutHorizontally(animationSpec = tween(260)) { it / 3 } + fadeOut(tween(200)))
                        }
                    },
                    label = "CheckoutStepTransition"
                ) { step ->
                    when (step) {
                        // Cart screen
                        CheckoutStep.CART -> {
                        CartScreen(
                            viewModel = cartViewModel,
                            onBackClick = { checkoutStep = CheckoutStep.NONE },
                            onAddItemsClick = { checkoutStep = CheckoutStep.NONE },
                            onBrowseKitchensClick = { checkoutStep = CheckoutStep.NONE },
                            onProceedToCheckout = { cart ->
                                checkoutCart = cart
                                checkoutStep = CheckoutStep.DELIVERY_DETAILS
                            }
                        )
                    }
                    // Checkout flow: Delivery Details
                    CheckoutStep.DELIVERY_DETAILS -> {
                        checkoutCart?.let { cart ->
                            DeliveryDetailsScreen(
                                viewModel = deliveryDetailsViewModel,
                                onBackClick = { checkoutStep = CheckoutStep.CART },
                                onDeliveryDetailsSubmitted = { response ->
                                    deliveryDetailsResponse = response
                                    checkoutStep = CheckoutStep.PAYMENT_METHOD
                                },
                                onBackToCart = {
                                    checkoutStep = CheckoutStep.CART
                                    cartViewModel.loadCart()
                                }
                            )
                        }
                    }
                    // Checkout flow: Payment Method
                    CheckoutStep.PAYMENT_METHOD -> {
                        if (isAwaitingBrowserReturn && pendingDigitalOrderId != null) {
                            val awaitingOrderId = pendingDigitalOrderId!!
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CircularProgressIndicator(color = HarissaRed)
                                    Text(
                                        text = "Waiting for Payment Confirmation",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Tab5aTextPrimary
                                    )
                                    Text(
                                        text = "Complete your payment in the browser. You will be taken to the home screen automatically once Paymob confirms it.",
                                        fontSize = 13.sp,
                                        color = Tab5aTextSecondary
                                    )
                                    Button(
                                        onClick = {
                                            paymentMethodViewModel.checkOrderStatusOnce(awaitingOrderId) { status, _ ->
                                                if (OrderStatuses.isPlaced(status)) {
                                                    isAwaitingBrowserReturn = false
                                                    pendingDigitalOrderId = null
                                                    navigateToPlacedOrder(awaitingOrderId, true)
                                                    Toast.makeText(
                                                        context,
                                                        "Payment confirmed! Your order is on its way.",
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Still awaiting confirmation from Paymob.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                                    ) {
                                        Text("Check Payment Status")
                                    }
                                    TextButton(
                                        onClick = {
                                            isAwaitingBrowserReturn = false
                                            pendingDigitalOrderId = null
                                        }
                                    ) {
                                        Text("Choose Another Method", color = Tab5aTextSecondary)
                                    }
                                }
                            }
                        } else {
                            deliveryDetailsResponse?.let { response ->
                                PaymentMethodScreen(
                                    viewModel = paymentMethodViewModel,
                                    deliverySummary = response,
                                    onBackClick = { checkoutStep = CheckoutStep.DELIVERY_DETAILS },
                                    onBackToCart = {
                                        checkoutStep = CheckoutStep.CART
                                        cartViewModel.loadCart()
                                    },
                                    onChangeAddress = { checkoutStep = CheckoutStep.DELIVERY_DETAILS },
                                    onPaymentConfirmed = { paymentResponse ->
                                        val url = paymentResponse.redirectUrl
                                        if (!url.isNullOrBlank()) {
                                            pendingDigitalOrderId = paymentResponse.orderId
                                            if (url.startsWith("http", ignoreCase = true)) {
                                                isAwaitingBrowserReturn = true
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                            } else {
                                                isAwaitingBrowserReturn = false
                                            }
                                        } else {
                                            navigateToPlacedOrder(paymentResponse.orderId, false)
                                            Toast.makeText(
                                                context,
                                                "Order confirmed! Pay cash on delivery.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    }
                                )
                            }
                        }
                    }
                    // Normal navigation
                    CheckoutStep.NONE -> {
                        when (selectedTab) {
                            MainShellTab.HOME -> {
                                AnimatedContent(
                                    targetState = openKitchenId,
                                    transitionSpec = {
                                        val opening = targetState != null
                                        if (opening) {
                                            (slideInHorizontally(tween(260)) { it / 4 } +
                                                scaleIn(tween(260), initialScale = 0.96f) +
                                                fadeIn(tween(260))) togetherWith
                                                (slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(200)))
                                        } else {
                                            (slideInHorizontally(tween(240)) { -it / 6 } + fadeIn(tween(240))) togetherWith
                                                (slideOutHorizontally(tween(240)) { it / 4 } +
                                                    scaleOut(tween(240), targetScale = 0.96f) +
                                                    fadeOut(tween(200)))
                                        }
                                    },
                                    label = "KitchenNavigationTransition"
                                ) { kitchenId ->
                                    val activeComplaintKitchenId = complaintKitchenId
                                    if (activeComplaintKitchenId != null) {
                                        val complaintKitchenName = kitchenDetailsViewModel.uiState.collectAsState().value
                                            .takeIf { it.kitchenId == activeComplaintKitchenId }?.details?.name
                                            ?.takeIf { it.isNotBlank() } ?: "Kitchen"
                                        BackHandler { complaintKitchenId = null }
                                        CustomerComplaintsScreen(
                                            kitchenId = activeComplaintKitchenId,
                                            kitchenName = complaintKitchenName,
                                            viewModel = customerComplaintsViewModel,
                                            onBack = { complaintKitchenId = null }
                                        )
                                    } else if (kitchenId != null) {
                                        val isOwnKitchen = resolvedOwnedKitchenId != null && kitchenId == resolvedOwnedKitchenId
                                        BackHandler { openKitchenId = null }
                                        KitchenDetailsScreen(
                                            kitchenId = kitchenId,
                                            viewModel = kitchenDetailsViewModel,
                                            onBack = { openKitchenId = null },
                                            onAddToCart = { selection, onAdded ->
                                                if (isOwnKitchen) {
                                                    Toast.makeText(
                                                        context,
                                                        "You can't order from your own kitchen",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    cartViewModel.addItem(
                                                        menuItemId = selection.menuItemId,
                                                        quantity = selection.quantity,
                                                        optionIds = selection.optionIds,
                                                        onAdded = {
                                                            onAdded()
                                                            Toast.makeText(context, "Added to cart", Toast.LENGTH_SHORT).show()
                                                        }
                                                    )
                                                }
                                            },
                                            isAddingToCart = !isOwnKitchen && cartState.isMutating,
                                            onComplaintClick = { if (!isOwnKitchen) complaintKitchenId = kitchenId },
                                            reviewsViewModel = kitchenReviewsViewModel,
                                            showTopBar = false,
                                            isOwnKitchen = isOwnKitchen,
                                            onManageKitchen = {
                                                openKitchenId = null
                                                complaintKitchenId = null
                                                if (isCustomerPreviewMode) onExitCustomerPreviewMode()
                                                selectedTab = MainShellTab.MY_KITCHEN
                                            },
                                            onFollowStatusChanged = { ownerId, status ->
                                                communityFeedViewModel.syncFollowStatus(ownerId, status)
                                                profileViewModel.refreshProfileSilently()
                                                customerHomeViewModel.loadPopularKitchens(isRefresh = true)
                                            }
                                        )
                                    } else {
                                        CustomerHomeScreen(
                                            viewModel = customerHomeViewModel,
                                            onKitchenClick = { kitchen -> openKitchenId = kitchen.id }
                                        )
                                    }
                                }
                            }

                            MainShellTab.ORDERS -> {
                                val trackedOrderId = openOrderId
                                when {
                                    showVendorShell -> vendorOrdersContent()
                                    customerOrdersViewModel == null || orderTrackingViewModel == null -> OrdersPlaceholderScreen()
                                    trackedOrderId != null -> {
                                        val closeTracking = {
                                            openOrderId = null
                                            orderTrackingViewModel.close()
                                            customerOrdersViewModel.refresh()
                                        }
                                        BackHandler { closeTracking() }
                                        OrderTrackingScreen(
                                            viewModel = orderTrackingViewModel,
                                            orderId = trackedOrderId,
                                            onBack = closeTracking
                                        )
                                    }
                                    else -> CustomerOrdersScreen(
                                        viewModel = customerOrdersViewModel,
                                        onOpenOrder = { openOrderId = it }
                                    )
                                }
                            }

                            MainShellTab.MY_KITCHEN -> {
                                vendorKitchenContent(
                                    openVendorSettings,
                                    { openVendorSettings = it },
                                    { selectedTab = MainShellTab.COMMUNITY }
                                )
                            }

                            MainShellTab.COMMUNITY -> {
                                CommunityFeedScreen(
                                    viewModel = communityFeedViewModel,
                                    onNewPostClick = onOpenCreatePost,
                                    currentUserId = currentUserId,
                                    onOpenKitchen = openKitchenFromAnywhere,
                                    onOpenPost = openPostOverlay,
                                    onOpenUserProfile = openUserProfileOverlay,
                                    onOpenAvatar = { name, url, uid ->
                                        avatarLightboxTarget = AvatarLightboxTarget(name, url, uid)
                                    },
                                    onOpenShareSheet = { target -> shareSheetTarget = target },
                                    onEditPost = { post -> editingPostTarget = post },
                                    onDeletePost = { postId -> postToDeleteId = postId },
                                    onFollowStatusChanged = { authorId, status ->
                                        kitchenDetailsViewModel.syncFollowStatus(authorId, status)
                                        profileViewModel.refreshProfileSilently()
                                    }
                                )
                            }

                            MainShellTab.SUPPORT -> {
                                VendorSupportScreen(viewModel = vendorSupportViewModel)
                            }

                            MainShellTab.PROFILE -> {
                                val fallbackName = authUiState.userName.ifBlank {
                                    authUiState.userEmail.substringBefore("@").ifBlank { "Tab5a Foodie" }
                                }
                                ProfileFlow(
                                    profileViewModel = profileViewModel,
                                    isVendor = isVendor,
                                    fallbackName = fallbackName,
                                    authWarningMessage = authUiState.warningMessage,
                                    onboardingViewModel = if (isVendor) null else onboardingViewModel,
                                    showSettingsSheet = showProfileSettingsSheet,
                                    onOpenSettingsSheet = { showProfileSettingsSheet = true },
                                    onDismissSettingsSheet = { showProfileSettingsSheet = false },
                                    onBecomeVendorClick = onBecomeVendorClick,
                                    onEnterVendorMode = onEnterVendorMode,
                                    onOpenOwnKitchen = {
                                        if (isVendor) {
                                            if (isCustomerPreviewMode) onExitCustomerPreviewMode()
                                            openVendorSettings = false
                                            selectedTab = MainShellTab.MY_KITCHEN
                                        }
                                    },
                                    onOpenKitchenSettings = {
                                        if (isVendor) {
                                            if (isCustomerPreviewMode) onExitCustomerPreviewMode()
                                            openVendorSettings = true
                                            selectedTab = MainShellTab.MY_KITCHEN
                                        }
                                    },
                                    onOpenKitchenDetails = { kitchenId ->
                                        openKitchenId = kitchenId
                                        selectedTab = MainShellTab.HOME
                                    },
                                    onLogout = {
                                        showProfileSettingsSheet = false
                                        authViewModel.logout()
                                        onLogout()
                                    },
                                    onSubRouteChanged = { isProfileSubRouteOpen = it },
                                    onNewPostClick = onOpenCreatePost,
                                    onOpenPost = openPostOverlay,
                                    onLikePost = { post ->
                                        communityFeedViewModel.toggleLikeForPost(post.id, post.isLiked, post.likesCount)
                                    },
                                    onBookmarkPost = { post ->
                                        communityFeedViewModel.toggleBookmarkForPost(post.id, post.isBookmarked)
                                    },
                                    onSharePost = { post -> shareSheetTarget = post.toShareTarget() },
                                    onEditPost = { post -> editingPostTarget = post.toEditablePostResponse() },
                                    onDeletePost = { post -> postToDeleteId = post.id },
                                    onOpenSupport = {
                                        showProfileSettingsSheet = false
                                        overlayStack = overlayStack + CommunityOverlay.Support
                                    },
                                    onOpenPersonalOrders = {
                                        showProfileSettingsSheet = false
                                        if (isVendor && !isCustomerPreviewMode) onEnterCustomerMode()
                                        openOrderId = null
                                        selectedTab = MainShellTab.ORDERS
                                    }
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        // Fullscreen overlay back-stack (keeps tab & feed scroll position intact underneath)
        val topOverlay = overlayStack.lastOrNull()
        val currentAuthorName = profileUiState.profile?.name?.takeIf { it.isNotBlank() }
            ?: authUiState.userName.ifBlank { authUiState.userEmail.substringBefore("@").ifBlank { "Tab5a User" } }
        val currentAuthorAvatar = profileUiState.profile?.profileImageUrl

        if (editingPostTarget != null) {
            val targetPost = editingPostTarget!!
            BackHandler { editingPostTarget = null }
            Surface(modifier = Modifier.fillMaxSize(), color = Tab5aBackground) {
                CreatePostScreen(
                    authorName = currentAuthorName,
                    authorAvatarUrl = MediaUrlResolver.resolve(currentAuthorAvatar),
                    editingPost = targetPost,
                    onClose = { editingPostTarget = null },
                    onPostCreated = {
                        editingPostTarget = null
                        Toast.makeText(context, "Post updated", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        } else if (quotePostTarget != null) {
            Surface(modifier = Modifier.fillMaxSize(), color = Tab5aBackground) {
                QuotePostScreen(
                    target = quotePostTarget!!,
                    authorName = currentAuthorName,
                    authorAvatarUrl = currentAuthorAvatar,
                    onClose = { quotePostTarget = null },
                    onQuoted = { quotePostTarget = null }
                )
            }
        } else if (topOverlay != null) {
            Surface(modifier = Modifier.fillMaxSize(), color = Tab5aBackground) {
            when (topOverlay) {
                is CommunityOverlay.PostDetail -> {
                    PostDetailScreen(
                        postId = topOverlay.postId,
                        focusComposerOnOpen = topOverlay.focusComposer,
                        currentUserId = currentUserId,
                        currentUserName = currentAuthorName,
                        currentUserAvatarUrl = currentAuthorAvatar,
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onAuthorClick = openUserProfileOverlay,
                        onAvatarClick = { name, url, uid ->
                            avatarLightboxTarget = AvatarLightboxTarget(name, url, uid)
                        },
                        onKitchenClick = openKitchenFromAnywhere,
                        onOpenPost = { quotedId -> openPostOverlay(quotedId, false) },
                        onOpenShareSheet = { target -> shareSheetTarget = target },
                        onEditPost = { post -> editingPostTarget = post },
                        onPostDeleted = { overlayStack = overlayStack.dropLast(1) }
                    )
                }
                is CommunityOverlay.PublicProfile -> {
                    val publicVm = remember(topOverlay) { PublicProfileViewModel() }
                    PublicProfileScreen(
                        userId = topOverlay.userId,
                        viewModel = publicVm,
                        onIsMeDetected = {
                            overlayStack = emptyList()
                            selectedTab = MainShellTab.PROFILE
                        },
                        onOpenFollowList = { targetProfile, tab ->
                            overlayStack = overlayStack + CommunityOverlay.FollowList(
                                ProfileRoute.FollowList(
                                    userId = targetProfile.id,
                                    initialTab = tab,
                                    displayName = targetProfile.name,
                                    handle = targetProfile.handle,
                                    isOwnProfile = targetProfile.isMe,
                                    isPrivate = targetProfile.isPrivate,
                                    followersCount = targetProfile.followersCount,
                                    followingCount = targetProfile.followingCount
                                )
                            )
                        },
                        onOpenKitchenDetails = openKitchenFromAnywhere,
                        onNavigateBack = { mutated ->
                            overlayStack = overlayStack.dropLast(1)
                            if (mutated) {
                                profileViewModel.refreshProfileSilently()
                                val updatedStatus = publicVm.uiState.value.profile?.followStatusByMe
                                communityFeedViewModel.syncFollowStatus(topOverlay.userId, updatedStatus)
                                kitchenDetailsViewModel.syncFollowStatus(topOverlay.userId, updatedStatus)
                            }
                        },
                        onOpenPost = openPostOverlay,
                        onOpenUserProfile = openUserProfileOverlay,
                        onLikePost = { post ->
                            communityFeedViewModel.toggleLikeForPost(post.id, post.isLiked, post.likesCount)
                        },
                        onBookmarkPost = { post ->
                            communityFeedViewModel.toggleBookmarkForPost(post.id, post.isBookmarked)
                        },
                        onSharePost = { post -> shareSheetTarget = post.toShareTarget() }
                    )
                }
                is CommunityOverlay.FollowList -> {
                    val followVm = remember(topOverlay) { FollowListViewModel() }
                    DisposableEffect(followVm) {
                        onDispose { followVm.cancelJobs() }
                    }
                    FollowListScreen(
                        route = topOverlay.route,
                        viewModel = followVm,
                        onOpenUserProfile = openUserProfileOverlay,
                        onNavigateBack = { mutated ->
                            overlayStack = overlayStack.dropLast(1)
                            if (mutated) profileViewModel.refreshProfileSilently()
                        }
                    )
                }
                CommunityOverlay.Support -> {
                    PlatformSupportOverlay(
                        viewModel = vendorSupportViewModel,
                        onBack = { overlayStack = overlayStack.dropLast(1) }
                    )
                }
            }
            }
        }

        shareSheetTarget?.let { target ->
            PostShareSheet(
                target = target,
                isRepostPending = target.postId in communityUiState.pendingRepostPostIds,
                onDismiss = { shareSheetTarget = null },
                onToggleRepost = {
                    communityFeedViewModel.toggleRepost(
                        postId = target.postId,
                        currentlyReposted = target.isRepostedByMe,
                        currentRepostsCount = target.repostsCount,
                        currentQuotesCount = target.quotesCount
                    )
                },
                onQuoteClick = { quotePostTarget = target }
            )
        }

        postToDeleteId?.let { targetId ->
            AlertDialog(
                onDismissRequest = { postToDeleteId = null },
                title = { Text("Delete post?", fontWeight = FontWeight.Bold) },
                text = { Text("This post will be permanently removed.") },
                confirmButton = {
                    Button(
                        onClick = {
                            communityFeedViewModel.deletePost(targetId)
                            postToDeleteId = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { postToDeleteId = null }) {
                        Text("Cancel")
                    }
                }
            )
        }

        avatarLightboxTarget?.let { target ->
            val isSelf = currentUserId != null && target.userId == currentUserId
            AvatarViewerDialog(
                displayName = target.displayName.ifBlank { "Tab5a member" },
                imageUrl = target.imageUrl,
                pendingAvatar = null,
                isOwnProfile = false,
                isUploading = false,
                onDismiss = { avatarLightboxTarget = null },
                onViewProfile = if (!isSelf && target.userId > 0L) {
                    { openUserProfileOverlay(target.userId) }
                } else null
            )
        }
        }
    }
}

@Composable
private fun PlatformSupportOverlay(
    viewModel: VendorSupportViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
            .statusBarsPadding()
    ) {
        Surface(color = Tab5aSurface, shadowElevation = Tab5aTokens.TopBarElevation) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Tab5aFieldBackground,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                    }
                    Text(
                        text = "Platform Support",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary
                    )
                }
                HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
            }
        }
        VendorSupportScreen(
            viewModel = viewModel,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun CustomerPreviewModeBanner(onBackToVendor: () -> Unit) {
    Surface(
        color = RosewaterWash,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_visibility),
                    contentDescription = null,
                    tint = HarissaRed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Customer Mode · Personal orders",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = HarissaRed,
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onBackToVendor)
                ) {
                    Text(
                        text = "Back to Vendor",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            HorizontalDivider(color = HarissaRed.copy(alpha = 0.16f), thickness = 1.dp)
        }
    }
}

@Composable
private fun CustomerShellTopBar(
    selectedTab: MainShellTab,
    openKitchenId: Long?,
    checkoutStep: CheckoutStep,
    kitchenDetailsViewModel: KitchenDetailsViewModel,
    customerHomeViewModel: CustomerHomeViewModel,
    profileLocation: String,
    cartItemCount: Int,
    onOpenCartClick: () -> Unit,
    onLocationClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onBack: () -> Unit
) {
    // Get kitchen name when kitchen is open
    val kitchenState by kitchenDetailsViewModel.uiState.collectAsState()
    val kitchenName = (kitchenState as? com.tab5a.mobile.feature.kitchen.KitchenDetailsUiState)?.takeIf { it.kitchenId == openKitchenId }?.details?.name.orEmpty() ?: ""
    val homeUiState by customerHomeViewModel.uiState.collectAsState()

    val rendersContent = checkoutStep != CheckoutStep.NONE ||
        openKitchenId != null ||
        selectedTab == MainShellTab.HOME ||
        selectedTab == MainShellTab.ORDERS ||
        selectedTab == MainShellTab.SUPPORT ||
        selectedTab == MainShellTab.PROFILE

    Surface(color = Tab5aSurface, shadowElevation = if (rendersContent) Tab5aTokens.TopBarElevation else 0.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
        when {
            // Cart screen
            checkoutStep == CheckoutStep.CART -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = "Cart & Checkout",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Checkout flow: Delivery Details
            checkoutStep == CheckoutStep.DELIVERY_DETAILS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = "Delivery Details",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Checkout flow: Payment Method
            checkoutStep == CheckoutStep.PAYMENT_METHOD -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = "Payment Method",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Kitchen details page - show back button and kitchen name
            openKitchenId != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        text = kitchenName,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ShellCartIconButton(
                        cartItemCount = cartItemCount,
                        onClick = onOpenCartClick
                    )
                }
            }

            // Home tab - show Tab5a title, search bar, and cart icon
            selectedTab == MainShellTab.HOME -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            AnimatedTab5aLogo(
                                size = 34.dp,
                                isAnimating = false,
                                showCardFrame = false
                            )
                            Text(
                                text = "Tab5a",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = HarissaRed
                            )
                        }
                        ShellCartIconButton(
                            cartItemCount = cartItemCount,
                            onClick = onOpenCartClick
                        )
                    }

                    Tab5aSearchField(
                        value = homeUiState.searchQuery,
                        onValueChange = customerHomeViewModel::onSearchQueryChange,
                        placeholder = "Search kitchens or dishes..."
                    )
                }
            }

            // Orders tab (customers)
            selectedTab == MainShellTab.ORDERS -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Orders",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary
                    )
                    ShellCartIconButton(
                        cartItemCount = cartItemCount,
                        onClick = onOpenCartClick
                    )
                }
            }

            // Community tab (CommunityFeedScreen renders its own Stitch top header)
            selectedTab == MainShellTab.COMMUNITY -> Unit

            selectedTab == MainShellTab.SUPPORT -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Platform Support",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary
                    )
                }
            }

            // Profile tab — aligned with Home & Community top bar; Settings gear lives in ProfileScreen's header row beside Share
            selectedTab == MainShellTab.PROFILE -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedTab5aLogo(
                            size = 34.dp,
                            isAnimating = false,
                            showCardFrame = false
                        )
                        Text(
                            text = "Tab5a",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = HarissaRed
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onLocationClick)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = HarissaRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "DELIVER TO",
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                color = Tab5aTextSecondary,
                                maxLines = 1
                            )
                            Text(
                                text = profileLocation.ifBlank { "Set delivery location" },
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select location",
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    IconButton(
                        onClick = onNotificationsClick,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Tab5aFieldBackground)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notifications",
                            tint = Tab5aTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            else -> Unit
        }
        if (rendersContent) {
            HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
        }
        }
    }
}

@Composable
private fun ShellCartIconButton(
    cartItemCount: Int,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        BadgedBox(
            badge = {
                if (cartItemCount > 0) {
                    Badge(containerColor = HarissaRed) {
                        Text(text = "$cartItemCount", fontSize = 10.sp)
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
}

@Composable
private fun OrdersPlaceholderScreen() {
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
                painter = painterResource(id = R.drawable.ic_receipt_long),
                contentDescription = null,
                tint = HarissaRed,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Your Orders",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Text(
                text = "Track your active and past homemade orders here soon.",
                fontSize = 13.5.sp,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
