@file:Suppress("DEPRECATION")

package com.tab5a.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tab5a.mobile.core.push.OrderNotifications
import com.tab5a.mobile.core.push.OrderPushEvents
import com.tab5a.mobile.core.push.PushTokens
import com.tab5a.mobile.feature.discovery.ui.OrderPushOpenEvent
import kotlinx.coroutines.launch
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.tab5a.mobile.feature.admin.applications.AdminVendorApplicationsViewModel
import com.tab5a.mobile.feature.admin.applications.ui.AdminVendorApplicationsScreen
import com.tab5a.mobile.feature.admin.content.AdminContentModerationViewModel
import com.tab5a.mobile.feature.admin.identity.AdminIdentityViewModel
import com.tab5a.mobile.feature.admin.ui.AdminHomeScreen
import com.tab5a.mobile.feature.admin.users.AdminUsersViewModel
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.auth.ui.ForgotPasswordScreen
import com.tab5a.mobile.feature.auth.ui.LoginScreen
import com.tab5a.mobile.feature.auth.ui.RoleResolutionScreen
import com.tab5a.mobile.feature.auth.ui.SignUpScreen
import android.widget.Toast
import com.tab5a.mobile.feature.cart.CartViewModel
import com.tab5a.mobile.feature.community.CommunityFeedViewModel
import com.tab5a.mobile.feature.community.CreatePostScreen
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.VendorKitchenSettingsViewModel
import com.tab5a.mobile.feature.kitchen.ui.VendorKitchenSettingsScreen
import com.tab5a.mobile.feature.discovery.ui.CustomerMainShell
import com.tab5a.mobile.feature.discovery.ui.MainShellTab
import com.tab5a.mobile.feature.discovery.ui.PaymentReturnEvent
import com.tab5a.mobile.feature.menu.VendorMenuViewModel
import com.tab5a.mobile.feature.menu.ui.AddEditDishScreen
import com.tab5a.mobile.feature.menu.ui.CreateCategoryScreen
import com.tab5a.mobile.feature.menu.ui.VendorMenuScreen
import com.tab5a.mobile.feature.orders.CustomerOrdersViewModel
import com.tab5a.mobile.feature.orders.OrderTrackingViewModel
import com.tab5a.mobile.feature.orders.VendorOrdersViewModel
import com.tab5a.mobile.feature.orders.ui.VendorOrdersScreen
import com.tab5a.mobile.feature.analytics.VendorAnalyticsViewModel
import com.tab5a.mobile.feature.analytics.ui.VendorAnalyticsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.onboarding.ui.BecomeVendorScreen
import com.tab5a.mobile.feature.notifications.VendorNotificationsViewModel
import com.tab5a.mobile.feature.notifications.VendorRemovalNotificationsCard
import com.tab5a.mobile.feature.profile.ProfileViewModel
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.support.VendorSupportViewModel
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme

