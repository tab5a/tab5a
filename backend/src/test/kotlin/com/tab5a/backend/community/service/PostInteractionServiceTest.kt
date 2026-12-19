package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CreateCommentRequest
import com.tab5a.backend.community.dto.UpdateCommentRequest
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostComment
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import java.time.Instant
import java.util.Optional

class PostInteractionServiceTest {

    private val postRepository: PostRepository = mockk(relaxed = true)
    private val postLikeRepository: PostLikeRepository = mockk(relaxed = true)
    private val postBookmarkRepository: PostBookmarkRepository = mockk(relaxed = true)
    private val postRepostRepository: PostRepostRepository = mockk(relaxed = true)
    private val postCommentRepository: PostCommentRepository = mockk(relaxed = true)
    private val userFollowRepository: UserFollowRepository = mockk(relaxed = true)
    private val userRepository: UserRepository = mockk(relaxed = true)
    private val authorSummaryResolver: AuthorSummaryResolver = mockk(relaxed = true)
    private val postHydrator: PostHydrator = mockk(relaxed = true)
    private val imageStorageService: ImageStorageService = mockk(relaxed = true)
    private val mapper = PostResponseMapper(imageStorageService, authorSummaryResolver)

    private val service = PostInteractionService(
        postRepository = postRepository,
        postLikeRepository = postLikeRepository,
        postBookmarkRepository = postBookmarkRepository,
        postRepostRepository = postRepostRepository,
        postCommentRepository = postCommentRepository,
        userFollowRepository = userFollowRepository,
        userRepository = userRepository,
        authorSummaryResolver = authorSummaryResolver,
        postHydrator = postHydrator,
        postResponseMapper = mapper
    )

    private fun user(id: Long, isPrivate: Boolean = false, isBanned: Boolean = false) = User(
        id = id,
        firebaseUid = "uid-$id",
        email = "u$id@tab5a.com",
        name = "User $id",
        role = Role.CUSTOMER,
        isPrivate = isPrivate,
        isBanned = isBanned
    )

    private fun post(id: Long = 10L, authorId: Long = 2L, isPublic: Boolean = true, likes: Int = 3, reposts: Int = 1, quotes: Int = 2) =
        Post(
            id = id,
            authorId = authorId,
            category = PostCategory.RECIPES,
            caption = "Hello",
            isPublic = isPublic,
            likesCount = likes,
            repostsCount = reposts,
            quotesCount = quotes
        )

    @Test
    fun `likePost is idempotent and only increments likesCount when insertIgnore inserts a row`() {
        every { postRepository.findById(10L) } returns Optional.of(post(likes = 3))
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { postLikeRepository.insertIgnore(1L, 10L, any()) } returnsMany listOf(1, 0)
        every { postRepository.findLikesCount(10L) } returns 4

        val first = service.likePost(1L, 10L)
        val second = service.likePost(1L, 10L)

        assertTrue(first.liked)
        assertEquals(4, first.likesCount)
        assertTrue(second.liked)
        assertEquals(4, second.likesCount)
        verify(exactly = 1) { postRepository.incrementLikesCount(10L) }
    }

    @Test
    fun `unlikePost succeeds even without reading private author and avoids double decrement`() {
        every { postLikeRepository.deletePair(1L, 10L) } returnsMany listOf(1, 0)
        every { postRepository.findLikesCount(10L) } returns 2

        val first = service.unlikePost(1L, 10L)
        val second = service.unlikePost(1L, 10L)

        assertFalse(first.liked)
        assertEquals(2, first.likesCount)
        assertFalse(second.liked)
        verify(exactly = 1) { postRepository.decrementLikesCount(10L) }
        verify(exactly = 0) { userRepository.findById(any()) }
    }

    @Test
    fun `bookmarkPost and unbookmarkPost reject banned author on add but allow remove`() {
        every { postRepository.findById(10L) } returns Optional.of(post())
        every { userRepository.findById(2L) } returns Optional.of(user(2L, isBanned = true))

        val ex = assertThrows(CommunityException::class.java) {
            service.bookmarkPost(1L, 10L)
        }
        assertEquals(HttpStatus.NOT_FOUND, ex.status)

        val removed = service.unbookmarkPost(1L, 10L)
        assertFalse(removed.bookmarked)
        verify(exactly = 1) { postBookmarkRepository.deletePair(1L, 10L) }
    }

