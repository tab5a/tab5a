@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.CancellationException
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
    val userName: String = "",
    val userRole: String = "",
    val errorMessage: String? = null,
    val isEmailVerified: Boolean = false,
    val warningMessage: String? = null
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
                    userEmail = currentUser.email ?: "",
                    userName = currentUser.displayName ?: "",
                    isEmailVerified = currentUser.isEmailVerified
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

    // EMAIL SIGNUP (AUTH-01)
    fun signUpWithEmail(email: String, pass: String, name: String) {
        val trimmedEmail = email.trim()
        val trimmedName = name.trim()

        val validationError = when {
            trimmedEmail.isEmpty() || pass.isEmpty() || trimmedName.isEmpty() ->
                "Please enter all required fields"
            !EMAIL_REGEX.matches(trimmedEmail) -> "Please enter a valid email address"
            pass.contains(" ") -> "Password cannot contain spaces"
            pass.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(isLoading = false, errorMessage = validationError) }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, warningMessage = null)
            }

            try {
                val result = auth.createUserWithEmailAndPassword(trimmedEmail, pass).await()
                val user = result.user ?: throw Exception("Failed to create account")

                _uiState.update {
                    it.copy(
                        isLoggedIn = true,
                        userEmail = user.email ?: trimmedEmail,
                        userName = trimmedName,
                        isEmailVerified = user.isEmailVerified
                    )
                }

                // Keep the name on the Firebase profile so it is available later (AUTH-06).
                // Not fatal: the account already exists.
                try {
                    val profile = UserProfileChangeRequest.Builder()
                        .setDisplayName(trimmedName)
                        .build()
                    user.updateProfile(profile).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // ignore, name can be set again later
                }

                val verificationSent = try {
                    user.sendEmailVerification().await()
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }

                if (!verificationSent) {
                    _uiState.update {
                        it.copy(
                            warningMessage =
                                "Verification email could not be sent. You can try again later."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoggedIn = false,
                        errorMessage = e.localizedMessage ?: "Signup failed"
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    // Re-check whether the user has verified their email
    fun refreshEmailVerification() {
        viewModelScope.launch {
            val user = auth.currentUser ?: return@launch

            _uiState.update { it.copy(isLoading = true, warningMessage = null) }
            try {
                user.reload().await()
                val verified = user.isEmailVerified
                _uiState.update {
                    it.copy(
                        isEmailVerified = verified,
                        warningMessage =
                            if (verified) null else "Your email has not been verified yet."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        warningMessage =
                            e.localizedMessage ?: "Could not refresh verification status."
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }
}
