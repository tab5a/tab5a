package com.tab5a.mobile.feature.discovery.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.core.network.SelectPaymentMethodResponseDto
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.auth.ui.RoleHomeScreen
import com.tab5a.mobile.feature.cart.CartViewModel
import com.tab5a.mobile.feature.cart.ui.CartScreen
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.feature.support.ui.CustomerComplaintsScreen
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.cart.ui.SingleKitchenWarningDialog
import com.tab5a.mobile.feature.checkout.DeliveryDetailsScreen
import com.tab5a.mobile.feature.checkout.DeliveryDetailsViewModel
import com.tab5a.mobile.feature.checkout.PaymentMethodScreen
import com.tab5a.mobile.feature.checkout.PaymentMethodViewModel
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.ui.components.AnimatedTab5aLogo
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme

private val ProfileBadgeAmberBg = Color(0xFFFEF3C7)
private val ProfileBadgeAmberText = Color(0xFF92400E)

enum class CustomerBottomTab {
    HOME,
    COMMUNITY,
    PROFILE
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

/**
 * Persistent bottom navigation shell for logged-in CUSTOMER users:
 * Home (Discovery, with the kitchen page opened from it), Community (placeholder for upcoming feature), and Profile (RoleHomeScreen).
 * Also handles the cart and checkout flow (CART-01 / TAB-185, CART-02 / TAB-186, CART-03 / TAB-187).
 */
@Composable
fun CustomerMainShell(
    authViewModel: AuthViewModel,
    onboardingViewModel: VendorOnboardingViewModel,
    customerHomeViewModel: CustomerHomeViewModel,
    kitchenDetailsViewModel: KitchenDetailsViewModel,
    cartViewModel: CartViewModel,
    cartItemCount: Int = 0,
    paymentReturnEvent: PaymentReturnEvent? = null,
    customerComplaintsViewModel: CustomerComplaintsViewModel,
    kitchenReviewsViewModel: KitchenReviewsViewModel,
    onPaymentReturnConsumed: () -> Unit = {},
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(CustomerBottomTab.HOME) }
    // Kitchen page opened from Home (KIT-01); null shows the Home list.
    var openKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
    var complaintKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Checkout flow state
    var checkoutStep by remember { mutableStateOf(CheckoutStep.NONE) }
    var checkoutCart by remember { mutableStateOf<CartDto?>(null) }
    var deliveryDetailsResponse by remember { mutableStateOf<DeliveryDetailsResponseDto?>(null) }
    var pendingDigitalOrderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var isAwaitingBrowserReturn by rememberSaveable { mutableStateOf(false) }

