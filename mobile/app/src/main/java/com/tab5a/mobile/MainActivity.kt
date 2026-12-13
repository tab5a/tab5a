@file:Suppress("DEPRECATION")

package com.tab5a.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.ApiException
import com.tab5a.mobile.feature.admin.applications.AdminVendorApplicationsViewModel
import com.tab5a.mobile.feature.admin.applications.ui.AdminVendorApplicationsScreen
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
import com.tab5a.mobile.feature.discovery.ui.CustomerMainShell
import com.tab5a.mobile.feature.menu.VendorMenuViewModel
import com.tab5a.mobile.feature.menu.ui.AddEditDishScreen
import com.tab5a.mobile.feature.menu.ui.CreateCategoryScreen
import com.tab5a.mobile.feature.menu.ui.VendorMenuScreen
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.onboarding.ui.BecomeVendorScreen

class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()
    private val vendorMenuViewModel: VendorMenuViewModel by viewModels()
    private val vendorOnboardingViewModel: VendorOnboardingViewModel by viewModels()
    private val adminIdentityViewModel: AdminIdentityViewModel by viewModels()
    private val adminUsersViewModel: AdminUsersViewModel by viewModels()
    private val adminVendorApplicationsViewModel: AdminVendorApplicationsViewModel by viewModels()
    private val cartViewModel: CartViewModel by viewModels()
    private val customerHomeViewModel: CustomerHomeViewModel by viewModels()
    private val kitchenDetailsViewModel: KitchenDetailsViewModel by viewModels()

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by authViewModel.uiState.collectAsState()
            var showSignUp by rememberSaveable { mutableStateOf(false) }
            var showForgotPassword by rememberSaveable { mutableStateOf(false) }
            var showBecomeVendor by rememberSaveable { mutableStateOf(false) }
            var showCart by rememberSaveable { mutableStateOf(false) }
            var showCreateCategory by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(state.isLoggedIn, state.userRole) {
                if (state.isLoggedIn) {
                    showSignUp = false
                    showForgotPassword = false
                    if (state.userRole.equals("CUSTOMER", ignoreCase = true)) {
                        cartViewModel.loadCart()
                    }
                } else {
                    showBecomeVendor = false
                    showCart = false
                    showCreateCategory = false
                    vendorOnboardingViewModel.reset()
                    cartViewModel.reset()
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
                    var editingItemId by rememberSaveable { mutableStateOf<Long?>(null) }
                    val menuState by vendorMenuViewModel.uiState.collectAsState()
                    val editingItem = editingItemId?.let { id -> menuState.items.find { it.id == id } }

                    if (showDishForm) {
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
                            onSubmit = { name, description, priceText, category, isAvailable, image, allergens, offerPriceText, offerEndsAtText, optionGroups ->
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
                                        optionGroups = optionGroups,
                                        onSuccess = leaveDishForm
                                    )
                                }
                            }
                        )
                    } else {
                        VendorMenuScreen(
                            viewModel = vendorMenuViewModel,
                            kitchenName = state.userName.ifBlank { state.userEmail },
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
                            }
                        )
                    }
                } else if (state.userRole.equals("ADMIN", ignoreCase = true)) {
                    AdminHomeScreen(
                        identityViewModel = adminIdentityViewModel,
                        usersViewModel = adminUsersViewModel,
                        applicationsViewModel = adminVendorApplicationsViewModel,
                        onLogoutClick = {
                            adminIdentityViewModel.clearIdentity()
                            adminUsersViewModel.clear()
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
                } else if (showCart) {
                    BackHandler(onBack = { showCart = false })
                    CartScreen(
                        viewModel = cartViewModel,
                        onBackClick = { showCart = false }
                    )
                } else {
                    CustomerMainShell(
                        authViewModel = authViewModel,
                        onboardingViewModel = vendorOnboardingViewModel,
                        customerHomeViewModel = customerHomeViewModel,
                        kitchenDetailsViewModel = kitchenDetailsViewModel,
                        cartViewModel = cartViewModel,
                        onOpenCartClick = { showCart = true },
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
