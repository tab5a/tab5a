package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FeedAudience
import com.tab5a.backend.community.model.FeedSort
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostRepost
import com.tab5a.backend.community.model.UserFollow
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.identity.repository.UserRepository
import java.time.Instant
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.image.service.ImageStorageService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest

class CommunityFeedServiceTest {

    private val postRepository: PostRepository = mockk()
    private val postImageRepository: PostImageRepository = mockk(relaxed = true)
    private val postMentionRepository: PostMentionRepository = mockk(relaxed = true)
    private val postLikeRepository: PostLikeRepository = mockk(relaxed = true)
    private val postBookmarkRepository: PostBookmarkRepository = mockk(relaxed = true)
    private val postCommentRepository: PostCommentRepository = mockk(relaxed = true)
    private val authorSummaryResolver: AuthorSummaryResolver = mockk()
    private val userFollowRepository: UserFollowRepository = mockk()
    private val imageStorageService: ImageStorageService = mockk(relaxed = true)
    private val mapper = PostResponseMapper(imageStorageService, authorSummaryResolver)

    private val service = CommunityFeedService(
        postRepository = postRepository,
        postImageRepository = postImageRepository,
        postMentionRepository = postMentionRepository,
        postLikeRepository = postLikeRepository,
        postBookmarkRepository = postBookmarkRepository,
        postCommentRepository = postCommentRepository,
        authorSummaryResolver = authorSummaryResolver,
        userFollowRepository = userFollowRepository,
        postResponseMapper = mapper
    )

    @Test
    fun `getForYouFeed forwards audience and escaped search pattern and batches authors and follow statuses`() {
        val viewerId = 1L
        val vendorPost = Post(id = 10L, authorId = 2L, category = PostCategory.RECIPES, caption = "50% off koshary")
        val ownPost = Post(id = 11L, authorId = 1L, category = PostCategory.REVIEWS, caption = "Loved it")
        val page = PageImpl(listOf(vendorPost, ownPost), PageRequest.of(0, 10), 2)

        every {
            postRepository.findForYouLatestPosts(
                category = PostCategory.RECIPES,
                audience = "KITCHENS",
                pattern = "%50!%!_osh%",
                pageable = any()
            )
        } returns page

        every { postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(listOf(10L, 11L)) } returns emptyList()
        every { postMentionRepository.findAllByPostIdIn(listOf(10L, 11L)) } returns emptyList()
        every { postLikeRepository.findLikedPostIds(viewerId, listOf(10L, 11L)) } returns listOf(10L)
        every { postBookmarkRepository.findBookmarkedPostIds(viewerId, listOf(10L, 11L)) } returns emptyList()
        every { postCommentRepository.findLatestByPostIdIn(listOf(10L, 11L)) } returns emptyList()
        every { authorSummaryResolver.resolveAll(setOf(2L, 1L)) } returns mapOf(
            2L to AuthorSummaryDto(
                id = 2L,
                name = "Chef Nadia",
                handle = "nadia",
                role = Role.VENDOR,
                profileImageUrl = null,
                isVerified = true,
                ownedKitchen = OwnedKitchenSummaryDto(77L, "Nadia's Kitchen", "Maadi", null, true)
            ),
            1L to AuthorSummaryDto(
                id = 1L,
                name = "Omar",
                handle = "omar",
                role = Role.CUSTOMER,
                profileImageUrl = null,
                isVerified = false,
                ownedKitchen = null
            )
        )
        every { userFollowRepository.findAllByFollowerIdAndFollowingIdIn(viewerId, listOf(2L)) } returns listOf(
            UserFollow(id = 5L, followerId = 1L, followingId = 2L, status = FollowStatus.PENDING)
        )

        val result = service.getForYouFeed(
            currentUserId = viewerId,
            category = PostCategory.RECIPES,
            sort = FeedSort.LATEST,
            page = 0,
            size = 10,
            audience = FeedAudience.KITCHENS,
            query = "50%_osh"
        )

        assertEquals(2, result.content.size)
        assertEquals("Nadia's Kitchen", result.content[0].author?.ownedKitchen?.name)
        assertEquals(77L, result.content[0].author?.ownedKitchen?.id)
        assertEquals("PENDING", result.content[0].authorFollowStatus)
        assertEquals(true, result.content[0].isLikedByMe)

        assertNull(result.content[1].author?.ownedKitchen)
        assertNull(result.content[1].authorFollowStatus)

        // Verify batched zero-N+1 resolution
        verify(exactly = 1) { authorSummaryResolver.resolveAll(setOf(2L, 1L)) }
        verify(exactly = 0) { authorSummaryResolver.resolveOne(any()) }
        verify(exactly = 0) { postLikeRepository.existsByUserIdAndPostId(any(), any()) }
        verify(exactly = 0) { postBookmarkRepository.existsByUserIdAndPostId(any(), any()) }
    }

