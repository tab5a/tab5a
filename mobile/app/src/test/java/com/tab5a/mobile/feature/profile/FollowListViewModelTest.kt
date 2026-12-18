package com.tab5a.mobile.feature.profile

import com.tab5a.mobile.core.network.AuthorSummaryDto
import com.tab5a.mobile.core.network.FollowActionResponseDto
import com.tab5a.mobile.core.network.FollowUserDto
import com.tab5a.mobile.core.network.FollowUsersPageResponseDto
import com.tab5a.mobile.data.repository.FollowRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class FollowListViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FollowRepository
    private lateinit var viewModel: FollowListViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        viewModel = FollowListViewModel(repository, searchDebounceMs = 0L)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun row(id: Long, statusByMe: String? = null) = FollowUserDto(
        user = AuthorSummaryDto(id = id, name = "User $id", handle = "u$id"),
        bio = "Bio $id",
        isMe = false,
        followStatusByMe = statusByMe,
        followsMe = true
    )

    @Test
    fun `followUser rolls back cleanly on 404 and sets actionMessage`() = runTest {
        coEvery { repository.getFollowers(1L, null, 0, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(2L, statusByMe = null)), totalElements = 1
        )
        coEvery { repository.getPendingFollowRequests(0, 20) } returns FollowUsersPageResponseDto()
        coEvery { repository.followUser(2L) } throws HttpException(Response.error<Any>(404, "".toResponseBody()))

        viewModel.loadIfNeeded(1L, FollowListTab.FOLLOWERS, isOwnProfile = true, isPrivate = false, 1, 0)
        advanceUntilIdle()

        viewModel.followUser(2L)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.followers.items.single().followStatusByMe)
        assertEquals(FollowListViewModel.FOLLOW_ERROR_MESSAGE, viewModel.uiState.value.actionMessage)
        assertFalse(viewModel.uiState.value.hasMutated)
    }

    @Test
    fun `removeFollower and acceptRequest update lists and mark mutated`() = runTest {
        coEvery { repository.getFollowers(1L, null, 0, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(2L)), totalElements = 1
        )
        coEvery { repository.getPendingFollowRequests(0, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(3L)), totalElements = 1
        )
        coEvery { repository.removeFollower(2L) } just runs
        coEvery { repository.acceptFollowRequest(3L) } returns FollowActionResponseDto(3L, 1L, "ACCEPTED")

        viewModel.loadIfNeeded(1L, FollowListTab.FOLLOWERS, isOwnProfile = true, isPrivate = false, 1, 0)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showRequestsTab)

        viewModel.removeFollower(2L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.followers.items.isEmpty())
        assertEquals(0L, viewModel.uiState.value.followers.totalElements)
        assertTrue(viewModel.uiState.value.hasMutated)

        viewModel.acceptRequest(3L)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.requests.items.isEmpty())
        assertEquals(1L, viewModel.uiState.value.followers.totalElements)
    }

    @Test
    fun `403 response triggers private locked state`() = runTest {
        coEvery { repository.getFollowers(5L, null, 0, 20) } throws HttpException(Response.error<Any>(403, "".toResponseBody()))

        viewModel.loadIfNeeded(5L, FollowListTab.FOLLOWERS, isOwnProfile = false, isPrivate = true, 4, 2)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPrivateLocked)
        assertNull(viewModel.uiState.value.followers.error)
    }

    @Test
    fun `loadMore appends next page and search requeries`() = runTest {
        coEvery { repository.getFollowers(1L, null, 0, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(2L)), page = 0, totalElements = 2, hasNext = true
        )
        coEvery { repository.getFollowers(1L, null, 1, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(3L)), page = 1, totalElements = 2, hasNext = false
        )
        coEvery { repository.getFollowers(1L, "sal", 0, 20) } returns FollowUsersPageResponseDto(
            content = listOf(row(4L)), page = 0, totalElements = 1, hasNext = false
        )
        coEvery { repository.getPendingFollowRequests(0, 20) } returns FollowUsersPageResponseDto()

        viewModel.loadIfNeeded(1L, FollowListTab.FOLLOWERS, isOwnProfile = true, isPrivate = false, 2, 0)
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()
        assertEquals(listOf(2L, 3L), viewModel.uiState.value.followers.items.map { it.user.id })

        viewModel.onSearchQueryChange("sal")
        advanceUntilIdle()
        assertEquals(listOf(4L), viewModel.uiState.value.followers.items.map { it.user.id })
        coVerify(exactly = 1) { repository.getFollowers(1L, "sal", 0, 20) }
        assertNotNull(viewModel.uiState.value.followers)
    }
}
