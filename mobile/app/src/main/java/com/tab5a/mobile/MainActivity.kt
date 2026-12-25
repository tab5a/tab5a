@file:Suppress("DEPRECATION")

package com.tab5a.mobile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.tab5a.mobile.core.network.MediaUrlResolver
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.tab5a.mobile.feature.kitchen.ui.KitchenDetailsScreen
import com.tab5a.mobile.feature.kitchen.ui.VendorKitchenShell
import com.tab5a.mobile.feature.kitchen.ui.VendorKitchenTab
import com.tab5a.mobile.feature.kitchen.ui.VendorKitchenSettingsScreen
import com.tab5a.mobile.feature.kitchen.ui.VendorOrdersSubTab
import com.tab5a.mobile.feature.donations.DonationSource
import com.tab5a.mobile.feature.donations.VendorDonationsViewModel
import com.tab5a.mobile.feature.donations.ui.PostDonationScreen
import com.tab5a.mobile.feature.donations.ui.Tab5aBzyadaScreen
import com.tab5a.mobile.feature.discovery.ui.CustomerMainShell
import com.tab5a.mobile.feature.discovery.ui.MainShellTab
import com.tab5a.mobile.feature.discovery.ui.PaymentReturnEvent
import com.tab5a.mobile.feature.discovery.ui.PostDeepLinkEvent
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
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.profile.ui.AvatarPreviewShape
import com.tab5a.mobile.feature.profile.ui.AvatarViewerDialog
import com.tab5a.mobile.feature.profile.ui.PickedAvatarData
import com.tab5a.mobile.feature.profile.ui.rememberGalleryAvatarPicker
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.feature.support.VendorSupportViewModel
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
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
    private val vendorDonationsViewModel: VendorDonationsViewModel by viewModels()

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
    private var postDeepLinkEventState by mutableStateOf<PostDeepLinkEvent?>(null)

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
        orderPushOpenEventState = OrderPushOpenEvent(
            orderId = push.orderId,
            isNewOrderForVendor = push.type.equals("NEW_ORDER", ignoreCase = true)
        )
    }

    private fun handlePaymentReturnIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "tab5a" && uri.host == "payment-return") {
            val success = uri.getQueryParameter("success")?.equals("true", ignoreCase = true) == true
            val orderId = uri.getQueryParameter("orderId")?.toLongOrNull()
            paymentReturnEventState = PaymentReturnEvent(success = success, orderId = orderId)
        }
    }

    private fun handlePostDeepLinkIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "tab5a" && uri.host == "community") {
            val segments = uri.pathSegments.orEmpty()
            if (segments.size >= 2 && segments[0] == "posts") {
                val postId = segments[1].toLongOrNull() ?: return
                postDeepLinkEventState = PostDeepLinkEvent(postId = postId)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handlePaymentReturnIntent(intent)
        handleOrderPushIntent(intent)
        handlePostDeepLinkIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OrderNotifications.createChannels(this)
        handlePaymentReturnIntent(intent)
        if (savedInstanceState == null) {
            handleOrderPushIntent(intent)
            handlePostDeepLinkIntent(intent)
        }
        setContent {
            val state by authViewModel.uiState.collectAsState()
            var showSignUp by rememberSaveable { mutableStateOf(false) }
            var showForgotPassword by rememberSaveable { mutableStateOf(false) }
            var showBecomeVendor by rememberSaveable { mutableStateOf(false) }
            // the main shell's tab, kept here because add dish, new post and the like replace the shell while open
            var shellTab by rememberSaveable { mutableStateOf<MainShellTab?>(null) }
            var vendorKitchenTab by rememberSaveable { mutableStateOf(VendorKitchenTab.MENU) }
            var vendorOrdersSubTab by rememberSaveable { mutableStateOf(VendorOrdersSubTab.ACTIVE) }
            var isCustomerPreviewMode by rememberSaveable { mutableStateOf(false) }
            var showCreateCategory by rememberSaveable { mutableStateOf(false) }
            var showCreatePost by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(state.isLoggedIn, state.userRole) {
                if (state.isLoggedIn) {
                    showSignUp = false
                    showForgotPassword = false
                    if (state.userRole.equals("CUSTOMER", ignoreCase = true) ||
                        state.userRole.equals("VENDOR", ignoreCase = true)
                    ) {
                        cartViewModel.loadCart()
                        profileViewModel.loadIfNeeded()
                    }
                    if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                        vendorKitchenSettingsViewModel.loadSettings()
                    }
                    // ORD-06 (TAB-328): this phone gets order pushes for whoever is signed in
                    if (state.userRole.isNotBlank()) {
                        PushTokens.registerCurrent()
                        askForNotifications()
                    }
                    if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                        vendorNotificationsViewModel.loadNotifications()
                        vendorOrdersViewModel.load()
                    } else {
                        vendorNotificationsViewModel.clear()
                        vendorOrdersViewModel.reset()
                        vendorAnalyticsViewModel.reset()
                        vendorDonationsViewModel.reset()
                        isCustomerPreviewMode = false
                    }
                } else {
                    showBecomeVendor = false
                    showCreateCategory = false
                    showCreatePost = false
                    shellTab = null
                    vendorKitchenTab = VendorKitchenTab.MENU
                    vendorOrdersSubTab = VendorOrdersSubTab.ACTIVE
                    isCustomerPreviewMode = false
                    vendorOnboardingViewModel.reset()
                    cartViewModel.reset()
                    profileViewModel.reset()
                    communityFeedViewModel.reset()
                    vendorMenuViewModel.reset()
                    vendorKitchenSettingsViewModel.reset()
                    vendorNotificationsViewModel.clear()
                    vendorOrdersViewModel.reset()
                    vendorAnalyticsViewModel.reset()
                    vendorDonationsViewModel.reset()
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
                    var showDonationForm by rememberSaveable { mutableStateOf(false) }
                    var previewKitchenId by rememberSaveable { mutableStateOf<Long?>(null) }
                    var showVendorAnalytics by rememberSaveable { mutableStateOf(false) }
                    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
                    val notificationState by vendorNotificationsViewModel.uiState.collectAsState()

                    if (showCreatePost) {
                        val profileState by profileViewModel.uiState.collectAsState()
                        val authorProfile = profileState.profile
                        BackHandler { showCreatePost = false }
                        Tab5aTheme {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                CreatePostScreen(
                                    authorName = authorProfile?.name?.takeIf { it.isNotBlank() }
                                        ?: state.userName.ifBlank {
                                            state.userEmail.substringBefore("@").ifBlank { "tabخa User" }
                                        },
                                    authorAvatarUrl = MediaUrlResolver.resolve(authorProfile?.profileImageUrl),
                                    onClose = { showCreatePost = false },
                                    onPostCreated = {
                                        showCreatePost = false
                                        communityFeedViewModel.refresh()
                                        profileViewModel.refreshAfterPostCreated()
                                        Toast.makeText(this@MainActivity, "Post published!", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    } else if (isVendor && showDonationForm) {
                        val menuState by vendorMenuViewModel.uiState.collectAsState()
                        val leaveDonationForm = {
                            vendorDonationsViewModel.clearFormError()
                            showDonationForm = false
                        }
                        BackHandler(onBack = leaveDonationForm)
                        PostDonationScreen(
                            viewModel = vendorDonationsViewModel,
                            menuItems = menuState.items,
                            onBackClick = leaveDonationForm,
                            onSaved = {
                                showDonationForm = false
                            }
                        )
                    } else if (isVendor && previewKitchenId != null) {
                        val kid = previewKitchenId!!
                        BackHandler { previewKitchenId = null }
                        Tab5aTheme {
                            KitchenDetailsScreen(
                                kitchenId = kid,
                                viewModel = kitchenDetailsViewModel,
                                onBack = { previewKitchenId = null },
                                onAddToCart = { _, onAdded -> onAdded() },
                                isAddingToCart = false,
                                reviewsViewModel = kitchenReviewsViewModel,
                                showTopBar = true,
                                isOwnKitchen = true,
                                onManageKitchen = { previewKitchenId = null }
                            )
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
                            onSubmit = { name, description, priceText, category, isAvailable, image, allergens, offerPriceText, offerEndsAtText, dailyBatchLimitText, optionGroups, costPriceText ->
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
                                        costPriceText = costPriceText,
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
                                        costPriceText = costPriceText,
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
                        val shellVendorSettingsState by vendorKitchenSettingsViewModel.uiState.collectAsState()
                        val shellProfileState by profileViewModel.uiState.collectAsState()
                        val ownedKitchenId = shellVendorSettingsState.settings?.id
                            ?: shellProfileState.profile?.ownedKitchen?.id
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
                            cartItemCount = cartState.cart.itemCount,
                            paymentReturnEvent = paymentReturnEventState,
                            onPaymentReturnConsumed = { paymentReturnEventState = null },
                            orderPushOpenEvent = orderPushOpenEventState,
                            onOrderPushOpenConsumed = { orderPushOpenEventState = null },
                            postDeepLinkEvent = postDeepLinkEventState,
                            onPostDeepLinkConsumed = { postDeepLinkEventState = null },
                            initialTab = shellTab,
                            onTabChange = { shellTab = it },
                            isCustomerPreviewMode = isCustomerPreviewMode,
                            onEnterCustomerMode = { isCustomerPreviewMode = true },
                            onExitCustomerPreviewMode = { isCustomerPreviewMode = false },
                            ownedKitchenId = ownedKitchenId,
                            onVendorOrderPushOpen = {
                                vendorKitchenTab = VendorKitchenTab.ORDERS
                                vendorOrdersSubTab = VendorOrdersSubTab.ACTIVE
                                vendorOrdersViewModel.refresh()
                            },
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
                            vendorOrdersContent = {
                                VendorOrdersScreen(
                                    viewModel = vendorOrdersViewModel,
                                    selectedSubTab = vendorOrdersSubTab,
                                    onSelectSubTab = { vendorOrdersSubTab = it }
                                )
                            },
                            customerOrdersViewModel = customerOrdersViewModel,
                            orderTrackingViewModel = orderTrackingViewModel,
                            vendorKitchenContent = { openSettings, onOpenSettingsChange, onOpenCommunity ->
                                val settingsState by vendorKitchenSettingsViewModel.uiState.collectAsState()
                                val ordersState by vendorOrdersViewModel.uiState.collectAsState()
                                val profileState by profileViewModel.uiState.collectAsState()
                                val settings = settingsState.settings
                                val resolvedKitchenName = settings?.name?.takeIf { it.isNotBlank() }
                                    ?: state.userName.ifBlank { state.userEmail }
                                val resolvedKitchenId = settings?.id ?: profileState.profile?.ownedKitchen?.id
                                val isVerified = profileState.profile?.isVerified == true
                                val handleLogout = {
                                    adminIdentityViewModel.clearIdentity()
                                    adminUsersViewModel.clear()
                                    vendorKitchenSettingsViewModel.reset()
                                    vendorNotificationsViewModel.clear()
                                    profileViewModel.reset()
                                    signOut()
                                }

                                var showKitchenPhotoDialog by rememberSaveable { mutableStateOf(false) }
                                var pendingKitchenPhoto by remember { mutableStateOf<PickedAvatarData?>(null) }
                                val launchKitchenPhotoPicker = rememberGalleryAvatarPicker(
                                    cropSquare = false,
                                    onPicked = { picked ->
                                        pendingKitchenPhoto = picked
                                        showKitchenPhotoDialog = true
                                    },
                                    onError = { msg ->
                                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                    }
                                )
                                val openKitchenPhotoFlow = {
                                    if (settings?.imageUrl.isNullOrBlank()) {
                                        launchKitchenPhotoPicker()
                                    } else {
                                        showKitchenPhotoDialog = true
                                    }
                                }
                                val propagateKitchenPhotoChange = {
                                    customerHomeViewModel.loadPopularKitchens(isRefresh = true)
                                    profileViewModel.loadProfileAndActiveSegment(isRefresh = true)
                                    if (resolvedKitchenId != null) {
                                        kitchenDetailsViewModel.open(resolvedKitchenId)
                                    }
                                }

                                if (openSettings) {
                                    BackHandler { onOpenSettingsChange(false) }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Tab5aBackground)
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
                                                        IconButton(onClick = { onOpenSettingsChange(false) }) {
                                                            Icon(
                                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                                contentDescription = "Back to My Kitchen",
                                                                tint = Tab5aTextPrimary
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = "Kitchen Settings",
                                                        fontSize = 18.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Tab5aTextPrimary
                                                    )
                                                }
                                                HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
                                            }
                                        }
                                        Box(modifier = Modifier.weight(1f)) {
                                            VendorKitchenSettingsScreen(
                                                viewModel = vendorKitchenSettingsViewModel,
                                                onLogout = handleLogout
                                            )
                                        }
                                    }
                                } else {
                                    VendorKitchenShell(
                                        kitchenName = resolvedKitchenName,
                                        kitchenImageUrl = settings?.imageUrl,
                                        availability = ordersState.availability,
                                        selectedTab = vendorKitchenTab,
                                        activeOrdersCount = ordersState.activeCount,
                                        onSelectTab = { vendorKitchenTab = it },
                                        onEnterCustomerMode = { isCustomerPreviewMode = true },
                                        onPollLiveOrders = { vendorOrdersViewModel.refresh() },
                                        onKitchenPhotoClick = openKitchenPhotoFlow
                                    ) { activeTab ->
                                        when (activeTab) {
                                            VendorKitchenTab.MENU -> VendorMenuScreen(
                                                viewModel = vendorMenuViewModel,
                                                kitchenName = resolvedKitchenName,
                                                kitchenBio = settings?.bio,
                                                kitchenImageUrl = settings?.imageUrl,
                                                isVerified = isVerified,
                                                availability = ordersState.availability,
                                                isUpdatingAvailability = ordersState.isUpdatingAvailability,
                                                activeOrdersCount = ordersState.activeCount,
                                                opensAt = settings?.opensAt ?: ordersState.availability?.opensAt,
                                                closesAt = settings?.closesAt ?: ordersState.availability?.closesAt,
                                                isSavingHours = settingsState.isSaving,
                                                notificationState = notificationState,
                                                needsLocationReminder = settingsState.needsLocationReminder,
                                                onRefreshNotifications = vendorNotificationsViewModel::loadNotifications,
                                                onToggleTakingOrders = vendorOrdersViewModel::toggleTakingOrders,
                                                onPreviewKitchen = {
                                                    if (resolvedKitchenId != null) {
                                                        previewKitchenId = resolvedKitchenId
                                                    } else {
                                                        Toast.makeText(
                                                            this@MainActivity,
                                                            "Kitchen profile is still loading.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                onOpenCommunity = onOpenCommunity,
                                                onOpenSettings = {
                                                    vendorKitchenSettingsViewModel.clearFeedback()
                                                    onOpenSettingsChange(true)
                                                },
                                                onOpenActiveOrders = {
                                                    vendorOrdersSubTab = VendorOrdersSubTab.ACTIVE
                                                    vendorKitchenTab = VendorKitchenTab.ORDERS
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
                                                onSaveHours = { opens, closes, onDone ->
                                                    vendorKitchenSettingsViewModel.saveHours(
                                                        opensAtText = opens,
                                                        closesAtText = closes,
                                                        onSuccess = {
                                                            vendorOrdersViewModel.refresh()
                                                            onDone(null)
                                                        },
                                                        onError = { err -> onDone(err) }
                                                    )
                                                },
                                                onRefreshLiveOrders = { vendorOrdersViewModel.refresh() },
                                                onKitchenPhotoClick = openKitchenPhotoFlow
                                            )

                                            VendorKitchenTab.ORDERS -> VendorOrdersScreen(
                                                viewModel = vendorOrdersViewModel,
                                                selectedSubTab = vendorOrdersSubTab,
                                                onSelectSubTab = { vendorOrdersSubTab = it }
                                            )

                                            VendorKitchenTab.ANALYTICS -> VendorAnalyticsScreen(
                                                viewModel = vendorAnalyticsViewModel,
                                                showTopBar = false,
                                                onOpenMenuToSetCosts = { vendorKitchenTab = VendorKitchenTab.MENU }
                                            )

                                            VendorKitchenTab.BZYADA -> Tab5aBzyadaScreen(
                                                viewModel = vendorDonationsViewModel,
                                                onDonateExtraClick = {
                                                    vendorDonationsViewModel.startNewDraft(DonationSource.CUSTOM)
                                                    showDonationForm = true
                                                },
                                                onQuickDonateFromMenuClick = {
                                                    vendorDonationsViewModel.startNewDraft(DonationSource.MENU)
                                                    showDonationForm = true
                                                },
                                                onEditDonation = { batch ->
                                                    vendorDonationsViewModel.startEditDraft(batch)
                                                    showDonationForm = true
                                                }
                                            )
                                        }
                                    }
                                }

                                if (showKitchenPhotoDialog || pendingKitchenPhoto != null) {
                                    AvatarViewerDialog(
                                        displayName = resolvedKitchenName,
                                        imageUrl = settings?.imageUrl,
                                        pendingAvatar = pendingKitchenPhoto,
                                        isOwnProfile = true,
                                        isUploading = settingsState.isUploadingPhoto,
                                        photoLabel = "kitchen photo",
                                        cropShape = AvatarPreviewShape.BANNER,
                                        pendingHint = "Preview of how your photo frames on Home & your storefront.",
                                        removeConfirmMessage = "Your kitchen will show the default gradient banner until you upload a new photo.",
                                        onDismiss = {
                                            if (!settingsState.isUploadingPhoto) {
                                                pendingKitchenPhoto = null
                                                showKitchenPhotoDialog = false
                                            }
                                        },
                                        onChangePhotoClick = launchKitchenPhotoPicker,
                                        onConfirmPending = { picked ->
                                            vendorKitchenSettingsViewModel.uploadPhoto(
                                                bytes = picked.bytes,
                                                fileName = picked.fileName,
                                                mimeType = picked.mimeType,
                                                onSuccess = {
                                                    pendingKitchenPhoto = null
                                                    showKitchenPhotoDialog = false
                                                    propagateKitchenPhotoChange()
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Kitchen photo updated",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                onError = { err ->
                                                    Toast.makeText(this@MainActivity, err, Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        },
                                        onCancelPending = {
                                            pendingKitchenPhoto = null
                                            if (settings?.imageUrl.isNullOrBlank()) {
                                                showKitchenPhotoDialog = false
                                            }
                                        },
                                        onRemovePhotoClick = {
                                            vendorKitchenSettingsViewModel.removePhoto(
                                                onSuccess = {
                                                    pendingKitchenPhoto = null
                                                    showKitchenPhotoDialog = false
                                                    propagateKitchenPhotoChange()
                                                    Toast.makeText(
                                                        this@MainActivity,
                                                        "Kitchen photo removed",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                },
                                                onError = { err ->
                                                    Toast.makeText(this@MainActivity, err, Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        }
                                    )
                                }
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
