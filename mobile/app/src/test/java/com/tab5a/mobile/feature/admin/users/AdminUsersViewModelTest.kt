package com.tab5a.mobile.feature.admin.users

import com.tab5a.mobile.core.network.AdminUserDirectoryItemDto
import com.tab5a.mobile.core.network.AdminUserPageDto
import com.tab5a.mobile.core.network.AdminUserPageMetadataDto
import com.tab5a.mobile.core.network.AdminUserStatusDto
import com.tab5a.mobile.data.repository.AdminUsersRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class AdminUsersViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val repository = mockk<AdminUsersRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleUser(
        id: Long = 21L,
        isBanned: Boolean = false
    ) = AdminUserDirectoryItemDto(
        id = id,
        name = "Maha Example",
        email = "maha@example.com",
        role = "CUSTOMER",
        isBanned = isBanned,
        isDeleted = false,
        createdAt = "2026-12-01T10:00:00Z"
    )

    @Test
    fun `loads users and page metadata from the admin directory`() = runTest {
        coEvery { repository.listUsers(null, null, 0, 20) } returns Response.success(
            AdminUserPageDto(
                content = listOf(sampleUser()),
                page = AdminUserPageMetadataDto(size = 20, number = 0, totalElements = 31, totalPages = 2)
            )
        )
        val viewModel = AdminUsersViewModel(repository)

        viewModel.loadUsers()
        advanceUntilIdle()

        assertEquals(listOf(sampleUser()), viewModel.uiState.value.users)
        assertEquals(31L, viewModel.uiState.value.totalElements)
        assertEquals(2, viewModel.uiState.value.totalPages)
        assertTrue(viewModel.uiState.value.hasNext)
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `search and ban filters are sent to the backend`() = runTest {
        coEvery { repository.listUsers("maha", true, 0, 20) } returns Response.success(
            AdminUserPageDto(content = listOf(sampleUser(isBanned = true)))
        )
        val viewModel = AdminUsersViewModel(repository)

        viewModel.onSearchChange("maha")
        viewModel.setBanFilter(true)
        advanceUntilIdle()

        assertEquals("maha", viewModel.uiState.value.searchQuery)
        assertEquals(true, viewModel.uiState.value.banFilter)
        assertTrue(viewModel.uiState.value.users.single().isBanned)
        coVerify(exactly = 1) { repository.listUsers("maha", true, 0, 20) }
    }

    @Test
    fun `ban action updates status and reloads the directory`() = runTest {
        coEvery { repository.updateBanStatus(21L, true) } returns Response.success(
            AdminUserStatusDto(21L, "firebase-21", "maha@example.com", "CUSTOMER", true)
        )
        coEvery { repository.listUsers(null, null, 0, 20) } returnsMany listOf(
            Response.success(AdminUserPageDto(content = listOf(sampleUser()))),
            Response.success(AdminUserPageDto(content = listOf(sampleUser(isBanned = true))))
        )
        val viewModel = AdminUsersViewModel(repository)

        viewModel.loadUsers()
        advanceUntilIdle()
        viewModel.updateBanStatus(21L, true)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.users.single().isBanned)
        assertEquals("User banned.", viewModel.uiState.value.actionMessage)
        coVerify(exactly = 1) { repository.updateBanStatus(21L, true) }
        coVerify(exactly = 2) { repository.listUsers(null, null, 0, 20) }
    }
}
