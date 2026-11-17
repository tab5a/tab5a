package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AuthUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val userEmail: String = "",
    val userRole: String = "",
    val errorMessage: String? = null
)

// viewmodel for authentication flows (auth-02: email login)
class AuthViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    // auth-02: email and password login
    fun loginWithEmail(email: String, pass: String) {
        val trimmedEmail = email.trim()
        val trimmedPass = pass.trim()

        // field validation
        if (trimmedEmail.isEmpty() || trimmedPass.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isLoading = false,
                    errorMessage = "Please enter email and password"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val result = auth.signInWithEmailAndPassword(trimmedEmail, trimmedPass).await()
                val signedInEmail = try {
                    result.user?.email?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: trimmedEmail

                _uiState.update {
                    it.copy(
                        isLoggedIn = true,
                        isLoading = false,
                        userEmail = signedInEmail,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoggedIn = false,
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Invalid credentials"
                    )
                }
            }
        }
    }

    // auth-03: google sign-in (placeholder for tab-40)
    fun loginWithGoogle(idToken: String) {
        // implemented in tab-40 branch
    }

    // logout helper
    fun logout() {
        try {
            auth.signOut()
        } catch (_: Exception) {
            // ignore sign out failures
        }
        _uiState.value = AuthUiState()
    }
}
