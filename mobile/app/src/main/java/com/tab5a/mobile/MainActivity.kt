@file:Suppress("DEPRECATION")

package com.tab5a.mobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.tab5a.mobile.feature.auth.ui.RoleHomeScreen
import com.tab5a.mobile.feature.auth.ui.SignUpScreen
import com.tab5a.mobile.feature.cart.CartViewModel
import com.tab5a.mobile.feature.cart.ui.CartScreen
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.feature.kitchen.KitchenDetailsViewModel
import com.tab5a.mobile.feature.kitchen.VendorKitchenSettingsViewModel
import com.tab5a.mobile.feature.kitchen.ui.VendorKitchenSettingsScreen
import com.tab5a.mobile.feature.discovery.ui.CustomerMainShell
import com.tab5a.mobile.feature.discovery.ui.PaymentReturnEvent
import com.tab5a.mobile.feature.menu.VendorMenuViewModel
import com.tab5a.mobile.feature.menu.ui.AddEditDishScreen
import com.tab5a.mobile.feature.menu.ui.CreateCategoryScreen
import com.tab5a.mobile.feature.menu.ui.VendorMenuScreen
import com.tab5a.mobile.feature.analytics.VendorAnalyticsViewModel
import com.tab5a.mobile.feature.analytics.ui.VendorAnalyticsScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.onboarding.ui.BecomeVendorScreen
import com.tab5a.mobile.feature.notifications.VendorNotificationsViewModel
import com.tab5a.mobile.feature.notifications.VendorRemovalNotificationsCard
import com.tab5a.mobile.feature.support.CustomerComplaintsViewModel
import com.tab5a.mobile.feature.kitchen.KitchenReviewsViewModel
import com.tab5a.mobile.feature.support.VendorSupportViewModel
import com.tab5a.mobile.feature.support.ui.VendorSupportScreen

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
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handlePaymentReturnIntent(intent)
        setContent {
            val state by authViewModel.uiState.collectAsState()
            var showSignUp by rememberSaveable { mutableStateOf(false) }
            var showForgotPassword by rememberSaveable { mutableStateOf(false) }
            var showBecomeVendor by rememberSaveable { mutableStateOf(false) }
            var showCreateCategory by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(state.isLoggedIn, state.userRole) {
                if (state.isLoggedIn) {
                    showSignUp = false
                    showForgotPassword = false
                    if (state.userRole.equals("CUSTOMER", ignoreCase = true)) {
                        cartViewModel.loadCart()
                    }
                    if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                        vendorNotificationsViewModel.loadNotifications()
                    } else {
                        vendorNotificationsViewModel.clear()
                    }
                } else {
                    showBecomeVendor = false
                    showCreateCategory = false
                    vendorOnboardingViewModel.reset()
                    cartViewModel.reset()
                    vendorNotificationsViewModel.clear()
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
                            authViewModel.logout()
                        }
                    )
                } else if (state.userRole.equals("VENDOR", ignoreCase = true)) {
                    var showDishForm by rememberSaveable { mutableStateOf(false) }
                    var showVendorAnalytics by rememberSaveable { mutableStateOf(false) }
                    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
                    val menuState by vendorMenuViewModel.uiState.collectAsState()
                    val notificationState by vendorNotificationsViewModel.uiState.collectAsState()
                    val editingItem = editingItemId?.let { id -> menuState.items.find { it.id == id } }

                    if (showVendorAnalytics) {
                        BackHandler { showVendorAnalytics = false }
                        VendorAnalyticsScreen(
                            viewModel = vendorAnalyticsViewModel,
                            onBackClick = { showVendorAnalytics = false }
                        )
                    } else if (showDishForm) {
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
                    } else {
                        var vendorTab by rememberSaveable { mutableStateOf("MENU") }
                        val settingsState by vendorKitchenSettingsViewModel.uiState.collectAsState()

                        Scaffold(
                            bottomBar = {
                                NavigationBar(containerColor = Color.White) {
                                    NavigationBarItem(
                                        selected = vendorTab == "MENU",
                                        onClick = { vendorTab = "MENU" },
                                        icon = { Icon(Icons.Default.Menu, contentDescription = "Menu") },
                                        label = { Text("Menu") }
                                    )
                                    NavigationBarItem(
                                        selected = vendorTab == "SETTINGS",
                                        onClick = {
                                            vendorKitchenSettingsViewModel.clearFeedback()
                                            vendorTab = "SETTINGS"
                                        },
                                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") }
                                    )
                                    NavigationBarItem(
                                        selected = vendorTab == "SUPPORT",
                                        onClick = { vendorTab = "SUPPORT" },
                                        icon = { Icon(Icons.Default.Info, contentDescription = "Support") },
                                        label = { Text("Support") }
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                VendorRemovalNotificationsCard(
                                    state = notificationState,
                                    onRefresh = vendorNotificationsViewModel::loadNotifications,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                                if (settingsState.needsLocationReminder && vendorTab != "SETTINGS") {
                                    Surface(
                                        color = Color(0xFFFFF3CD),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { vendorTab = "SETTINGS" }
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
                                    if (vendorTab == "SETTINGS") {
                                        VendorKitchenSettingsScreen(viewModel = vendorKitchenSettingsViewModel)
                                    } else if (vendorTab == "SUPPORT") {
                                        VendorSupportScreen(viewModel = vendorSupportViewModel)
                                    } else {
                                        VendorMenuScreen(
                                            viewModel = vendorMenuViewModel,
                                            kitchenName = settingsState.settings?.name?.takeIf { it.isNotBlank() }
                                                ?: state.userName.ifBlank { state.userEmail },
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
                                            onAnalyticsClick = { showVendorAnalytics = true }
                                        )
                                    }
                                }
                            }
                        }
                    }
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
                            authViewModel.logout()
                        }
                    )
                } else if (showBecomeVendor) {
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
                        cartItemCount = cartState.cart.itemCount,
                        paymentReturnEvent = paymentReturnEventState,
                        customerComplaintsViewModel = customerComplaintsViewModel,
                        kitchenReviewsViewModel = kitchenReviewsViewModel,
                        onPaymentReturnConsumed = { paymentReturnEventState = null },
                        onBecomeVendorClick = {
                            vendorOnboardingViewModel.clearMessages()
                            showBecomeVendor = true
                        },
                        onEnterVendorMode = { authViewModel.refreshUserRole() },
                        onLogout = {
                            adminIdentityViewModel.clearIdentity()
                            adminUsersViewModel.clear()
                            authViewModel.logout()
                        }
                    )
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
                SignUpScreen(
                    viewModel = authViewModel,
                    onBackToLogin = {
                        authViewModel.clearMessages()
                        showSignUp = false
                    }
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
