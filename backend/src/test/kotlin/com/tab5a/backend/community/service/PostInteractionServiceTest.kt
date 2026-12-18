package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.CreateCommentRequest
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
    fun `getPostComments fetches oldest-first and batches authors in one resolveAll call`() {
        val c1 = PostComment(id = 1L, postId = 10L, authorId = 3L, content = "First", createdAt = Instant.ofEpochSecond(100))
        val c2 = PostComment(id = 2L, postId = 10L, authorId = 4L, content = "Second", createdAt = Instant.ofEpochSecond(200))
        every { postRepository.findById(10L) } returns Optional.of(post())
        every { userRepository.findById(2L) } returns Optional.of(user(2L))
        every { postCommentRepository.findAllByPostIdOrderByCreatedAtAscIdAsc(10L, any()) } returns
            PageImpl(listOf(c1, c2), PageRequest.of(0, 20), 2)
        every { authorSummaryResolver.resolveAll(listOf(3L, 4L)) } returns mapOf(
            3L to AuthorSummaryDto(3L, "A", null, Role.CUSTOMER, null, false, null),
            4L to AuthorSummaryDto(4L, "B", null, Role.VENDOR, null, true, null)
        )

        val page = service.getPostComments(1L, 10L, 0, 20)
        assertEquals(listOf("First", "Second"), page.content.map { it.content })
        verify(exactly = 1) { authorSummaryResolver.resolveAll(listOf(3L, 4L)) }
    }

    @Test
    fun `deleteComment enforces owner or post-author, checks postId match, and guards double delete`() {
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

        every { postCommentRepository.deleteByIdReturningCount(50L) } returnsMany listOf(1, 0)
        service.deleteComment(2L, 50L, expectedPostId = 10L) // post author moderation
        service.deleteComment(3L, 50L, expectedPostId = 10L) // concurrent second delete returns 0
        verify(exactly = 1) { postRepository.decrementCommentsCount(10L) }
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
