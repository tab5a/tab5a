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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.ui.components.AnimatedTab5aLogo
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.profile.ProfileViewModel
import com.tab5a.mobile.feature.profile.ui.ProfileFlow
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
    PROFILE
}

/**
 * The tab to start on. [saved] is the tab the user was on before a full-screen form (add dish, new post, ...)
 * replaced this shell; without it a customer starts on Home and a vendor starts on My Kitchen.
 * A customer (or a vendor previewing Customer Mode) never lands on My Kitchen.
 */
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
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Unified 4-tab bottom navigation shell shared by CUSTOMER and VENDOR accounts:
 * - Customer: Home, Orders, Community, Profile (plus Cart & Checkout).
 * - Vendor: Home (browse-only), My Kitchen (Menu & Settings), Community, Profile.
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
    // The caller keeps the tab while a full-screen form replaces this shell, so closing it returns to the same tab
    initialTab: MainShellTab? = null,
    onTabChange: (MainShellTab) -> Unit = {},
    // Customer Mode preview for vendor accounts (switches bottom nav to Customer 4-tab layout; ordering stays disabled)
    isCustomerPreviewMode: Boolean = false,
    onExitCustomerPreviewMode: () -> Unit = {},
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

    LaunchedEffect(isVendor, isCustomerPreviewMode) {
        val vendorShell = isVendor && !isCustomerPreviewMode
        if (!vendorShell && selectedTab == MainShellTab.MY_KITCHEN) {
            selectedTab = MainShellTab.HOME
        }
        if (vendorShell && selectedTab == MainShellTab.ORDERS) {
            selectedTab = MainShellTab.MY_KITCHEN
        }
        if (isVendor && checkoutStep != CheckoutStep.NONE) {
            checkoutStep = CheckoutStep.NONE
            checkoutCart = null
            deliveryDetailsResponse = null
        }
        val prev = previousIsVendor
        previousIsVendor = isVendor
        if (prev != null && prev != isVendor) {
            profileViewModel.loadProfileAndActiveSegment(isRefresh = false)
        }
    }

    // ORD-06 (TAB-329): a tapped notification opens Orders (inside My Kitchen for vendors); a customer lands on that order's tracking.
    // Only allowed outside checkout, so a half-filled checkout isn't thrown away.
    LaunchedEffect(orderPushOpenEvent?.timestamp) {
        val event = orderPushOpenEvent ?: return@LaunchedEffect
        onOrderPushOpenConsumed()
        if (checkoutStep != CheckoutStep.NONE) return@LaunchedEffect
        openKitchenId = null
        if (isVendor) {
            if (isCustomerPreviewMode) onExitCustomerPreviewMode()
            selectedTab = MainShellTab.MY_KITCHEN
            onVendorOrderPushOpen()
        } else {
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
            checkoutStep = CheckoutStep.NONE
            checkoutCart = null
            deliveryDetailsResponse = null
            selectedTab = MainShellTab.ORDERS
            openOrderId = event.orderId
            openKitchenId = null
            cartViewModel.reset()
            cartViewModel.loadCart()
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
    DisposableEffect(isVendor, pendingDigitalOrderId, isAwaitingBrowserReturn, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isVendor) {
                cartViewModel.loadCart()
                val digitalOrderId = pendingDigitalOrderId
                if (digitalOrderId != null && isAwaitingBrowserReturn) {
                    paymentMethodViewModel.checkOrderStatusOnce(digitalOrderId) { status, _ ->
                        if (OrderStatuses.isPlaced(status)) {
                            isAwaitingBrowserReturn = false
                            pendingDigitalOrderId = null
                            checkoutStep = CheckoutStep.NONE
                            checkoutCart = null
                            deliveryDetailsResponse = null
                            selectedTab = MainShellTab.ORDERS
                            openOrderId = digitalOrderId
                            openKitchenId = null
                            cartViewModel.reset()
                            cartViewModel.loadCart()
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
    val effectiveCartItemCount = if (isVendor) 0 else cartState.cart.itemCount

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
                                    checkoutStep = CheckoutStep.NONE
                                    checkoutCart = null
                                    deliveryDetailsResponse = null
                                    cartViewModel.reset()
                                    cartViewModel.loadCart()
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

    val navTabs = remember(showVendorShell) {
        if (showVendorShell) {
            listOf(MainShellTab.HOME, MainShellTab.MY_KITCHEN, MainShellTab.COMMUNITY, MainShellTab.PROFILE)
        } else {
            listOf(MainShellTab.HOME, MainShellTab.ORDERS, MainShellTab.COMMUNITY, MainShellTab.PROFILE)
        }
    }

    Tab5aTheme {
        Scaffold(
            containerColor = Tab5aBackground,
            topBar = {
                val hideTopBar = (checkoutStep == CheckoutStep.NONE && selectedTab == MainShellTab.MY_KITCHEN) ||
                    (checkoutStep == CheckoutStep.NONE && showVendorShell && selectedTab == MainShellTab.ORDERS) ||
                    (checkoutStep == CheckoutStep.NONE && !isVendor && selectedTab == MainShellTab.ORDERS && openOrderId != null) ||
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
                        isVendor = isVendor,
                        openKitchenId = openKitchenId,
                        checkoutStep = checkoutStep,
                        kitchenDetailsViewModel = kitchenDetailsViewModel,
                        customerHomeViewModel = customerHomeViewModel,
                        profileLocation = profileUiState.profile?.location.orEmpty(),
                        cartItemCount = effectiveCartItemCount,
                        onOpenCartClick = { if (!isVendor) checkoutStep = CheckoutStep.CART },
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
                            } else {
                                openKitchenId = null
                            }
                        }
                        )
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = Tab5aSurface, tonalElevation = 2.dp) {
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
                                                    checkoutStep = CheckoutStep.NONE
                                                    checkoutCart = null
                                                    deliveryDetailsResponse = null
                                                    selectedTab = MainShellTab.ORDERS
                                                    openOrderId = awaitingOrderId
                                                    openKitchenId = null
                                                    cartViewModel.reset()
                                                    cartViewModel.loadCart()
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
                                            checkoutStep = CheckoutStep.NONE
                                            checkoutCart = null
                                            deliveryDetailsResponse = null
                                            selectedTab = MainShellTab.ORDERS
                                            openOrderId = paymentResponse.orderId
                                            openKitchenId = null
                                            cartViewModel.loadCart()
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
                                    if (kitchenId != null) {
                                        BackHandler { openKitchenId = null }
                                        KitchenDetailsScreen(
                                            kitchenId = kitchenId,
                                            viewModel = kitchenDetailsViewModel,
                                            onBack = { openKitchenId = null },
                                            onAddToCart = { selection, onAdded ->
                                                if (isVendor) {
                                                    Toast.makeText(
                                                        context,
                                                        "Ordering from a vendor account isn't available yet.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                    onAdded()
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
                                            isAddingToCart = !isVendor && cartState.isMutating,
                                            showTopBar = false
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
                                    isVendor && isCustomerPreviewMode -> VendorCustomerOrdersPreviewCard(
                                        onBackToVendor = {
                                            onExitCustomerPreviewMode()
                                            selectedTab = MainShellTab.MY_KITCHEN
                                        }
                                    )
                                    isVendor -> vendorOrdersContent()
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
                                    onNewPostClick = onOpenCreatePost
                                )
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
                                    onNewPostClick = onOpenCreatePost
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun CustomerPreviewModeBanner(onBackToVendor: () -> Unit) {
    Surface(
        color = RosewaterWash,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 8.dp),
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
                text = "Customer Mode preview · Ordering disabled",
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
    }
}

@Composable
private fun VendorCustomerOrdersPreviewCard(onBackToVendor: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = Tab5aSurface,
            shape = RoundedCornerShape(20.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RosewaterWash),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_receipt_long),
                        contentDescription = null,
                        tint = HarissaRed,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Customer Orders Preview",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Text(
                    text = "Ordering from a vendor account isn't available yet. Switch back to Vendor Mode to manage your kitchen's incoming and past orders.",
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onBackToVendor,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                ) {
                    Text("Back to My Kitchen", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CustomerShellTopBar(
    selectedTab: MainShellTab,
    isVendor: Boolean,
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

    Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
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
                    if (!isVendor) {
                        ShellCartIconButton(
                            cartItemCount = cartItemCount,
                            onClick = onOpenCartClick
                        )
                    }
                }
            }

            // Home tab - show Tab5a title, search bar, and cart icon (customers only)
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
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = HarissaRed
                            )
                        }
                        if (!isVendor) {
                            ShellCartIconButton(
                                cartItemCount = cartItemCount,
                                onClick = onOpenCartClick
                            )
                        }
                    }

                    // Search bar
                    OutlinedTextField(
                        value = homeUiState.searchQuery,
                        onValueChange = customerHomeViewModel::onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search kitchens or dishes...",
                                fontSize = 14.sp,
                                color = Tab5aTextSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = Tab5aTextSecondary
                            )
                        },
                        trailingIcon = {
                            if (homeUiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { customerHomeViewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search",
                                        tint = Tab5aTextSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Tab5aSurface,
                            unfocusedContainerColor = Tab5aFieldBackground,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = Tab5aBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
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
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    if (!isVendor) {
                        ShellCartIconButton(
                            cartItemCount = cartItemCount,
                            onClick = onOpenCartClick
                        )
                    }
                }
            }

            // Community tab (CommunityFeedScreen renders its own Stitch top header)
            selectedTab == MainShellTab.COMMUNITY -> Unit

            // Profile tab — Settings gear lives in ProfileScreen's header row beside Share
            selectedTab == MainShellTab.PROFILE -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedTab5aLogo(
                            size = 30.dp,
                            isAnimating = false,
                            showCardFrame = false
                        )
                        Text(
                            text = "tab5a",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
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

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onNotificationsClick) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = Tab5aTextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            else -> Unit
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

