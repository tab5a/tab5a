package com.tab5a.mobile.feature.discovery.ui

import androidx.activity.compose.BackHandler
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
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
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
import com.tab5a.mobile.feature.cart.ui.SingleKitchenWarningDialog
import com.tab5a.mobile.feature.checkout.DeliveryDetailsScreen
import com.tab5a.mobile.feature.checkout.DeliveryDetailsViewModel
import com.tab5a.mobile.feature.checkout.PaymentMethodScreen
import com.tab5a.mobile.feature.checkout.PaymentMethodViewModel
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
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
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(CustomerBottomTab.HOME) }
    // Kitchen page opened from Home (KIT-01); null shows the Home list.
    var openKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Checkout flow state
    var checkoutStep by remember { mutableStateOf(CheckoutStep.NONE) }
    var checkoutCart by remember { mutableStateOf<CartDto?>(null) }
    var deliveryDetailsResponse by remember { mutableStateOf<DeliveryDetailsResponseDto?>(null) }
    var pendingDigitalOrderId by remember { mutableStateOf<Long?>(null) }

    val deliveryDetailsViewModel = remember { DeliveryDetailsViewModel() }
    val paymentMethodViewModel = remember { PaymentMethodViewModel() }
    val context = LocalContext.current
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

    pendingDigitalOrderId?.let { digitalOrderId ->
        AlertDialog(
            onDismissRequest = { pendingDigitalOrderId = null },
            title = { Text("Simulated Digital Payment", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Order #$digitalOrderId is awaiting payment. " +
                        "Simulate a gateway callback to test success or failure (your cart is preserved on failure)."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        paymentMethodViewModel.processSimulatedPayment(digitalOrderId, "SUCCESS") { success, msg ->
                            pendingDigitalOrderId = null
                            if (success) {
                                checkoutStep = CheckoutStep.NONE
                                checkoutCart = null
                                deliveryDetailsResponse = null
                                cartViewModel.loadCart()
                                Toast.makeText(context, "Payment successful! Order #$digitalOrderId", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                ) {
                    Text("Pay Successfully")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        paymentMethodViewModel.processSimulatedPayment(digitalOrderId, "FAIL") { _, msg ->
                            pendingDigitalOrderId = null
                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                ) {
                    Text("Fail Payment")
                }
            }
        )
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
                when {
                    // Cart screen
                    checkoutStep == CheckoutStep.CART -> {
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
                    checkoutStep == CheckoutStep.DELIVERY_DETAILS -> {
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
                    checkoutStep == CheckoutStep.PAYMENT_METHOD -> {
                        deliveryDetailsResponse?.let { response ->
                            PaymentMethodScreen(
                                viewModel = paymentMethodViewModel,
                                onBackClick = { checkoutStep = CheckoutStep.DELIVERY_DETAILS },
                                onPaymentConfirmed = { paymentResponse ->
                                    if (!paymentResponse.redirectUrl.isNullOrBlank()) {
                                        pendingDigitalOrderId = paymentResponse.orderId
                                    } else {
                                        checkoutStep = CheckoutStep.NONE
                                        checkoutCart = null
                                        deliveryDetailsResponse = null
                                        cartViewModel.loadCart()
                                        Toast.makeText(
                                            context,
                                            "Order #${paymentResponse.orderId} confirmed (Cash on Delivery)",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            )
                        }
                    }
                    // Normal navigation
                    else -> {
                        when (selectedTab) {
                            CustomerBottomTab.HOME -> {
                                val kitchenId = openKitchenId
                                if (kitchenId != null) {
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
                                        showTopBar = false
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

    Surface(color = Color.White, shadowElevation = 1.dp) {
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
                        Text(
                            text = "Tab5a",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = HarissaRed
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

                    // Search bar
                    OutlinedTextField(
                        value = customerHomeViewModel.uiState.value.searchQuery,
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
                            if (customerHomeViewModel.uiState.value.searchQuery.isNotEmpty()) {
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
                            focusedContainerColor = Color(0xFFF9FAFB),
                            unfocusedContainerColor = Color(0xFFF9FAFB),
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
