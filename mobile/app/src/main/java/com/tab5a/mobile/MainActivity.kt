package com.tab5a.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.*
import com.tab5a.mobile.feature.auth.AuthViewModel
import com.tab5a.mobile.feature.auth.ui.LoginScreen
import com.tab5a.mobile.feature.auth.ui.RoleHomeScreen
import com.tab5a.mobile.feature.auth.ui.SignUpScreen

class MainActivity : ComponentActivity() {
    private val authViewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by authViewModel.uiState.collectAsState()
            var showSignUp by remember { mutableStateOf(false) }

            if (state.isLoggedIn) {
                RoleHomeScreen(
                    viewModel = authViewModel,
                    onLogout = { /* stays on login */ }
                )
            } else if (showSignUp) {
                SignUpScreen(
                    viewModel = authViewModel,
                    onBackToLogin = { showSignUp = false }
                )
            } else {
                LoginScreen(
                    viewModel = authViewModel,
                    onLoginSuccess = { /* switches to RoleHomeScreen */ },
                    onSignUpClick = { showSignUp = true }
                )
            }
        }
    }
}
