@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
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
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val googleSignInClient: GoogleSignInClient? = null
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    companion object {
        // pattern to validate email format without android framework dependencies
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }

    init {
        // session persistence: restore active session on app startup
        val currentUser = auth.currentUser
        if (currentUser != null) {
            _uiState.update {
                it.copy(
                    isLoggedIn = true,
                    userEmail = currentUser.email ?: ""
                )
            }
        }
    }

    // auth-02: email and password login
    fun loginWithEmail(email: String, pass: String) {
        val trimmedEmail = email.trim()

        // field validation: empty check
        if (trimmedEmail.isEmpty() || pass.isEmpty()) {
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isLoading = false,
                    errorMessage = "Please enter email and password"
                )
            }
            return
        }

        // field validation: email format check
        if (!EMAIL_REGEX.matches(trimmedEmail)) {
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isLoading = false,
                    errorMessage = "Please enter a valid email address"
                )
            }
            return
        }

        // field validation: password must not contain spaces anywhere
        if (pass.contains(" ")) {
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isLoading = false,
                    errorMessage = "Password cannot contain spaces"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                // keep pass as-is without trimming
                val result = auth.signInWithEmailAndPassword(trimmedEmail, pass).await()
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

    // auth-03: google sign-in
    fun loginWithGoogle(idToken: String) {
        if (idToken.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoggedIn = false,
                    isLoading = false,
                    errorMessage = "Invalid Google token"
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null
                )
            }

            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(credential).await()
                val signedInEmail = try {
                    result.user?.email?.takeIf { it.isNotBlank() }
                } catch (_: Exception) {
                    null
                } ?: ""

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
                        errorMessage = e.localizedMessage ?: "Google sign in failed"
                    )
                }
            }
        }
    }

    // logout helper: clears firebase auth and google client cache
    fun logout(client: GoogleSignInClient? = googleSignInClient) {
        try {
            auth.signOut()
            client?.signOut()
        } catch (_: Exception) {
            // ignore sign out failures
        }
        _uiState.value = AuthUiState()
    }
}
