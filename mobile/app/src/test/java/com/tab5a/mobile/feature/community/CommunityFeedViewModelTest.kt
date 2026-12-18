package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.BookmarkToggleResponse
import com.tab5a.mobile.core.network.CommunityKitchenSearchItemDto
import com.tab5a.mobile.core.network.CommunityKitchensPageResponse
import com.tab5a.mobile.core.network.CommunityUserSearchItemDto
import com.tab5a.mobile.core.network.CommunityUsersPageResponse
import com.tab5a.mobile.core.network.FollowActionResponse
import com.tab5a.mobile.core.network.LikeToggleResponse
import com.tab5a.mobile.core.network.OwnedKitchenSummaryDto
import com.tab5a.mobile.core.network.PagedFeedResponse
import com.tab5a.mobile.core.network.PostAuthorResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.RepostStatusResponse
import com.tab5a.mobile.data.repository.CommunityRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityFeedViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: CommunityRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun samplePost(
        id: Long,
        authorId: Long,
        isPrivate: Boolean = false,
        followStatus: String? = null,
        kitchenName: String? = null,
        likes: Int = 2,
        isLiked: Boolean = false,
        isBookmarked: Boolean = false,
        reposts: Int = 0,
        isReposted: Boolean = false
    ) = PostResponse(
        id = id,
        author = PostAuthorResponse(
            id = authorId,
            name = "Author $authorId",
            profileImageUrl = null,
            isVerified = false,
            isPrivate = isPrivate,
            ownedKitchen = kitchenName?.let { OwnedKitchenSummaryDto(id = 100L + authorId, name = it, isActive = true) }
        ),
        category = "RECIPES",
        caption = "Post $id",
        isPublic = true,
        prepTimeBadge = null,
        kitchenId = null,
        isRecommended = null,
        likesCount = likes,
        commentsCount = 0,
        images = emptyList(),
        mentionedUserIds = emptyList(),
        mentionedKitchenIds = emptyList(),
        createdAt = "2026-12-18T12:00:00Z",
        isLikedByMe = isLiked,
        isBookmarked = isBookmarked,
        authorFollowStatus = followStatus,
        repostsCount = reposts,
        isRepostedByMe = isReposted
    )

    private fun pageOf(vararg posts: PostResponse) = PagedFeedResponse(
        content = posts.toList(),
        page = 0,
        size = 10,
        totalElements = posts.size.toLong(),
        totalPages = 1,
        hasNext = false
    )

    @Test
    fun `initial load defaults to FOR_YOU and hydrates authorFollowStatus`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(
            pageOf(
                samplePost(1L, authorId = 10L, followStatus = "ACCEPTED"),
                samplePost(2L, authorId = 11L, followStatus = null)
            )
        )

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 0L)
        advanceUntilIdle()

        assertEquals(FeedTab.FOR_YOU, vm.uiState.value.selectedTab)
        assertEquals("ACCEPTED", vm.uiState.value.followStatusByAuthorId[10L])
        assertNull(vm.uiState.value.followStatusByAuthorId[11L])
    }

    @Test
    fun `selectTab FOLLOWING queries following feed`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(pageOf(samplePost(1L, 10L)))
        coEvery {
            repository.getFollowingFeed(null, 0, 10)
        } returns Result.success(pageOf(samplePost(2L, 20L, kitchenName = "Mama Kitchen")))

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 0L)
        advanceUntilIdle()

        vm.selectTab(FeedTab.FOLLOWING)
        advanceUntilIdle()

        assertEquals(FeedTab.FOLLOWING, vm.uiState.value.selectedTab)
        assertEquals(2L, vm.uiState.value.posts.single().id)
        coVerify(exactly = 1) { repository.getFollowingFeed(null, 0, 10) }
    }

    @Test
    fun `search mode debounces USERS and KITCHENS independently without clearing browse posts`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(pageOf(samplePost(1L, 10L)))
        coEvery {
            repository.searchUsers("nadia", 0, 15)
        } returns Result.success(
            CommunityUsersPageResponse(
                content = listOf(CommunityUserSearchItemDto(id = 5L, name = "Nadia", followStatusByMe = "PENDING")),
                totalElements = 1,
                totalPages = 1
            )
        )
        coEvery {
            repository.searchKitchens("nadia", 0, 15)
        } returns Result.success(
            CommunityKitchensPageResponse(
                content = listOf(CommunityKitchenSearchItemDto(id = 55L, ownerUserId = 5L, name = "Nadia Kitchen")),
                totalElements = 1,
                totalPages = 1
            )
        )

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 280L)
        advanceUntilIdle()

        vm.onSearchQueryChange("n")
        advanceTimeBy(100)
        vm.onSearchQueryChange("nadia")
        advanceTimeBy(279)
        runCurrent()
        coVerify(exactly = 0) { repository.searchUsers(any(), any(), any()) }

        advanceTimeBy(1)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.userResults.size)
        assertEquals("PENDING", vm.uiState.value.followStatusByAuthorId[5L])

        vm.selectSearchTab(CommunitySearchTab.KITCHENS)
        advanceUntilIdle()
        assertEquals("Nadia Kitchen", vm.uiState.value.kitchenResults.single().name)

        // Closing/clearing search preserves browse posts with zero extra feed reload
        vm.clearSearch()
        assertEquals(1L, vm.uiState.value.posts.single().id)
        assertTrue(vm.uiState.value.userResults.isEmpty())
        assertTrue(vm.uiState.value.kitchenResults.isEmpty())
        coVerify(exactly = 1) { repository.getForYouFeed(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `like, bookmark, and repost toggles emit toast and roll back on failure`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(pageOf(samplePost(1L, 10L, likes = 2, reposts = 1)))
        coEvery { repository.likePost(1L) } returns Result.success(LikeToggleResponse(true, 3))
        coEvery { repository.bookmarkPost(1L) } returns Result.success(BookmarkToggleResponse(true))
        coEvery { repository.repostPost(1L) } returns Result.failure(Exception("Network error"))

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 0L)
        advanceUntilIdle()

        vm.toggleLike(1L)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.posts.single().isLikedByMe)
        assertEquals(3, vm.uiState.value.posts.single().likesCount)

        vm.toggleBookmark(1L)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.posts.single().isBookmarked)
        assertEquals("Saved to bookmarks", vm.uiState.value.toastMessage)

        vm.toggleRepost(1L, currentlyReposted = false, currentRepostsCount = 1, currentQuotesCount = 0)
        assertTrue(vm.uiState.value.posts.single().isRepostedByMe)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.posts.single().isRepostedByMe)
        assertEquals(1, vm.uiState.value.posts.single().repostsCount)
        assertEquals("Network error", vm.uiState.value.errorMessage)
    }

    @Test
    fun `toggleFollow ignores self-follow, guards duplicate taps, and rolls back on failure`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(pageOf(samplePost(1L, 10L, isPrivate = true)))
        val deferred = CompletableDeferred<Result<FollowActionResponse>>()
        coEvery { repository.followUser(10L) } coAnswers { deferred.await() }

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 0L)
        advanceUntilIdle()

        vm.toggleFollow(authorId = 10L, currentUserId = 10L)
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.followUser(10L) }

        vm.toggleFollow(authorId = 10L, currentUserId = 99L)
        vm.toggleFollow(authorId = 10L, currentUserId = 99L)
        runCurrent()
        assertEquals("PENDING", vm.uiState.value.followStatusByAuthorId[10L])
        coVerify(exactly = 1) { repository.followUser(10L) }

        deferred.complete(Result.failure(Exception("Server error")))
        advanceUntilIdle()
        assertNull(vm.uiState.value.followStatusByAuthorId[10L])
        assertFalse(10L in vm.uiState.value.pendingFollowAuthorIds)
        assertNotNull(vm.uiState.value.errorMessage)
    }

    @Test
    fun `repost toggle success updates count and toast`() = runTest {
        coEvery {
            repository.getForYouFeed(null, "LATEST", "ALL", null, 0, 10)
        } returns Result.success(pageOf(samplePost(1L, 10L, reposts = 0, isReposted = false)))
        coEvery { repository.repostPost(1L) } returns Result.success(RepostStatusResponse(1L, true, 1, 0))

        val vm = CommunityFeedViewModel(repository, searchDebounceMs = 0L)
        advanceUntilIdle()

        vm.toggleRepost(1L, false, 0, 0)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.posts.single().isRepostedByMe)
        assertEquals(1, vm.uiState.value.posts.single().repostsCount)
        assertEquals("Reposted", vm.uiState.value.toastMessage)
    }
}
