@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.gson.JsonParser
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import retrofit2.HttpException

data class AuthUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val isResolvingRole: Boolean = false,
    val userEmail: String = "",
    val userName: String = "",
    val userRole: String = "",
    val roleResolutionErrorMessage: String? = null,
    val errorMessage: String? = null,
    val isEmailVerified: Boolean = false,
    val warningMessage: String? = null,
    val infoMessage: String? = null
)

// viewmodel for authentication flows (auth-02: email login)
class AuthViewModel(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val googleSignInClient: GoogleSignInClient? = null,
    private val authRepository: AuthRepository = AuthRepository(ApiClient.authApi)
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    companion object {
        // pattern to validate email format without android framework dependencies
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        // invisible format/bidi characters and line breaks often injected by mobile keyboards or paste
        private val INVISIBLE_EMAIL_CHARS = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\uFEFF\\r\\n]")

        // same text whether or not the account exists, so the form cannot be used to find out who has an account
        private const val RESET_EMAIL_SENT_MESSAGE =
            "If an account exists for this email, we sent a link to reset your password."

        private const val SYNC_FAILED_MESSAGE =
            "We could not finish setting up your account. We will try again next time you open the app."

        private const val SYNC_CONFLICT_MESSAGE =
            "This email is already registered under a different sign-in. Verify your email and tap Retry, or sign out and use your original sign-in method."

        private const val SYNC_UNAUTHORIZED_MESSAGE =
            "Your session expired. Please sign out and sign in again."

        internal fun sanitizeEmail(raw: String): String = raw
            .replace(INVISIBLE_EMAIL_CHARS, "")
            .trim { it.isWhitespace() || it.category == CharCategory.SPACE_SEPARATOR }
    }

    init {
        // session persistence: restore active session on app startup
        val currentUser = auth.currentUser
        if (currentUser != null) {
            _uiState.update {
                it.copy(
                    isLoggedIn = true,
                    isResolvingRole = true,
                    userEmail = currentUser.email ?: "",
                    userName = currentUser.displayName ?: "",
                    isEmailVerified = currentUser.isEmailVerified
                )
            }
            // auth-06: retry the backend sync in case an earlier one failed (silent when offline)
            viewModelScope.launch { syncWithBackend(currentUser, showFailure = false) }
        }
    }

    // auth-06: make sure the backend has a user record for this Firebase user.
    // never throws: a failed sync must not undo a successful login.
    private suspend fun syncWithBackend(
        user: FirebaseUser,
        name: String? = null,
        showFailure: Boolean = true
    ) {
        _uiState.update {
            it.copy(isResolvingRole = true, roleResolutionErrorMessage = null)
        }
        try {
            val response = authRepository.syncUser(name ?: user.displayName)
            _uiState.update {
                it.copy(
                    userRole = response.role,
                    userName = response.name.ifBlank { it.userName },
                    roleResolutionErrorMessage = null
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            val status = e.code()
            val message = when (status) {
                409 -> SYNC_CONFLICT_MESSAGE
                403 -> parseErrorBodyMessage(e) ?: "This account cannot access Tab5a."
                401 -> SYNC_UNAUTHORIZED_MESSAGE
                else -> SYNC_FAILED_MESSAGE
            }
            val isPermanent = status == 409 || status == 403 || status == 401
            if (showFailure || isPermanent) {
                _uiState.update { it.copy(roleResolutionErrorMessage = message) }
            }
        } catch (_: Exception) {
            if (showFailure) {
                _uiState.update {
                    it.copy(
                        roleResolutionErrorMessage = SYNC_FAILED_MESSAGE
                    )
                }
            }
        } finally {
            _uiState.update { it.copy(isResolvingRole = false) }
        }
    }

    private fun parseErrorBodyMessage(ex: HttpException): String? = runCatching {
        val raw = ex.response()?.errorBody()?.string() ?: return@runCatching null
        val obj = JsonParser.parseString(raw).asJsonObject
        (obj.get("message") ?: obj.get("error"))
            ?.takeIf { !it.isJsonNull }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    // auth-02: email and password login
    fun loginWithEmail(email: String, pass: String) {
        val trimmedEmail = sanitizeEmail(email)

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
                        isResolvingRole = true,
                        userRole = "",
                        isLoading = false,
                        userEmail = signedInEmail,
                        errorMessage = null
                    )
                }

                // auth-06: create/fetch the backend user record
                result.user?.let { syncWithBackend(it) }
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
                        isResolvingRole = true,
                        userRole = "",
                        isLoading = false,
                        userEmail = signedInEmail,
                        errorMessage = null
                    )
                }

                // auth-06: create/fetch the backend user record (no name: the backend uses the Google profile name)
                result.user?.let { syncWithBackend(it) }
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

    // auth-03: the google account picker failed (not cancelled), show the reason on the login screen
    fun onGoogleSignInFailed(message: String) {
        _uiState.update {
            it.copy(isLoggedIn = false, isLoading = false, errorMessage = message)
        }
    }

    // the running reset request, kept so leaving the reset screen can cancel it
    private var passwordResetJob: Job? = null

    // auth-04: send the password reset email (firebase sends the email and hosts the reset page)
    fun sendPasswordReset(email: String) {
        // a request is already running: ignore double taps / keyboard "Done" so only one email is sent
        if (_uiState.value.isLoading) return

        val trimmedEmail = sanitizeEmail(email)

        val validationError = when {
            trimmedEmail.isEmpty() -> "Please enter your email address"
            !EMAIL_REGEX.matches(trimmedEmail) -> "Please enter a valid email address"
            else -> null
        }
        if (validationError != null) {
            _uiState.update {
                it.copy(isLoading = false, errorMessage = validationError, infoMessage = null)
            }
            return
        }

        passwordResetJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, errorMessage = null, infoMessage = null)
            }
            try {
                auth.sendPasswordResetEmail(trimmedEmail).await()
                _uiState.update {
                    it.copy(isLoading = false, infoMessage = RESET_EMAIL_SENT_MESSAGE)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthInvalidUserException) {
                // no account for this email: answer exactly like a success
                _uiState.update {
                    it.copy(isLoading = false, infoMessage = RESET_EMAIL_SENT_MESSAGE)
                }
            } catch (_: FirebaseTooManyRequestsException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Too many reset requests. Please wait a few minutes and try again."
                    )
                }
            } catch (_: FirebaseNetworkException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Network error. Please check your internet connection and try again."
                    )
                }
            } catch (_: Exception) {
                // fixed text instead of the raw firebase message
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Could not send the reset email. Please try again."
                    )
                }
            }
        }
    }

    // called when the user leaves the reset screen: stop the request and release the loading flag
    // so the login screen never shows a spinner or an error that belongs to the reset screen
    fun cancelPasswordReset() {
        if (passwordResetJob?.isActive == true) {
            passwordResetJob?.cancel()
            _uiState.update { it.copy(isLoading = false) }
        }
        passwordResetJob = null
    }

    // clears the banners when the user moves between the login, sign up and reset screens
    fun clearMessages() {
        _uiState.update {
            it.copy(errorMessage = null, warningMessage = null, infoMessage = null)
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
        val trimmedEmail = sanitizeEmail(email)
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
                        isResolvingRole = true,
                        userRole = "",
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

                // the account exists now, so stop the spinner before the (slower) backend sync
                _uiState.update { it.copy(isLoading = false) }

                // auth-06: create the backend user record with the name from the form
                syncWithBackend(user, trimmedName)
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

    // vend-06 (TAB-168): refresh backend user role (e.g., CUSTOMER -> VENDOR after approval)
    // Also reloads the Firebase user and forces an ID token refresh so newly verified emails
    // or updated claims reach /api/auth/sync instead of reusing a stale cached JWT.
    fun refreshUserRole() {
        val user = auth.currentUser ?: return
        if (_uiState.value.isResolvingRole) return
        viewModelScope.launch {
            _uiState.update { it.copy(isResolvingRole = true, roleResolutionErrorMessage = null) }
            try {
                user.reload().await()
                user.getIdToken(true).await()
                _uiState.update { it.copy(isEmailVerified = user.isEmailVerified) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Continue into syncWithBackend so offline errors surface via the same path
            }
            syncWithBackend(user, showFailure = true)
        }
    }
}
