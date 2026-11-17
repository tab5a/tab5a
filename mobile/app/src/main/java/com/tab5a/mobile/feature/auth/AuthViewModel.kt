package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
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

// viewmodel stub: auth-02 and auth-03 (tdd phase)
class AuthViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    // auth-02: email and password login
    fun loginWithEmail(email: String, pass: String) {
        // todo: implement in next commit
        throw NotImplementedError("TODO: implement in next commit")
    }

    // auth-03: google sign-in
    fun loginWithGoogle(idToken: String) {
        // todo: implement in next commit
        throw NotImplementedError("TODO: implement in next commit")
    }

    // logout helper
    fun logout() {
        // todo: implement in next commit
        throw NotImplementedError("TODO: implement in next commit")
    }
}
