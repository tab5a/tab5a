package com.tab5a.mobile.feature.profile

import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.OwnedKitchenSummaryDto
import com.tab5a.mobile.core.network.PostsPageResponseDto
import com.tab5a.mobile.core.network.UserProfileDto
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
import okhttp3.MediaType.Companion.toMediaType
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
class ProfileViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ProfileRepository
    private lateinit var viewModel: ProfileViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        viewModel = ProfileViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleProfile(
        isPrivate: Boolean = false,
        kitchen: OwnedKitchenSummaryDto? = null
    ) = UserProfileDto(
        id = 1L,
        name = "Salma",
        handle = "salma_eats",
        role = if (kitchen != null) "VENDOR" else "CUSTOMER",
        isPrivate = isPrivate,
        postsCount = 2,
        savedPostsCount = 1,
        followersCount = 120,
        followingCount = 45,
        ownedKitchen = kitchen
    )

    private fun samplePost(id: Long, title: String = "Post $id") = CommunityPostDto(
        id = id,
        authorId = 1L,
        category = "RECIPES",
        title = title,
        caption = "Body $id"
    )

    @Test
    fun `loadIfNeeded loads profile with vendor kitchen and first page of posts`() = runTest {
        val kitchen = OwnedKitchenSummaryDto(id = 9L, name = "Salma's Oven", isActive = true)
        coEvery { repository.getMyProfile() } returns sampleProfile(kitchen = kitchen)
        coEvery { repository.getMyPosts(0, 10) } returns PostsPageResponseDto(
            content = listOf(samplePost(1L)),
            page = 0,
            size = 10,
            totalElements = 2,
            totalPages = 2,
            hasNext = true
        )

        viewModel.loadIfNeeded()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Salma's Oven", state.profile?.ownedKitchen?.name)
        assertEquals(1, state.myPosts.size)
        assertTrue(state.myPostsHasNext)
        assertTrue(state.myPostsLoaded)
        assertFalse(state.isLoadingProfile)
    }

    @Test
    fun `loadMore appends next page and stops when hasNext is false`() = runTest {
        coEvery { repository.getMyProfile() } returns sampleProfile()
        coEvery { repository.getMyPosts(0, 10) } returns PostsPageResponseDto(
            content = listOf(samplePost(1L)),
            page = 0,
            size = 10,
            totalElements = 2,
            totalPages = 2,
            hasNext = true
        )
        coEvery { repository.getMyPosts(1, 10) } returns PostsPageResponseDto(
            content = listOf(samplePost(2L)),
            page = 1,
            size = 10,
            totalElements = 2,
            totalPages = 2,
            hasNext = false
        )

        viewModel.loadIfNeeded()
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()
        viewModel.loadMore()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(1L, 2L), state.myPosts.map { it.id })
        assertFalse(state.myPostsHasNext)
        coVerify(exactly = 1) { repository.getMyPosts(1, 10) }
    }

    @Test
    fun `selectSegment fetches saved posts lazily once and skips network for saved kitchens`() = runTest {
        coEvery { repository.getMyProfile() } returns sampleProfile()
        coEvery { repository.getMyPosts(0, 10) } returns PostsPageResponseDto()
        coEvery { repository.getMySavedPosts(0, 10) } returns PostsPageResponseDto(
            content = listOf(samplePost(99L, "Saved")),
            page = 0,
            size = 10,
            totalElements = 1,
            totalPages = 1,
            hasNext = false
        )

        viewModel.loadIfNeeded()
        advanceUntilIdle()

        viewModel.selectSegment(ProfileSegment.SAVED_POSTS)
        advanceUntilIdle()
        assertEquals(listOf(99L), viewModel.uiState.value.savedPosts.map { it.id })

        viewModel.selectSegment(ProfileSegment.SAVED_KITCHENS)
        advanceUntilIdle()
        viewModel.selectSegment(ProfileSegment.SAVED_POSTS)
        advanceUntilIdle()

        coVerify(exactly = 1) { repository.getMySavedPosts(0, 10) }
    }

    @Test
    fun `togglePrivacy updates profile on success and preserves value on failure`() = runTest {
        coEvery { repository.getMyProfile() } returns sampleProfile(isPrivate = false)
        coEvery { repository.getMyPosts(0, 10) } returns PostsPageResponseDto()
        coEvery { repository.updatePrivacy(true) } returns sampleProfile(isPrivate = true)
        coEvery { repository.updatePrivacy(false) } throws RuntimeException("Network error")

        viewModel.loadIfNeeded()
        advanceUntilIdle()

        viewModel.togglePrivacy()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.profile!!.isPrivate)
        assertNull(viewModel.uiState.value.privacyError)

        viewModel.togglePrivacy()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.profile!!.isPrivate)
        assertNotNull(viewModel.uiState.value.privacyError)
    }

    @Test
    fun `profile load failure sets error and reset clears all state`() = runTest {
        coEvery { repository.getMyProfile() } throws RuntimeException("Boom")

        viewModel.loadIfNeeded()
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.profileError)
        assertNull(viewModel.uiState.value.profile)

        viewModel.reset()
        assertEquals(ProfileUiState(), viewModel.uiState.value)
    }

    @Test
    fun `uploadAvatar and removeAvatar update profile and expose errors`() = runTest {
        val withAvatar = sampleProfile().copy(profileImageUrl = "https://cdn/a.jpg")
        val withoutAvatar = sampleProfile().copy(profileImageUrl = null)
        coEvery { repository.uploadAvatar(any(), "a.jpg", "image/jpeg") } returns withAvatar
        coEvery { repository.removeAvatar() } returns withoutAvatar

        var uploaded = false
        viewModel.uploadAvatar(byteArrayOf(1, 2), "a.jpg", "image/jpeg") { uploaded = true }
        advanceUntilIdle()
        assertTrue(uploaded)
        assertEquals("https://cdn/a.jpg", viewModel.uiState.value.profile?.profileImageUrl)
        assertFalse(viewModel.uiState.value.isUploadingAvatar)
        assertNull(viewModel.uiState.value.avatarError)

        viewModel.removeAvatar()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.profile?.profileImageUrl)

        coEvery { repository.uploadAvatar(any(), "bad.jpg", "image/jpeg") } throws RuntimeException("fail")
        viewModel.uploadAvatar(byteArrayOf(1), "bad.jpg", "image/jpeg")
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.avatarError)
        assertFalse(viewModel.uiState.value.isUploadingAvatar)
    }

    @Test
    fun `uploadAvatar surfaces server error message from HttpException`() = runTest {
        val body = """{"status":503,"error":"Image storage service is currently unavailable"}"""
            .toResponseBody("application/json".toMediaType())
        coEvery { repository.uploadAvatar(any(), "a.jpg", "image/jpeg") } throws HttpException(Response.error<Any>(503, body))

        viewModel.uploadAvatar(byteArrayOf(1), "a.jpg", "image/jpeg")
        advanceUntilIdle()

        assertEquals("Image storage service is currently unavailable", viewModel.uiState.value.avatarError)
        assertFalse(viewModel.uiState.value.isUploadingAvatar)
    }

    @Test
    fun `refreshAfterPostCreated reloads posts when on MY_POSTS and invalidates when on another segment`() = runTest {
        coEvery { repository.getMyProfile() } returnsMany listOf(
            sampleProfile().copy(postsCount = 1),
            sampleProfile().copy(postsCount = 2),
            sampleProfile().copy(postsCount = 3)
        )
        coEvery { repository.getMyPosts(0, 10) } returnsMany listOf(
            PostsPageResponseDto(content = listOf(samplePost(1L))),
            PostsPageResponseDto(content = listOf(samplePost(2L), samplePost(1L)))
        )
        coEvery { repository.getMySavedPosts(0, 10) } returns PostsPageResponseDto()

        // No-op before initial profile load
        viewModel.refreshAfterPostCreated()
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.getMyProfile() }

        viewModel.loadIfNeeded()
        advanceUntilIdle()

        viewModel.refreshAfterPostCreated()
        advanceUntilIdle()
        assertEquals(2L, viewModel.uiState.value.profile?.postsCount)
        assertEquals(listOf(2L, 1L), viewModel.uiState.value.myPosts.map { it.id })

        viewModel.selectSegment(ProfileSegment.SAVED_POSTS)
        advanceUntilIdle()
        viewModel.refreshAfterPostCreated()
        advanceUntilIdle()
        assertEquals(3L, viewModel.uiState.value.profile?.postsCount)
        assertFalse(viewModel.uiState.value.myPostsLoaded)
    }
}
