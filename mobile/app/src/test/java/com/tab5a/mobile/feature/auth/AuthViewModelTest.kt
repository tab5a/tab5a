@file:Suppress("DEPRECATION")

package com.tab5a.mobile.feature.auth

import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

// acceptance tests for auth-02 (email login)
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

        val activeAuth = mockk<FirebaseAuth>(relaxed = true)
        every { activeAuth.currentUser } returns mockUser

        val activeViewModel = AuthViewModel(activeAuth)

        val state = activeViewModel.uiState.value
        assertTrue(state.isLoggedIn)
        assertEquals("session@tab5a.com", state.userEmail)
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
}
