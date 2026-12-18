package com.tab5a.mobile.feature.profile

import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.data.repository.FollowRepository
import com.tab5a.mobile.data.repository.ProfileRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PublicProfileViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var profileRepo: ProfileRepository
    private lateinit var followRepo: FollowRepository
    private lateinit var viewModel: PublicProfileViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        profileRepo = mockk()
        followRepo = mockk()
        viewModel = PublicProfileViewModel(profileRepo, followRepo)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `private profile sets locked state and skips fetching posts`() = runTest {
        coEvery { profileRepo.getPublicProfile(7L) } returns PublicProfileDto(
            id = 7L, name = "Youssef", isPrivate = true, canViewContent = false
        )

        viewModel.loadIfNeeded(7L)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isPrivateLocked)
        coVerify(exactly = 0) { profileRepo.getUserPosts(any(), any(), any()) }
    }

    @Test
    fun `isMe profile skips posts and exposes isMe flag`() = runTest {
        coEvery { profileRepo.getPublicProfile(1L) } returns PublicProfileDto(
            id = 1L, name = "Me", isMe = true, canViewContent = true
        )

        viewModel.loadIfNeeded(1L)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.profile!!.isMe)
        assertFalse(viewModel.uiState.value.isPrivateLocked)
        coVerify(exactly = 0) { profileRepo.getUserPosts(any(), any(), any()) }
    }

    @Test
    fun `toggleFollow rolls back on error`() = runTest {
        coEvery { profileRepo.getPublicProfile(7L) } returns PublicProfileDto(
            id = 7L, name = "Youssef", isPrivate = true, canViewContent = false, followersCount = 3
        )
        coEvery { followRepo.followUser(7L) } throws RuntimeException("404")

        viewModel.loadIfNeeded(7L)
        advanceUntilIdle()

        viewModel.toggleFollow()
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.profile!!.followStatusByMe)
        assertFalse(viewModel.uiState.value.hasMutated)
    }
}
