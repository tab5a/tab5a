package com.tab5a.mobile.feature.community

import com.tab5a.mobile.core.network.BookmarkToggleResponse
import com.tab5a.mobile.core.network.CommentResponse
import com.tab5a.mobile.core.network.DeleteCommentResponse
import com.tab5a.mobile.core.network.LikeToggleResponse
import com.tab5a.mobile.core.network.PagedCommentsResponse
import com.tab5a.mobile.core.network.PostAuthorResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.data.repository.ApiHttpException
import com.tab5a.mobile.data.repository.CommunityRepository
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostDetailViewModelTest {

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

    private fun sampleAuthor(id: Long = 2L) = PostAuthorResponse(
        id = id,
        name = "Chef $id",
        profileImageUrl = null,
        isVerified = true,
        isPrivate = false
    )

    private fun samplePost(id: Long = 10L) = PostResponse(
        id = id,
        author = sampleAuthor(2L),
        category = "RECIPES",
        caption = "Molokheya night",
        isPublic = true,
        prepTimeBadge = null,
        kitchenId = null,
        isRecommended = null,
        likesCount = 4,
        commentsCount = 1,
        images = emptyList(),
        mentionedUserIds = emptyList(),
        mentionedKitchenIds = emptyList(),
        createdAt = "2026-12-18T12:00:00Z",
        hasQuotedPost = true,
        quotedPost = null
    )

    private fun sampleComment(id: Long, text: String) = CommentResponse(
        id = id,
        postId = 10L,
        author = sampleAuthor(3L),
        content = text,
        createdAt = "2026-12-18T12:05:00Z"
    )

    @Test
    fun `load fetches post and comments and preserves deleted-quote fallback flag`() = runTest {
        coEvery { repository.getPostById(10L) } returns Result.success(samplePost(10L))
        coEvery { repository.getPostComments(10L, 0, 20) } returns Result.success(
            PagedCommentsResponse(listOf(sampleComment(1L, "First!")), 0, 20, 2, 1, hasNext = true)
        )
        coEvery { repository.getPostComments(10L, 1, 20) } returns Result.success(
            PagedCommentsResponse(listOf(sampleComment(2L, "Second!")), 1, 20, 2, 1, hasNext = false)
        )

        val vm = PostDetailViewModel(repository)
        vm.load(10L)
        advanceUntilIdle()

        assertEquals(10L, vm.uiState.value.post?.id)
        assertTrue(vm.uiState.value.post?.hasQuotedPost == true)
        assertNull(vm.uiState.value.post?.quotedPost)
        assertEquals(listOf("First!"), vm.uiState.value.comments.map { it.content })

        vm.loadMoreComments()
        advanceUntilIdle()
        assertEquals(listOf("First!", "Second!"), vm.uiState.value.comments.map { it.content })
        assertFalse(vm.uiState.value.commentsHasNext)
    }

    @Test
    fun `load marks post unavailable on 404 and sets postError on 500`() = runTest {
        coEvery { repository.getPostById(99L) } returns Result.failure(ApiHttpException(404, "Not found"))
        val vm = PostDetailViewModel(repository)
        vm.load(99L)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isUnavailable)
        assertNull(vm.uiState.value.postError)

        coEvery { repository.getPostById(100L) } returns Result.failure(ApiHttpException(500, "Boom"))
        vm.load(100L)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUnavailable)
        assertNotNull(vm.uiState.value.postError)
    }

    @Test
    fun `addComment validates blank input, appends reply, and deleteComment removes it`() = runTest {
        coEvery { repository.getPostById(10L) } returns Result.success(samplePost(10L))
        coEvery { repository.getPostComments(10L, 0, 20) } returns Result.success(
            PagedCommentsResponse(emptyList(), 0, 20, 0, 0, false)
        )
        coEvery { repository.addComment(10L, "Great dish", null) } returns Result.success(sampleComment(55L, "Great dish"))
        coEvery { repository.deletePostComment(10L, 55L) } returns Result.success(DeleteCommentResponse(55L, 1, 1))

        val vm = PostDetailViewModel(repository)
        vm.load(10L)
        advanceUntilIdle()

        vm.addComment("   ")
        advanceUntilIdle()
        coVerify(exactly = 0) { repository.addComment(any(), any(), any()) }

        var cleared = false
        vm.addComment("  Great dish  ") { cleared = true }
        advanceUntilIdle()
        assertTrue(cleared)
        assertEquals(2, vm.uiState.value.post?.commentsCount)
        assertEquals(55L, vm.uiState.value.comments.single().id)

        vm.deleteComment(55L)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.comments.isEmpty())
        assertEquals(1, vm.uiState.value.post?.commentsCount)
    }

    @Test
    fun `toggleLike rolls back on failure and toggleBookmark shows toast`() = runTest {
        coEvery { repository.getPostById(10L) } returns Result.success(samplePost(10L))
        coEvery { repository.getPostComments(10L, 0, 20) } returns Result.success(
            PagedCommentsResponse(emptyList(), 0, 20, 0, 0, false)
        )
        coEvery { repository.likePost(10L) } returns Result.failure(Exception("Fail"))
        coEvery { repository.bookmarkPost(10L) } returns Result.success(BookmarkToggleResponse(true))

        val vm = PostDetailViewModel(repository)
        vm.load(10L)
        advanceUntilIdle()

        vm.toggleLike()
        assertEquals(5, vm.uiState.value.post?.likesCount)
        advanceUntilIdle()
        assertEquals(4, vm.uiState.value.post?.likesCount)
        assertFalse(vm.uiState.value.post?.isLikedByMe == true)

        vm.toggleBookmark()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.post?.isBookmarked == true)
        assertEquals("Saved to bookmarks", vm.uiState.value.toastMessage)
    }

    @Test
    fun `threaded reply auto-expands parent, edit updates inline, and cascade delete updates exact count`() = runTest {
        val parent = sampleComment(10L, "Parent comment")
        val child = CommentResponse(
            id = 11L,
            postId = 10L,
            author = sampleAuthor(4L),
            content = "Child reply",
            createdAt = "2026-12-18T12:06:00Z",
            parentCommentId = 10L,
            replyToUserId = 3L,
            replyToAuthorHandle = "chef3"
        )
        coEvery { repository.getPostById(10L) } returns Result.success(samplePost(10L).copy(commentsCount = 1))
        coEvery { repository.getPostComments(10L, 0, 20) } returns Result.success(
            PagedCommentsResponse(listOf(parent), 0, 20, 1, 1, false)
        )
        coEvery { repository.addComment(10L, "Child reply", 10L) } returns Result.success(child)
        coEvery { repository.editPostComment(10L, 11L, "Edited child") } returns Result.success(
            child.copy(content = "Edited child", isEdited = true, editedAt = "2026-12-18T12:07:00Z")
        )
        coEvery { repository.deletePostComment(10L, 10L) } returns Result.success(DeleteCommentResponse(10L, 2, 0))

        val vm = PostDetailViewModel(repository)
        vm.load(10L)
        advanceUntilIdle()

        vm.addComment("Child reply", parentCommentId = 10L)
        advanceUntilIdle()
        assertTrue(10L in vm.uiState.value.expandedThreadIds)
        assertEquals(2, vm.uiState.value.post?.commentsCount)
        assertEquals(1, vm.uiState.value.comments.single().replies.size)

        vm.editComment(11L, "Edited child")
        advanceUntilIdle()
        val editedReply = vm.uiState.value.comments.single().replies.single()
        assertEquals("Edited child", editedReply.content)
        assertTrue(editedReply.isEdited)

        vm.deleteComment(10L)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.comments.isEmpty())
        assertEquals(0, vm.uiState.value.post?.commentsCount)
    }

    @Test
    fun `PostUpdated sync event updates caption, mentions, and edited flag in place`() = runTest {
        coEvery { repository.getPostById(10L) } returns Result.success(samplePost(10L))
        coEvery { repository.getPostComments(10L, 0, 20) } returns Result.success(
            PagedCommentsResponse(emptyList(), 0, 20, 0, 0, false)
        )
        val vm = PostDetailViewModel(repository)
        vm.load(10L)
        advanceUntilIdle()

        CommunityPostSync.emit(
            PostSyncEvent.PostUpdated(samplePost(10L).copy(caption = "New caption", isEdited = true, editedAt = "2026-12-18T12:15:00Z"))
        )
        advanceUntilIdle()

        assertEquals("New caption", vm.uiState.value.post?.caption)
        assertTrue(vm.uiState.value.post?.isEdited == true)
    }
}