    @Test
    fun `repostPost and unrepostPost are idempotent and return repost and quote counts`() {
        every { postRepository.findById(10L) } returns Optional.of(post(reposts = 1, quotes = 2))
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { postRepostRepository.insertIgnore(1L, 10L, any()) } returnsMany listOf(1, 0)
        every { postRepository.findRepostsCount(10L) } returnsMany listOf(2, 2, 1)
        every { postRepository.findQuotesCount(10L) } returns 2
        every { postRepostRepository.deletePair(1L, 10L) } returns 1

        val r1 = service.repostPost(1L, 10L)
        val r2 = service.repostPost(1L, 10L)
        val r3 = service.unrepostPost(1L, 10L)

        assertTrue(r1.reposted)
        assertEquals(2, r1.repostsCount)
        assertEquals(2, r1.quotesCount)
        assertTrue(r2.reposted)
        assertFalse(r3.reposted)
        assertEquals(1, r3.repostsCount)
        verify(exactly = 1) { postRepository.incrementRepostsCount(10L) }
        verify(exactly = 1) { postRepository.decrementRepostsCount(10L) }
    }

    @Test
    fun `addComment strips HTML tags, rejects blank sanitized text, and increments count atomically`() {
        val viewer = user(1L)
        every { postRepository.findById(10L) } returns Optional.of(post())
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { userRepository.findById(1L) } returns Optional.of(viewer)
        every { authorSummaryResolver.resolveOne(viewer) } returns AuthorSummaryDto(1L, "User 1", null, Role.CUSTOMER, null, false, null)

        val ex = assertThrows(CommunityException::class.java) {
            service.addComment(1L, 10L, CreateCommentRequest("<script></script>   "))
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.status)

        val savedSlot = slot<PostComment>()
        every { postCommentRepository.save(capture(savedSlot)) } answers {
            PostComment(id = 99L, postId = 10L, authorId = 1L, content = savedSlot.captured.content)
        }

        val response = service.addComment(1L, 10L, CreateCommentRequest("  <b>Yummy!</b>\u0007  "))
        assertEquals("Yummy!", response.content)
        assertEquals(99L, response.id)
        verify(exactly = 1) { postRepository.incrementCommentsCount(10L) }
    }

    @Test
    fun `getPostComments fetches top-level oldest-first and batches nested replies and authors`() {
        val c1 = PostComment(id = 1L, postId = 10L, authorId = 3L, content = "First", createdAt = Instant.ofEpochSecond(100))
        val c2 = PostComment(id = 2L, postId = 10L, authorId = 4L, content = "Second", createdAt = Instant.ofEpochSecond(200))
        val r1 = PostComment(id = 3L, postId = 10L, authorId = 5L, content = "Reply to first", parentCommentId = 1L, replyToUserId = 3L, createdAt = Instant.ofEpochSecond(150))
        every { postRepository.findById(10L) } returns Optional.of(post())
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { postCommentRepository.findAllByPostIdAndParentCommentIdIsNullOrderByCreatedAtAscIdAsc(10L, any()) } returns
            PageImpl(listOf(c1, c2), PageRequest.of(0, 20), 2)
        every { postCommentRepository.findAllByParentCommentIdInOrderByCreatedAtAscIdAsc(listOf(1L, 2L)) } returns listOf(r1)
        every { authorSummaryResolver.resolveAll(any()) } returns mapOf(
            3L to AuthorSummaryDto(3L, "A", "alice", Role.CUSTOMER, null, false, null),
            4L to AuthorSummaryDto(4L, "B", "bob", Role.VENDOR, null, true, null),
            5L to AuthorSummaryDto(5L, "C", "carol", Role.CUSTOMER, null, false, null)
        )

        val page = service.getPostComments(1L, 10L, 0, 20)
        assertEquals(listOf("First", "Second"), page.content.map { it.content })
        assertEquals(1, page.content[0].replyCount)
        assertEquals("Reply to first", page.content[0].replies.single().content)
        assertEquals("alice", page.content[0].replies.single().replyToAuthorHandle)
        verify(exactly = 1) { authorSummaryResolver.resolveAll(any()) }
    }