class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()
    private val vendorMenuViewModel: VendorMenuViewModel by viewModels()
    private val vendorAnalyticsViewModel: VendorAnalyticsViewModel by viewModels()
    private val vendorOnboardingViewModel: VendorOnboardingViewModel by viewModels()
    private val adminIdentityViewModel: AdminIdentityViewModel by viewModels()
    private val adminUsersViewModel: AdminUsersViewModel by viewModels()
    private val adminVendorApplicationsViewModel: AdminVendorApplicationsViewModel by viewModels()
    private val adminContentModerationViewModel: AdminContentModerationViewModel by viewModels()
    private val vendorNotificationsViewModel: VendorNotificationsViewModel by viewModels()
    private val cartViewModel: CartViewModel by viewModels()
    private val customerHomeViewModel: CustomerHomeViewModel by viewModels()
    private val kitchenDetailsViewModel: KitchenDetailsViewModel by viewModels()
    private val vendorKitchenSettingsViewModel: VendorKitchenSettingsViewModel by viewModels()
    private val profileViewModel: ProfileViewModel by viewModels()
    private val communityFeedViewModel: CommunityFeedViewModel by viewModels()
    private val vendorOrdersViewModel: VendorOrdersViewModel by viewModels()
    private val customerOrdersViewModel: CustomerOrdersViewModel by viewModels()
    private val orderTrackingViewModel: OrderTrackingViewModel by viewModels()
    private val customerComplaintsViewModel: CustomerComplaintsViewModel by viewModels()
    private val kitchenReviewsViewModel: KitchenReviewsViewModel by viewModels()
    private val vendorSupportViewModel: VendorSupportViewModel by viewModels()

    // auth-03: google account picker. the web client id is generated from google-services.json
    private val googleSignInClient: GoogleSignInClient by lazy {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        GoogleSignIn.getClient(this, options)
    }

    // receives the result of the google account picker and hands the id token to the view model
    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        try {
            val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                .getResult(ApiException::class.java)
            authViewModel.loginWithGoogle(account.idToken.orEmpty())
        } catch (e: ApiException) {
            // the user closing the picker is not an error
            if (e.statusCode != GoogleSignInStatusCodes.SIGN_IN_CANCELLED) {
                authViewModel.onGoogleSignInFailed("Google sign in failed (code ${e.statusCode})")
            }
        }
    }

    private var paymentReturnEventState by mutableStateOf<PaymentReturnEvent?>(null)

    // ORD-06 (TAB-329): a tapped order notification, handed to the main shell
    private var orderPushOpenEventState by mutableStateOf<OrderPushOpenEvent?>(null)

    // ORD-06 (TAB-328): Android 13+ asks before showing notifications; the app works without them
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private fun askForNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ORD-06 (TAB-328): stop this phone's pushes while still signed in, then sign out
    private fun signOut() {
        lifecycleScope.launch {
            PushTokens.unregister()
            authViewModel.logout(googleSignInClient)
        }
    }

    /** ORD-06 (TAB-329): a tapped notification carries `{ type, orderId }` as extras. */
    private fun handleOrderPushIntent(intent: Intent?) {
        val push = OrderPushEvents.parse(
            intent?.getStringExtra(OrderNotifications.EXTRA_TYPE),
            intent?.getStringExtra(OrderNotifications.EXTRA_ORDER_ID)
        ) ?: return
        intent?.removeExtra(OrderNotifications.EXTRA_TYPE)
        OrderPushEvents.emit(push)
        orderPushOpenEventState = OrderPushOpenEvent(push.orderId)
    }

    private fun handlePaymentReturnIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "tab5a" && uri.host == "payment-return") {
            val success = uri.getQueryParameter("success")?.equals("true", ignoreCase = true) == true
            val orderId = uri.getQueryParameter("orderId")?.toLongOrNull()
            paymentReturnEventState = PaymentReturnEvent(success = success, orderId = orderId)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePaymentReturnIntent(intent)
        handleOrderPushIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OrderNotifications.createChannels(this)
        handlePaymentReturnIntent(intent)
        if (savedInstanceState == null) handleOrderPushIntent(intent)
        setContent {
            val state by authViewModel.uiState.collectAsState()
            var showSignUp by rememberSaveable { mutableStateOf(false) }
            var showForgotPassword by rememberSaveable { mutableStateOf(false) }
            var showBecomeVendor by rememberSaveable { mutableStateOf(false) }
            // the main shell's tab, kept here because add dish, new post and the like replace the shell while open
            var shellTab by rememberSaveable { mutableStateOf<MainShellTab?>(null) }
            var showCreateCategory by rememberSaveable { mutableStateOf(false) }
            var showCreatePost by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(state.isLoggedIn, state.userRole) {
                if (state.isLoggedIn) {
                    showSignUp = false
                    showForgotPassword = false
                    if (state.userRole.equals("CUSTOMER", ignoreCase = true)) {
                        cartViewModel.loadCart()
                    } else if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                        vendorKitchenSettingsViewModel.loadSettings()
                    }
                    // ORD-06 (TAB-328): this phone gets order pushes for whoever is signed in
                    if (state.userRole.isNotBlank()) {
                        PushTokens.registerCurrent()
                        askForNotifications()
                    }
                    if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                        vendorNotificationsViewModel.loadNotifications()
                    } else {
                        vendorNotificationsViewModel.clear()
                        vendorOrdersViewModel.reset()
                    }
                } else {
                    showBecomeVendor = false
                    showCreateCategory = false
                    showCreatePost = false
                    shellTab = null
                    vendorOnboardingViewModel.reset()
                    cartViewModel.reset()
                    profileViewModel.reset()
                    vendorKitchenSettingsViewModel.reset()
                    vendorNotificationsViewModel.clear()
                    vendorOrdersViewModel.reset()
                    customerOrdersViewModel.reset()
                    orderTrackingViewModel.close()
                }
            }

            if (state.isLoggedIn) {
                if (state.userRole.isBlank()) {
                    RoleResolutionScreen(
                        isLoading = state.isResolvingRole,
                        warningMessage = state.roleResolutionErrorMessage,
                        onRetry = authViewModel::refreshUserRole,
                        onLogout = {
                            adminIdentityViewModel.clearIdentity()
                            adminUsersViewModel.clear()
                            signOut()
                        }
                    )
                } else if (state.userRole.equals("ADMIN", ignoreCase = true)) {
                    AdminHomeScreen(
                        identityViewModel = adminIdentityViewModel,
                        usersViewModel = adminUsersViewModel,
                        applicationsViewModel = adminVendorApplicationsViewModel,
                        contentModerationViewModel = adminContentModerationViewModel,
                        onLogoutClick = {
                            adminIdentityViewModel.clearIdentity()
                            adminUsersViewModel.clear()
                            adminContentModerationViewModel.clear()
                            vendorNotificationsViewModel.clear()
                            profileViewModel.reset()
                            signOut()
                        }
                    )
                } else {
                    val isVendor = state.userRole.equals("VENDOR", ignoreCase = true)
                    var showDishForm by rememberSaveable { mutableStateOf(false) }
                    var showVendorAnalytics by rememberSaveable { mutableStateOf(false) }
                    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
                    val notificationState by vendorNotificationsViewModel.uiState.collectAsState()

                    if (showCreatePost) {
                        BackHandler { showCreatePost = false }
                        Tab5aTheme {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                CreatePostScreen(
                                    authorName = state.userName.ifBlank {
                                        state.userEmail.substringBefore("@").ifBlank { "Tab5a User" }
                                    },
                                    authorAvatarUrl = null,
                                    onClose = { showCreatePost = false },
                                    onPostCreated = {
                                        showCreatePost = false
                                        communityFeedViewModel.refresh()
                                        Toast.makeText(this@MainActivity, "Post published!", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    } else if (isVendor && showVendorAnalytics) {
                        BackHandler { showVendorAnalytics = false }
                        VendorAnalyticsScreen(
                            viewModel = vendorAnalyticsViewModel,
                            onBackClick = { showVendorAnalytics = false }
                        )
                    } else if (isVendor && showDishForm) {
                        val menuState by vendorMenuViewModel.uiState.collectAsState()
                        val editingItem = editingItemId?.let { id -> menuState.items.find { it.id == id } }
                        val leaveDishForm = {
                            vendorMenuViewModel.clearFormError()
                            vendorMenuViewModel.clearOptionGroups()
                            showDishForm = false
                            editingItemId = null
                        }
                        LaunchedEffect(editingItem?.id) {
                            if (editingItem != null) {
                                vendorMenuViewModel.loadMenuItemOptions(editingItem.id)
                            } else {
                                vendorMenuViewModel.clearOptionGroups()
                            }
                        }
                        BackHandler(onBack = leaveDishForm)
                        AddEditDishScreen(
                            initialItem = editingItem,
                            categories = menuState.categories,
                            isSubmitting = menuState.isSubmitting,
                            errorMessage = menuState.formErrorMessage,
                            hasEditConflict = menuState.hasEditConflict,
                            onReloadConflict = {
                                leaveDishForm()
                                vendorMenuViewModel.loadMenu(isRefresh = true)
                            },
                            onBackClick = leaveDishForm,
                            onAddCategory = { name, onCreated ->
                                vendorMenuViewModel.createCategory(name, onSuccess = onCreated)
                            },
                            initialOptionGroups = menuState.optionGroups,
                            isLoadingOptions = menuState.isLoadingOptions,
                            onSubmit = { name, description, priceText, category, isAvailable, image, allergens, offerPriceText, offerEndsAtText, dailyBatchLimitText, optionGroups ->
                                if (editingItem == null) {
                                    vendorMenuViewModel.createMenuItem(
                                        name = name,
                                        description = description,
                                        priceText = priceText,
                                        category = category,
                                        isAvailable = isAvailable,
                                        allergens = allergens,
                                        image = image,
                                        offerPriceText = offerPriceText,
                                        offerEndsAtText = offerEndsAtText,
                                        dailyBatchLimitText = dailyBatchLimitText,
                                        optionGroups = optionGroups,
                                        onSuccess = leaveDishForm
                                    )
                                } else {
                                    vendorMenuViewModel.updateMenuItem(
                                        itemId = editingItem.id,
                                        name = name,
                                        description = description,
                                        priceText = priceText,
                                        category = category,
                                        isAvailable = isAvailable,
                                        allergens = allergens,
                                        version = editingItem.version,
                                        image = image,
                                        offerPriceText = offerPriceText,
                                        offerEndsAtText = offerEndsAtText,
                                        dailyBatchLimitText = dailyBatchLimitText,
                                        optionGroups = optionGroups,
                                        onSuccess = leaveDishForm
                                    )
                                }
                            }
                        )
                    } else if (!isVendor && showBecomeVendor) {
                        val leaveOnboarding = {
                            vendorOnboardingViewModel.clearMessages()
                            showBecomeVendor = false
                        }
                        BackHandler(onBack = leaveOnboarding)
                        BecomeVendorScreen(
                            viewModel = vendorOnboardingViewModel,
                            onBackClick = leaveOnboarding,
                            onEnterVendorMode = {
                                showBecomeVendor = false
                                authViewModel.refreshUserRole()
                            }
                        )
                    } else {
                        val cartState by cartViewModel.uiState.collectAsState()
                        CustomerMainShell(
                            authViewModel = authViewModel,
                            onboardingViewModel = vendorOnboardingViewModel,
                            customerHomeViewModel = customerHomeViewModel,
                            kitchenDetailsViewModel = kitchenDetailsViewModel,
                            cartViewModel = cartViewModel,
                            profileViewModel = profileViewModel,
                            communityFeedViewModel = communityFeedViewModel,
                            customerComplaintsViewModel = customerComplaintsViewModel,
                            kitchenReviewsViewModel = kitchenReviewsViewModel,
                            vendorSupportViewModel = vendorSupportViewModel,
                            onOpenCreatePost = { showCreatePost = true },
                            isVendor = isVendor,
                            cartItemCount = if (isVendor) 0 else cartState.cart.itemCount,
                            paymentReturnEvent = paymentReturnEventState,
                            onPaymentReturnConsumed = { paymentReturnEventState = null },
                            orderPushOpenEvent = orderPushOpenEventState,
                            onOrderPushOpenConsumed = { orderPushOpenEventState = null },
                            initialTab = shellTab,
                            onTabChange = { shellTab = it },
                            onBecomeVendorClick = {
                                vendorOnboardingViewModel.clearMessages()
                                showBecomeVendor = true
                            },
                            onEnterVendorMode = { authViewModel.refreshUserRole() },
                            onLogout = {
                                adminIdentityViewModel.clearIdentity()
                                adminUsersViewModel.clear()
                                profileViewModel.reset()
                                signOut()
                            },
                            vendorOrdersContent = { VendorOrdersScreen(viewModel = vendorOrdersViewModel) },
                            customerOrdersViewModel = customerOrdersViewModel,
                            orderTrackingViewModel = orderTrackingViewModel,
                            vendorKitchenContent = { openSettings, onOpenSettingsChange ->
                                val settingsState by vendorKitchenSettingsViewModel.uiState.collectAsState()
                                VendorKitchenTabContent(
                                    openSettings = openSettings,
                                    needsLocationReminder = settingsState.needsLocationReminder,
                                    notificationState = notificationState,
                                    onRefreshNotifications = vendorNotificationsViewModel::loadNotifications,
                                    kitchenName = settingsState.settings?.name?.takeIf { it.isNotBlank() }
                                        ?: state.userName.ifBlank { state.userEmail },
                                    vendorMenuViewModel = vendorMenuViewModel,
                                    vendorKitchenSettingsViewModel = vendorKitchenSettingsViewModel,
                                    onSelectMenu = { onOpenSettingsChange(false) },
                                    onSelectSettings = {
                                        vendorKitchenSettingsViewModel.clearFeedback()
                                        onOpenSettingsChange(true)
                                    },
                                    onAddDishClick = {
                                        vendorMenuViewModel.clearFormError()
                                        editingItemId = null
                                        showDishForm = true
                                    },
                                    onEditDishClick = { item ->
                                        vendorMenuViewModel.clearFormError()
                                        editingItemId = item.id
                                        showDishForm = true
                                    },
                                    onAddCategoryClick = {
                                        vendorMenuViewModel.clearFormError()
                                        showCreateCategory = true
                                    },
                                    onAnalyticsClick = { showVendorAnalytics = true },
                                    onLogout = {
                                        adminIdentityViewModel.clearIdentity()
                                        adminUsersViewModel.clear()
                                        vendorKitchenSettingsViewModel.reset()
                                        vendorNotificationsViewModel.clear()
                                        profileViewModel.reset()
                                        signOut()
                                    }
                                )
                            }
                        )
                    }
                }
            } else if (showForgotPassword) {
                val leaveForgotPassword = {
                    authViewModel.cancelPasswordReset()
                    authViewModel.clearMessages()
                    showForgotPassword = false
                }
                // system Back goes to login instead of closing the app
                BackHandler(onBack = leaveForgotPassword)
                ForgotPasswordScreen(
                    viewModel = authViewModel,
                    onBackToLogin = leaveForgotPassword
                )
            } else if (showSignUp) {
                val leaveSignUp = {
                    authViewModel.clearMessages()
                    showSignUp = false
                }
                BackHandler(onBack = leaveSignUp)
                SignUpScreen(
                    viewModel = authViewModel,
                    onBackToLogin = leaveSignUp
                )
            } else {
                LoginScreen(
                    viewModel = authViewModel,
                    onLoginSuccess = { /* switches to RoleHomeScreen */ },
                    onGoogleSignInClick = { googleSignInLauncher.launch(googleSignInClient.signInIntent) },
                    onSignUpClick = {
                        authViewModel.clearMessages()
                        showSignUp = true
                    },
                    onForgotPasswordClick = {
                        authViewModel.clearMessages()
                        showForgotPassword = true
                    }
                )
            }
        }
    }
}

@Composable
private fun VendorKitchenTabContent(
    openSettings: Boolean,
    needsLocationReminder: Boolean,
    notificationState: com.tab5a.mobile.feature.notifications.VendorNotificationsUiState,
    onRefreshNotifications: () -> Unit,
    kitchenName: String,
    vendorMenuViewModel: VendorMenuViewModel,
    vendorKitchenSettingsViewModel: VendorKitchenSettingsViewModel,
    onSelectMenu: () -> Unit,
    onSelectSettings: () -> Unit,
    onAddDishClick: () -> Unit,
    onEditDishClick: (com.tab5a.mobile.core.network.MenuItemDto) -> Unit,
    onAddCategoryClick: () -> Unit,
    onAnalyticsClick: () -> Unit,
    onLogout: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "My Kitchen",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = Tab5aFieldBackground,
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        VendorSubTabPill(
                            label = "Menu",
                            selected = !openSettings,
                            onClick = onSelectMenu
                        )
                        VendorSubTabPill(
                            label = "Settings",
                            selected = openSettings,
                            onClick = onSelectSettings
                        )
                    }
                }
            }
        }

        VendorRemovalNotificationsCard(
            state = notificationState,
            onRefresh = onRefreshNotifications,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        if (needsLocationReminder && !openSettings) {
            Surface(
                color = Color(0xFFFFF3CD),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onSelectSettings)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF92400E)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Set your kitchen location in Settings so customers can order.",
                        color = Color(0xFF92400E),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (openSettings) {
                VendorKitchenSettingsScreen(
                    viewModel = vendorKitchenSettingsViewModel,
                    onLogout = onLogout
                )
            } else {
                VendorMenuScreen(
                    viewModel = vendorMenuViewModel,
                    kitchenName = kitchenName,
                    onAddDishClick = onAddDishClick,
                    onEditDishClick = onEditDishClick,
                    onAddCategoryClick = onAddCategoryClick,
                    onAnalyticsClick = onAnalyticsClick,
                    onLogoutClick = onLogout
                )
            }
        }
    }
}

@Composable
private fun VendorSubTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) PomegranateRuby else Color.Transparent,
        shape = CircleShape,
        modifier = Modifier
            .height(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Tab5aSurface else Tab5aTextSecondary
            )
        }
    }
}
