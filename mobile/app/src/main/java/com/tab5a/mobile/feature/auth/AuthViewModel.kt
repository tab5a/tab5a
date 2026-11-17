package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AuthUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val userEmail: String = "",
    val userRole: String = "",
    val errorMessage: String? = null
)

/**
 * Placeholder ViewModel for Auth
 * Assigned to: Jana / Noor (AUTH-01, AUTH-02, AUTH-03)
 */
class AuthViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    // TODO: Add signInWithEmail, signUpWithEmail, and syncWithBackend calls
}
