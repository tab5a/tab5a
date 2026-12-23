@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GetTokenResult
import com.tab5a.mobile.core.network.AuthSyncResponse
import com.tab5a.mobile.data.repository.AuthRepository
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// acceptance tests for auth-01 (email sign up) and auth-02 (email login)
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var auth: FirebaseAuth
    private lateinit var viewModel: AuthViewModel
    private lateinit var authRepository: AuthRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        auth = mockk(relaxed = true)
        every { auth.currentUser } returns null
        authRepository = mockk(relaxed = true)
        viewModel = AuthViewModel(auth, authRepository = authRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // 1. validation: empty fields should show error message
    @Test
    fun `login with empty fields should show error message`() = runTest {
        viewModel.loginWithEmail("", "")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("Please enter email and password", state.errorMessage)
    }

    // 2. validation: email with internal spaces or invalid format should show error
    @Test
    fun `login with invalid email should show error message`() = runTest {
        viewModel.loginWithEmail("test user@tab5a.com", "secret123")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("Please enter a valid email address", state.errorMessage)
    }

    // 3. validation: password with spaces should show error message
    @Test
    fun `login with spaces in password should show error message`() = runTest {
        viewModel.loginWithEmail("test@tab5a.com", "secret 123")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("Password cannot contain spaces", state.errorMessage)
    }

    // 4. auth-02: successful email login should update state to logged in
    @Test
    fun `successful email login should update isLoggedIn to true`() = runTest {
        val mockTask = mockk<Task<AuthResult>>(relaxed = true)
        val mockResult = mockk<AuthResult>(relaxed = true)

        every { auth.signInWithEmailAndPassword("test@tab5a.com", "secret123") } returns mockTask
        every { mockTask.isComplete } returns true
        every { mockTask.isSuccessful } returns true
        every { mockTask.isCanceled } returns false
        every { mockTask.result } returns mockResult
        every { mockTask.exception } returns null

        viewModel.loginWithEmail("test@tab5a.com", "secret123")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("test@tab5a.com", state.userEmail)
        assertNull(state.errorMessage)
    }

    // 3. auth-02: failed login should show error message
    @Test
    fun `failed email login should set error message`() = runTest {
        val mockTask = mockk<Task<AuthResult>>(relaxed = true)

        every { auth.signInWithEmailAndPassword("test@tab5a.com", "wrong") } returns mockTask
        every { mockTask.isComplete } returns true
        every { mockTask.isSuccessful } returns false
        every { mockTask.isCanceled } returns false
        every { mockTask.result } throws RuntimeException("Invalid credentials")
        every { mockTask.exception } returns RuntimeException("Invalid credentials")

        viewModel.loginWithEmail("test@tab5a.com", "wrong")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertNotNull(state.errorMessage)
    }

    // 4. logout should reset state
    @Test
    fun `logout should reset ui state to logged out`() = runTest {
        viewModel.logout()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("", state.userEmail)
    }

    // 5. auth-03: blank google id token should show error message
    @Test
    fun `login with blank google id token should show error message`() = runTest {
        viewModel.loginWithGoogle("")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("Invalid Google token", state.errorMessage)
    }

    // 6. auth-03: successful google login should update state to logged in
    @Test
    fun `successful google login should update isLoggedIn to true`() = runTest {
        val mockTask = mockk<Task<AuthResult>>(relaxed = true)
        val mockResult = mockk<AuthResult>(relaxed = true)
        val mockUser = mockk<FirebaseUser>(relaxed = true)

        every { mockUser.email } returns "google@tab5a.com"
        every { mockResult.user } returns mockUser
        every { auth.signInWithCredential(any()) } returns mockTask
        every { mockTask.isComplete } returns true
        every { mockTask.isSuccessful } returns true
        every { mockTask.isCanceled } returns false
        every { mockTask.result } returns mockResult
        every { mockTask.exception } returns null

        viewModel.loginWithGoogle("valid-fake-google-token")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("google@tab5a.com", state.userEmail)
        assertNull(state.errorMessage)
    }

    // 7. auth-03: failed google login should set error message
    @Test
    fun `failed google login should set error message`() = runTest {
        val mockTask = mockk<Task<AuthResult>>(relaxed = true)

        every { auth.signInWithCredential(any()) } returns mockTask
        every { mockTask.isComplete } returns true
        every { mockTask.isSuccessful } returns false
        every { mockTask.isCanceled } returns false
        every { mockTask.result } throws RuntimeException("Google sign in failed")
        every { mockTask.exception } returns RuntimeException("Google sign in failed")

        viewModel.loginWithGoogle("bad-token")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertNotNull(state.errorMessage)
    }

    // 8. session persistence: restore active session on init
    @Test
    fun `init should restore logged in session when auth currentUser exists`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        every { mockUser.email } returns "session@tab5a.com"
        every { mockUser.displayName } returns "Session User"
        every { mockUser.isEmailVerified } returns true

        val activeAuth = mockk<FirebaseAuth>(relaxed = true)
        every { activeAuth.currentUser } returns mockUser

        val activeViewModel = AuthViewModel(activeAuth, authRepository = authRepository)

        val state = activeViewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("session@tab5a.com", state.userEmail)
        assertEquals("Session User", state.userName)
        assertTrue(state.isEmailVerified)
    }

    // 9. logout with google client should call signOut on google client
    @Test
    fun `logout with GoogleSignInClient should sign out from google client`() = runTest {
        val mockGoogleClient = mockk<GoogleSignInClient>(relaxed = true)

        viewModel.logout(mockGoogleClient)

        verify { auth.signOut() }
        verify { mockGoogleClient.signOut() }

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertEquals("", state.userEmail)
    }