    @Test
    fun `getForYouFeed merges reposts in LATEST, marks deleted quoted post unavailable, and excludes reposts in TRENDING`() {
        val repostRepo: PostRepostRepository = mockk()
        val userRepo: UserRepository = mockk()
        val hydrator = PostHydrator(
            postRepository = postRepository,
            postImageRepository = postImageRepository,
            postMentionRepository = postMentionRepository,
            postLikeRepository = postLikeRepository,
            postBookmarkRepository = postBookmarkRepository,
            postRepostRepository = repostRepo,
            postCommentRepository = postCommentRepository,
            authorSummaryResolver = authorSummaryResolver,
            userFollowRepository = userFollowRepository,
            userRepository = userRepo,
            postResponseMapper = mapper
        )
        val mergedService = CommunityFeedService(
            postRepository = postRepository,
            postImageRepository = postImageRepository,
            postMentionRepository = postMentionRepository,
            postLikeRepository = postLikeRepository,
            postBookmarkRepository = postBookmarkRepository,
            postCommentRepository = postCommentRepository,
            authorSummaryResolver = authorSummaryResolver,
            userFollowRepository = userFollowRepository,
            postResponseMapper = mapper,
            postRepostRepository = repostRepo,
            postHydrator = hydrator
        )

        val quoteOfDeleted = Post(
            id = 20L,
            authorId = 2L,
            category = PostCategory.RECIPES,
            caption = "My take",
            quotedPostId = null,
            hasQuotedPost = true,
            createdAt = Instant.ofEpochSecond(100)
        )
        val repost = PostRepost(id = 1L, userId = 3L, postId = 20L, createdAt = Instant.ofEpochSecond(200))

        every { postRepository.findForYouLatestPosts(null, "ALL", null, any()) } returns
            PageImpl(listOf(quoteOfDeleted), PageRequest.of(0, 10), 1)
        every { repostRepo.findRecentVisibleReposts(null, "ALL", any()) } returns
            PageImpl(listOf(repost), PageRequest.of(0, 10), 1)
        every { postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(listOf(20L)) } returns emptyList()
        every { postMentionRepository.findAllByPostIdIn(listOf(20L)) } returns emptyList()
        every { postLikeRepository.findLikedPostIds(1L, listOf(20L)) } returns emptyList()
        every { postBookmarkRepository.findBookmarkedPostIds(1L, listOf(20L)) } returns emptyList()
        every { repostRepo.findRepostedPostIds(1L, listOf(20L)) } returns emptyList()
        every { postCommentRepository.findLatestByPostIdIn(listOf(20L)) } returns emptyList()
        every { userFollowRepository.findAllByFollowerIdAndFollowingIdIn(1L, listOf(2L)) } returns emptyList()
        every { authorSummaryResolver.resolveAll(setOf(2L, 3L)) } returns mapOf(
            2L to AuthorSummaryDto(2L, "Chef", null, Role.VENDOR, null, true, null),
            3L to AuthorSummaryDto(3L, "Reposter", null, Role.CUSTOMER, null, false, null)
        )

        val latest = mergedService.getForYouFeed(1L, null, FeedSort.LATEST, 0, 10)
        assertEquals(2, latest.content.size)
        assertEquals("Reposter", latest.content[0].repostedBy?.name)
        assertEquals("repost_3_20", latest.content[0].feedItemKey)
        assertNull(latest.content[1].repostedBy)
        assertEquals("post_20", latest.content[1].feedItemKey)
        assertEquals(true, latest.content[1].hasQuotedPost)
        assertNull(latest.content[1].quotedPost)

        every { postRepository.findForYouTrendingPosts(null, any(), "ALL", null, any()) } returns
            PageImpl(emptyList(), PageRequest.of(0, 10), 0)
        mergedService.getForYouFeed(1L, null, FeedSort.TRENDING, 0, 10)
        verify(exactly = 1) { repostRepo.findRecentVisibleReposts(any(), any(), any()) }
    }
}
