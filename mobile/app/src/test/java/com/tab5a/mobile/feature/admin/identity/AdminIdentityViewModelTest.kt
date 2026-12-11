package com.tab5a.mobile.feature.admin.identity

import com.tab5a.mobile.core.network.AdminIdentityDto
import com.tab5a.mobile.data.repository.AdminIdentityRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminIdentityViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = mockk<AdminIdentityRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads the signed in admin identity`() = runTest {
        val expected = AdminIdentityDto(
            id = 17L,
            adminCode = "ADM-000017",
            name = "Admin Seventeen",
            email = "admin17@example.com",
            role = "ADMIN",
            createdAt = "2026-11-29T10:00:00Z"
        )
        coEvery { repository.getCurrentAdmin() } returns expected
        val viewModel = AdminIdentityViewModel(repository)

        viewModel.loadIdentity()
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.identity)
        assertFalse(viewModel.uiState.value.isLoading)
        assertNull(viewModel.uiState.value.errorMessage)
        coVerify(exactly = 1) { repository.getCurrentAdmin() }
    }

    @Test
    fun `exposes an error when identity request fails`() = runTest {
        coEvery { repository.getCurrentAdmin() } throws IllegalStateException("Forbidden")
        val viewModel = AdminIdentityViewModel(repository)

        viewModel.loadIdentity()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.identity)
        assertFalse(viewModel.uiState.value.isLoading)
        assertEquals("Forbidden", viewModel.uiState.value.errorMessage)
    }
}