// Signup tests

    // 1. Empty fields
    @Test
    fun `signup with empty required fields should show error without calling Firebase`() = runTest {
        viewModel.signUpWithEmail("", "", "")

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertFalse(state.isLoggedIn)
        assertEquals("Please enter all required fields", state.errorMessage)

        verify(exactly = 0) {
            auth.createUserWithEmailAndPassword(any(), any())
        }
    }

    // 2. Invalid email
    @Test
    fun `signup with invalid email should show error without calling Firebase`() = runTest {
        viewModel.signUpWithEmail("invalid-email", "Password123", "Nour Ahmed")

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertFalse(state.isLoggedIn)
        assertEquals("Please enter a valid email address", state.errorMessage)

        verify(exactly = 0) {
            auth.createUserWithEmailAndPassword(any(), any())
        }
    }

    // 3. Password containing spaces
    @Test
    fun `signup with password containing spaces should show error without calling Firebase`() = runTest {
        viewModel.signUpWithEmail("test@tab5a.com", "pass word 123", "Nour Ahmed")

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertFalse(state.isLoggedIn)
        assertEquals("Password cannot contain spaces", state.errorMessage)

        verify(exactly = 0) {
            auth.createUserWithEmailAndPassword(any(), any())
        }
    }

    // 4. Password too short
    @Test
    fun `signup with password shorter than 6 characters should show error without calling Firebase`() = runTest {
        viewModel.signUpWithEmail("test@tab5a.com", "123", "Nour Ahmed")

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertFalse(state.isLoggedIn)
        assertEquals("Password must be at least 6 characters", state.errorMessage)

        verify(exactly = 0) {
            auth.createUserWithEmailAndPassword(any(), any())
        }
    }

    // 5. Successful Firebase signup
    @Test
    fun `successful signup should create Firebase account and send verification email`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()

        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "newuser@tab5a.com"
        every { mockUser.isEmailVerified } returns false

        every {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        } returns Tasks.forResult(mockResult)

        every {
            mockUser.updateProfile(any())
        } returns Tasks.forResult<Void>(null)

        every {
            mockUser.sendEmailVerification()
        } returns Tasks.forResult<Void>(null)

        viewModel.signUpWithEmail(
            "newuser@tab5a.com",
            "Secret123",
            "New User"
        )

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertTrue(state.isLoggedIn)
        assertEquals("newuser@tab5a.com", state.userEmail)
        assertEquals("New User", state.userName)
        assertFalse(state.isEmailVerified)
        assertNull(state.errorMessage)
        assertNull(state.warningMessage)
        assertFalse(state.isLoading)

        verify(exactly = 1) {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        }

        verify(exactly = 1) {
            mockUser.sendEmailVerification()
        }
    }

    // 6. Firebase signup failure: email already exists
    @Test
    fun `signup with existing email should show Firebase error`() = runTest {
        val exception = mockk<FirebaseAuthUserCollisionException>(relaxed = true)

        every { exception.message } returns
                "The email address is already in use by another account."

        every { exception.localizedMessage } returns
                "The email address is already in use by another account."
        every {
            auth.createUserWithEmailAndPassword("existing@tab5a.com", "Secret123")
        } returns Tasks.forException(exception)

        viewModel.signUpWithEmail(
            "existing@tab5a.com",
            "Secret123",
            "Existing User"
        )

        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value

        assertFalse(state.isLoggedIn)
        assertNotNull(state.errorMessage)

        verify(exactly = 1) {
            auth.createUserWithEmailAndPassword("existing@tab5a.com", "Secret123")
        }
    }

    // 7. Verification email failure should not undo the account creation
    @Test
    fun `signup should stay logged in with a warning when verification email fails`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()

        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "newuser@tab5a.com"
        every { mockUser.isEmailVerified } returns false
        every {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        } returns Tasks.forResult(mockResult)
        every { mockUser.updateProfile(any()) } returns Tasks.forResult<Void>(null)
        every {
            mockUser.sendEmailVerification()
        } returns Tasks.forException(RuntimeException("mail failed"))

        viewModel.signUpWithEmail("newuser@tab5a.com", "Secret123", "New User")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertNull(state.errorMessage)
        assertNotNull(state.warningMessage)
        assertFalse(state.isLoading)
    }


    // ---- auth-06: user record is created in the backend on first login

    private fun syncResponse(name: String, role: String = "CUSTOMER") = AuthSyncResponse(
        userId = 5L,
        firebaseUid = "uid-1",
        name = name,
        email = "user@tab5a.com",
        role = role,
        emailVerified = false
    )

    // 1. sign up sends the token and the name from the form
    @Test
    fun `successful signup should sync the new user with the backend`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "newuser@tab5a.com"
        every {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        } returns Tasks.forResult(mockResult)
        every { mockUser.updateProfile(any()) } returns Tasks.forResult<Void>(null)
        every { mockUser.sendEmailVerification() } returns Tasks.forResult<Void>(null)
        coEvery { authRepository.syncUser("New User") } returns syncResponse("New User")

        viewModel.signUpWithEmail("newuser@tab5a.com", "Secret123", "New User")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("CUSTOMER", state.userRole)
        assertEquals("New User", state.userName)
        assertNull(state.warningMessage)
        coVerify(exactly = 1) { authRepository.syncUser("New User") }
    }

    // 2. a failed sync must not undo the sign up, the user just gets a warning
    @Test
    fun `signup should stay logged in with a warning when backend sync fails`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "newuser@tab5a.com"
        every {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        } returns Tasks.forResult(mockResult)
        every { mockUser.updateProfile(any()) } returns Tasks.forResult<Void>(null)
        every { mockUser.sendEmailVerification() } returns Tasks.forResult<Void>(null)
        coEvery { authRepository.syncUser(any()) } throws RuntimeException("offline")

        viewModel.signUpWithEmail("newuser@tab5a.com", "Secret123", "New User")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertNull(state.errorMessage)
        assertNotNull(state.roleResolutionErrorMessage)
        assertEquals("", state.userRole)
    }

    // 3. both warnings are kept when the verification email and the sync both fail
    @Test
    fun `signup should keep both warnings when verification email and sync fail`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "newuser@tab5a.com"
        every {
            auth.createUserWithEmailAndPassword("newuser@tab5a.com", "Secret123")
        } returns Tasks.forResult(mockResult)
        every { mockUser.updateProfile(any()) } returns Tasks.forResult<Void>(null)
        every { mockUser.sendEmailVerification() } returns Tasks.forException(RuntimeException("mail failed"))
        coEvery { authRepository.syncUser(any()) } throws RuntimeException("offline")

        viewModel.signUpWithEmail("newuser@tab5a.com", "Secret123", "New User")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.warningMessage)
        assertTrue(state.warningMessage!!.contains("Verification email could not be sent"))
        assertNotNull(state.roleResolutionErrorMessage)
        assertTrue(state.roleResolutionErrorMessage!!.contains("could not finish setting up your account"))
    }

    // 4. email login sends the display name saved at sign up
    @Test
    fun `successful email login should sync the user with the stored display name`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "test@tab5a.com"
        every { mockUser.displayName } returns "Test User"
        every { auth.signInWithEmailAndPassword("test@tab5a.com", "secret123") } returns Tasks.forResult(mockResult)
        coEvery { authRepository.syncUser("Test User") } returns
            syncResponse("Test User", role = "VENDOR")

        viewModel.loginWithEmail("test@tab5a.com", "secret123")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("VENDOR", state.userRole)
        assertNull(state.warningMessage)
        coVerify(exactly = 1) { authRepository.syncUser("Test User") }
    }

    // 5. a failed sync after login keeps the user logged in
    @Test
    fun `email login should stay logged in with a warning when backend sync fails`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "test@tab5a.com"
        every { auth.signInWithEmailAndPassword("test@tab5a.com", "secret123") } returns Tasks.forResult(mockResult)
        coEvery { authRepository.syncUser(any()) } throws RuntimeException("offline")

        viewModel.loginWithEmail("test@tab5a.com", "secret123")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertNull(state.errorMessage)
        assertNotNull(state.roleResolutionErrorMessage)
    }

    // 6. google login syncs too
    @Test
    fun `successful google login should sync the user with the backend`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "google@tab5a.com"
        every { mockUser.displayName } returns "Google User"
        every { auth.signInWithCredential(any()) } returns Tasks.forResult(mockResult)
        coEvery { authRepository.syncUser("Google User") } returns syncResponse("Google User")

        viewModel.loginWithGoogle("valid-fake-google-token")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("CUSTOMER", state.userRole)
        coVerify(exactly = 1) { authRepository.syncUser("Google User") }
    }

    // 7. a restored session retries the sync, and stays quiet if it fails
    @Test
    fun `restored session should retry the sync without showing a warning when it fails`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        every { mockUser.email } returns "session@tab5a.com"
        every { mockUser.displayName } returns "Session User"
        coEvery { authRepository.syncUser(any()) } throws RuntimeException("offline")
        val activeAuth = mockk<FirebaseAuth>(relaxed = true)
        every { activeAuth.currentUser } returns mockUser

        val activeViewModel = AuthViewModel(activeAuth, authRepository = authRepository)
        testScheduler.advanceUntilIdle()

        val state = activeViewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertNull(state.warningMessage)
        coVerify(exactly = 1) { authRepository.syncUser("Session User") }
    }


    // auth-03: a failed google account picker shows an error and keeps the user logged out
    @Test
    fun `google picker failure should show the error message`() = runTest {
        viewModel.onGoogleSignInFailed("Google sign in failed (code 10)")

        val state = viewModel.uiState.value
        assertFalse(state.isLoggedIn)
        assertFalse(state.isLoading)
        assertEquals("Google sign in failed (code 10)", state.errorMessage)
    }


    // ---- auth-04: reset password

    // 1. empty email
    @Test
    fun `reset password with empty email should show error without calling Firebase`() = runTest {
        viewModel.sendPasswordReset("   ")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Please enter your email address", state.errorMessage)
        assertNull(state.infoMessage)
        verify(exactly = 0) { auth.sendPasswordResetEmail(any()) }
    }

    // 2. invalid email format
    @Test
    fun `reset password with invalid email should show error without calling Firebase`() = runTest {
        viewModel.sendPasswordReset("not-an-email")
        testScheduler.advanceUntilIdle()

        assertEquals("Please enter a valid email address", viewModel.uiState.value.errorMessage)
        verify(exactly = 0) { auth.sendPasswordResetEmail(any()) }
    }

    // 3. success: the email is trimmed and a confirmation is shown
    @Test
    fun `reset password should send the email and show a confirmation`() = runTest {
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns Tasks.forResult<Void>(null)

        viewModel.sendPasswordReset("  test@tab5a.com ")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.infoMessage)
        assertNull(state.errorMessage)
        assertFalse(state.isLoading)
        verify(exactly = 1) { auth.sendPasswordResetEmail("test@tab5a.com") }
    }

    // 4. unknown account looks exactly like success (no account enumeration)
    @Test
    fun `reset password for an unknown account should look like a success`() = runTest {
        val exception = mockk<FirebaseAuthInvalidUserException>(relaxed = true)
        every { auth.sendPasswordResetEmail("nobody@tab5a.com") } returns Tasks.forException(exception)

        viewModel.sendPasswordReset("nobody@tab5a.com")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.infoMessage)
        assertNull(state.errorMessage)
        assertFalse(state.isLoading)
    }

    // 5. real failures (network, too many requests) show an error and no confirmation
    @Test
    fun `reset password failure should show the error message`() = runTest {
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns
            Tasks.forException(RuntimeException("A network error occurred"))

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Could not send the reset email. Please try again.", state.errorMessage)
        assertNull(state.infoMessage)
        assertFalse(state.isLoading)
    }

    // 6. banners are cleared when the user moves between screens
    @Test
    fun `clearMessages should remove error, warning and info banners`() = runTest {
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns Tasks.forResult<Void>(null)
        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.infoMessage)

        viewModel.clearMessages()

        val state = viewModel.uiState.value
        assertNull(state.infoMessage)
        assertNull(state.errorMessage)
        assertNull(state.warningMessage)
    }

    // 7. rate limited
    @Test
    fun `reset password rate limited should show a friendly message`() = runTest {
        val exception = mockk<FirebaseTooManyRequestsException>(relaxed = true)
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns Tasks.forException(exception)

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            "Too many reset requests. Please wait a few minutes and try again.",
            state.errorMessage
        )
        assertNull(state.infoMessage)
        assertFalse(state.isLoading)
    }

    // 8. offline
    @Test
    fun `reset password network failure should show a friendly message`() = runTest {
        val exception = mockk<FirebaseNetworkException>(relaxed = true)
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns Tasks.forException(exception)

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(
            "Network error. Please check your internet connection and try again.",
            state.errorMessage
        )
        assertNull(state.infoMessage)
        assertFalse(state.isLoading)
    }

    // 9. a second call while the first is still running is ignored
    @Test
    fun `reset password called twice while in flight should only send one email`() = runTest {
        // a relaxed Task never completes, so the first request stays in flight
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns mockk<Task<Void>>(relaxed = true)

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()

        verify(exactly = 1) { auth.sendPasswordResetEmail("test@tab5a.com") }
    }

    // 10. leaving the reset screen releases the loading flag
    @Test
    fun `cancelPasswordReset should stop the request and reset loading`() = runTest {
        every { auth.sendPasswordResetEmail("test@tab5a.com") } returns mockk<Task<Void>>(relaxed = true)

        viewModel.sendPasswordReset("test@tab5a.com")
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoading)

        viewModel.cancelPasswordReset()
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertNull(state.infoMessage)
    }

    @Test
    fun `loginWithEmail strips invisible unicode chars and NBSP around email`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val mockResult = mockk<AuthResult>()
        every { mockResult.user } returns mockUser
        every { mockUser.email } returns "test@tab5a.com"
        every { auth.signInWithEmailAndPassword("test@tab5a.com", "secret123") } returns Tasks.forResult(mockResult)
        coEvery { authRepository.syncUser(any()) } returns syncResponse("Test")

        viewModel.loginWithEmail("\u00A0\u200Etest@tab5a.com\u200B\n", "secret123")
        testScheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isLoggedIn)
        assertNull(viewModel.uiState.value.errorMessage)
        verify(exactly = 1) { auth.signInWithEmailAndPassword("test@tab5a.com", "secret123") }
    }

    @Test
    fun `sync 409 conflict surfaces specific message even on restored session`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val body = """{"status":409,"error":"Conflict"}""".toResponseBody("application/json".toMediaType())
        coEvery { authRepository.syncUser(any()) } throws HttpException(Response.error<Any>(409, body))
        val activeAuth = mockk<FirebaseAuth>(relaxed = true)
        every { activeAuth.currentUser } returns mockUser

        val activeViewModel = AuthViewModel(activeAuth, authRepository = authRepository)
        testScheduler.advanceUntilIdle()

        val msg = activeViewModel.uiState.value.roleResolutionErrorMessage
        assertNotNull(msg)
        assertTrue(msg!!.contains("already registered", ignoreCase = true))
    }

    @Test
    fun `refreshUserRole reloads user and forces token refresh before syncing`() = runTest {
        val mockUser = mockk<FirebaseUser>(relaxed = true)
        val tokenResult = mockk<GetTokenResult>(relaxed = true)
        every { auth.currentUser } returns mockUser
        every { mockUser.reload() } returns Tasks.forResult(null)
        every { mockUser.getIdToken(true) } returns Tasks.forResult(tokenResult)
        every { mockUser.isEmailVerified } returns true
        coEvery { authRepository.syncUser(any()) } returns syncResponse("Mohamed", role = "VENDOR")

        viewModel.refreshUserRole()
        testScheduler.advanceUntilIdle()

        verify(exactly = 1) { mockUser.reload() }
        verify(exactly = 1) { mockUser.getIdToken(true) }
        assertEquals("VENDOR", viewModel.uiState.value.userRole)
        assertTrue(viewModel.uiState.value.isEmailVerified)
    }
}