    @Test
    fun `addComment flattens nested replies to 1 level and rejects cross-post parent`() {
        val viewer = user(5L)
        val root = PostComment(id = 100L, postId = 10L, authorId = 3L, content = "Root")
        val child = PostComment(id = 101L, postId = 10L, authorId = 4L, content = "Child", parentCommentId = 100L, replyToUserId = 3L)
        val otherPostComment = PostComment(id = 200L, postId = 99L, authorId = 3L, content = "Elsewhere")
        every { postRepository.findById(10L) } returns Optional.of(post(id = 10L))
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { userRepository.findById(5L) } returns Optional.of(viewer)
        every { userRepository.findById(4L) } returns Optional.of(user(4L))
        every { authorSummaryResolver.resolveOne(viewer) } returns AuthorSummaryDto(5L, "User 5", "u5", Role.CUSTOMER, null, false, null)
        every { authorSummaryResolver.resolveOne(match { it.id == 4L }) } returns AuthorSummaryDto(4L, "User 4", "u4", Role.CUSTOMER, null, false, null)
        every { postCommentRepository.findById(100L) } returns Optional.of(root)
        every { postCommentRepository.findById(101L) } returns Optional.of(child)
        every { postCommentRepository.findById(200L) } returns Optional.of(otherPostComment)

        val crossPost = assertThrows(CommunityException::class.java) {
            service.addComment(5L, 10L, CreateCommentRequest("Hi", parentCommentId = 200L))
        }
        assertEquals(HttpStatus.BAD_REQUEST, crossPost.status)

        val savedSlot = slot<PostComment>()
        every { postCommentRepository.save(capture(savedSlot)) } answers {
            val c = savedSlot.captured
            PostComment(id = 102L, postId = c.postId, authorId = c.authorId, content = c.content, parentCommentId = c.parentCommentId, replyToUserId = c.replyToUserId)
        }
        val nested = service.addComment(5L, 10L, CreateCommentRequest("Replying to child", parentCommentId = 101L))
        assertEquals(100L, nested.parentCommentId) // flattened to root
        assertEquals(4L, nested.replyToUserId) // points to child author
        assertEquals("u4", nested.replyToAuthorHandle)
    }

    @Test
    fun `editComment allows comment owner only and rejects post owner and third party with 403`() {
        val comment = PostComment(id = 50L, postId = 10L, authorId = 3L, content = "Original")
        every { postCommentRepository.findById(50L) } returns Optional.of(comment)

        // Post owner (user 2) must NOT be able to edit user 3's comment
        val byPostOwner = assertThrows(CommunityException::class.java) {
            service.editComment(2L, 50L, UpdateCommentRequest("Tampered"), expectedPostId = 10L)
        }
        assertEquals(HttpStatus.FORBIDDEN, byPostOwner.status)
        assertEquals("COMMENT_EDIT_FORBIDDEN", byPostOwner.code)

        // Third party (user 99)
        val byThirdParty = assertThrows(CommunityException::class.java) {
            service.editComment(99L, 50L, UpdateCommentRequest("Tampered"), expectedPostId = 10L)
        }
        assertEquals(HttpStatus.FORBIDDEN, byThirdParty.status)

        // Comment owner (user 3) succeeds
        every { postCommentRepository.save(comment) } returns comment
        every { authorSummaryResolver.resolveAll(listOf(3L)) } returns mapOf(
            3L to AuthorSummaryDto(3L, "User 3", "u3", Role.CUSTOMER, null, false, null)
        )
        val updated = service.editComment(3L, 50L, UpdateCommentRequest("  <i>Updated</i>  "), expectedPostId = 10L)
        assertEquals("Updated", updated.content)
        assertTrue(updated.isEdited)
    }

    @Test
    fun `deleteComment enforces owner or post-author, cascades replies, and decrements exact count`() {
        val comment = PostComment(id = 50L, postId = 10L, authorId = 3L, content = "Hi")
        every { postCommentRepository.findById(50L) } returns Optional.of(comment)
        every { postRepository.findById(10L) } returns Optional.of(post(id = 10L, authorId = 2L))

        val wrongPost = assertThrows(CommunityException::class.java) {
            service.deleteComment(3L, 50L, expectedPostId = 999L)
        }
        assertEquals(HttpStatus.NOT_FOUND, wrongPost.status)

        val forbidden = assertThrows(CommunityException::class.java) {
            service.deleteComment(99L, 50L, expectedPostId = 10L)
        }
        assertEquals(HttpStatus.FORBIDDEN, forbidden.status)

        every { postCommentRepository.deleteByParentCommentIdReturningCount(50L) } returnsMany listOf(2, 0)
        every { postCommentRepository.deleteByIdReturningCount(50L) } returnsMany listOf(1, 0)
        every { postRepository.findCommentsCount(10L) } returns 4

        val first = service.deleteComment(2L, 50L, expectedPostId = 10L) // post author moderation with 2 child replies
        assertEquals(3, first.deletedCount)
        assertEquals(4, first.commentsCount)

        val second = service.deleteComment(3L, 50L, expectedPostId = 10L) // concurrent second delete returns 0
        assertEquals(0, second.deletedCount)
        verify(exactly = 1) { postRepository.decrementCommentsCountBy(10L, 3) }
    }

    @Test
    fun `getBookmarkedPosts delegates to visible query for current user only`() {
        val p = post(10L)
        every { postBookmarkRepository.findVisibleBookmarkedPosts(1L, any()) } returns
            PageImpl(listOf(p), PageRequest.of(0, 10), 1)
        every { postHydrator.hydrate(any(), 1L, true, true, true) } returns emptyList()

        val result = service.getBookmarkedPosts(1L, 0, 10)
        assertEquals(1L, result.totalElements)
        verify(exactly = 1) { postBookmarkRepository.findVisibleBookmarkedPosts(1L, any()) }
    }
}
