package com.tab5a.mobile.feature.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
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
}