    val deliveryDetailsViewModel = remember { DeliveryDetailsViewModel() }
    val paymentMethodViewModel = remember { PaymentMethodViewModel() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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
            selectedTab = CustomerBottomTab.HOME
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
    DisposableEffect(pendingDigitalOrderId, isAwaitingBrowserReturn, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                cartViewModel.loadCart()
                val digitalOrderId = pendingDigitalOrderId
                if (digitalOrderId != null && isAwaitingBrowserReturn) {
                    paymentMethodViewModel.checkOrderStatusOnce(digitalOrderId) { status, _ ->
                        if (status.equals("PAID", ignoreCase = true) ||
                            status.equals("CONFIRMED", ignoreCase = true)
                        ) {
                            isAwaitingBrowserReturn = false
                            pendingDigitalOrderId = null
                            checkoutStep = CheckoutStep.NONE
                            checkoutCart = null
                            deliveryDetailsResponse = null
                            selectedTab = CustomerBottomTab.HOME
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
    val cartItemCount = cartState.cart.itemCount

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

    Tab5aTheme {
        Scaffold(
            containerColor = Tab5aBackground,
            topBar = {
                CustomerShellTopBar(
                    selectedTab = selectedTab,
                    openKitchenId = openKitchenId,
                    checkoutStep = checkoutStep,
                    kitchenDetailsViewModel = kitchenDetailsViewModel,
                    customerHomeViewModel = customerHomeViewModel,
                    cartItemCount = cartItemCount,
                    onOpenCartClick = { checkoutStep = CheckoutStep.CART },
                    onBack = {
                        if (checkoutStep != CheckoutStep.NONE) {
                            checkoutStep = CheckoutStep.NONE
                            checkoutCart = null
                            deliveryDetailsResponse = null
                        } else {
                            openKitchenId = null
                        }
                    },
                    authViewModel = authViewModel,
                    onLogout = onLogout,
                    onBecomeVendorClick = onBecomeVendorClick,
                    onEnterVendorMode = onEnterVendorMode
                )
            },
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = selectedTab == CustomerBottomTab.HOME && checkoutStep == CheckoutStep.NONE,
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
                        selected = selectedTab == CustomerBottomTab.COMMUNITY && checkoutStep == CheckoutStep.NONE,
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
                        selected = selectedTab == CustomerBottomTab.PROFILE && checkoutStep == CheckoutStep.NONE,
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
                                                if (status.equals("PAID", ignoreCase = true) ||
                                                    status.equals("CONFIRMED", ignoreCase = true)
                                                ) {
                                                    isAwaitingBrowserReturn = false
                                                    pendingDigitalOrderId = null
                                                    checkoutStep = CheckoutStep.NONE
                                                    checkoutCart = null
                                                    deliveryDetailsResponse = null
                                                    selectedTab = CustomerBottomTab.HOME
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
                                            selectedTab = CustomerBottomTab.HOME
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
                            CustomerBottomTab.HOME -> {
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
                                    if (complaintKitchenId != null) {
                                        BackHandler { complaintKitchenId = null }
                                        CustomerComplaintsScreen(
                                            kitchenId = complaintKitchenId!!,
                                            kitchenName = "Kitchen",
                                            viewModel = customerComplaintsViewModel,
                                            onBack = { complaintKitchenId = null }
                                        )
                                    } else if (kitchenId != null) {
                                        BackHandler { openKitchenId = null }
                                        KitchenDetailsScreen(
                                            kitchenId = kitchenId,
                                            viewModel = kitchenDetailsViewModel,
                                            onBack = { openKitchenId = null },
                                            onAddToCart = { selection, onAdded ->
                                                cartViewModel.addItem(
                                                    menuItemId = selection.menuItemId,
                                                    quantity = selection.quantity,
                                                    optionIds = selection.optionIds,
                                                    onAdded = {
                                                        onAdded()
                                                        Toast.makeText(context, "Added to cart", Toast.LENGTH_SHORT).show()
                                                    }
                                                )
                                            },
                                            isAddingToCart = cartState.isMutating,
                                            onComplaintClick = { complaintKitchenId = kitchenId },
                                            reviewsViewModel = kitchenReviewsViewModel,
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
                            CustomerBottomTab.COMMUNITY -> {
                                CommunityPlaceholderScreen()
                            }

                            CustomerBottomTab.PROFILE -> {
                                RoleHomeScreen(
                                    viewModel = authViewModel,
                                    onboardingViewModel = onboardingViewModel,
                                    onBecomeVendorClick = onBecomeVendorClick,
                                    onEnterVendorMode = onEnterVendorMode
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
private fun CustomerShellTopBar(
    selectedTab: CustomerBottomTab,
    openKitchenId: Long?,
    checkoutStep: CheckoutStep,
    kitchenDetailsViewModel: KitchenDetailsViewModel,
    customerHomeViewModel: CustomerHomeViewModel,
    cartItemCount: Int,
    onOpenCartClick: () -> Unit,
    onBack: () -> Unit,
    authViewModel: AuthViewModel,
    onLogout: () -> Unit,
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit
) {
    val uiState by authViewModel.uiState.collectAsState()
    val displayName = uiState.userName.ifBlank {
        uiState.userEmail.substringBefore("@").ifBlank { "Tab5a Foodie" }
    }
    val userRole = uiState.userRole.ifBlank { "CUSTOMER" }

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
                    // Cart icon
                    IconButton(onClick = onOpenCartClick) {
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
            }

            // Home tab - show Tab5a title, search bar, and cart icon
            selectedTab == CustomerBottomTab.HOME -> {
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
                        // Cart icon
                        IconButton(onClick = onOpenCartClick) {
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

            // Community tab
            selectedTab == CustomerBottomTab.COMMUNITY -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Community",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    // Cart icon
                    IconButton(onClick = onOpenCartClick) {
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
            }

            // Profile tab
            selectedTab == CustomerBottomTab.PROFILE -> {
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
                                text = userRole,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ProfileBadgeAmberText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Cart icon
                        IconButton(onClick = onOpenCartClick) {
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
                        // Logout
                        IconButton(onClick = {
                            authViewModel.logout()
                            onLogout()
                        }) {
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
