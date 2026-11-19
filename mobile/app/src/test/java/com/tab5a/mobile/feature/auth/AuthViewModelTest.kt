@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

// acceptance tests for auth-01 (email sign up) and auth-02 (email login)
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var auth: FirebaseAuth
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        auth = mockk(relaxed = true)
        every { auth.currentUser } returns null
        viewModel = AuthViewModel(auth)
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

        val activeViewModel = AuthViewModel(activeAuth)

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
}
