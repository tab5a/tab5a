package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FeedAudience
import com.tab5a.backend.community.model.FeedSort
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class CommunityFeedService(
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val postCommentRepository: PostCommentRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val userFollowRepository: UserFollowRepository,
    private val postResponseMapper: PostResponseMapper,
    private val postRepostRepository: PostRepostRepository? = null,
    private val postHydrator: PostHydrator? = null
) {

    @Transactional(readOnly = true)
    fun getForYouFeed(
        currentUserId: Long?,
        category: PostCategory?,
        sort: FeedSort,
        page: Int,
        size: Int,
        audience: FeedAudience = FeedAudience.ALL,
        query: String? = null
    ): PagedFeedResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val pattern = CommunityTextSanitizer.toLikePattern(query, MAX_QUERY_LENGTH)

        // Include plain reposts in LATEST browse feed (when not filtering by text query); keep TRENDING to original/quote posts.
        if (sort == FeedSort.LATEST && pattern == null && postRepostRepository != null && postHydrator != null) {
            val window = ((safePage + 1) * safeSize).coerceAtMost(MAX_MERGE_WINDOW)
            val windowPageable = PageRequest.of(0, window)
            val postsPage = postRepository.findForYouLatestPosts(
                category = category,
                audience = audience.name,
                pattern = null,
                pageable = windowPageable
            )
            val repostsPage = postRepostRepository.findRecentVisibleReposts(
                category = category,
                audience = audience.name,
                pageable = windowPageable
            )
            val merged = postHydrator.mergeSlice(postsPage, repostsPage, safePage, safeSize)
            val content = postHydrator.hydrate(merged.entries, currentUserId)
            return PagedFeedResponse(
                content = content,
                page = safePage,
                size = safeSize,
                totalElements = merged.totalElements,
                totalPages = merged.totalPages,
                hasNext = merged.hasNext
            )
        }

        val pageable = PageRequest.of(safePage, safeSize)
        val postsPage = when (sort) {
            FeedSort.LATEST -> postRepository.findForYouLatestPosts(
                category = category,
                audience = audience.name,
                pattern = pattern,
                pageable = pageable
            )
            FeedSort.TRENDING -> {
                val since = Instant.now().minus(TRENDING_WINDOW_HOURS, ChronoUnit.HOURS)
                postRepository.findForYouTrendingPosts(
                    category = category,
                    since = since,
                    audience = audience.name,
                    pattern = pattern,
                    pageable = pageable
                )
            }
        }

        return buildPagedFeedResponse(postsPage, currentUserId)
    }

    @Transactional(readOnly = true)
    fun getFollowingFeed(
        currentUserId: Long,
        category: PostCategory?,
        page: Int,
        size: Int
    ): PagedFeedResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)

        if (postRepostRepository != null && postHydrator != null) {
            val window = ((safePage + 1) * safeSize).coerceAtMost(MAX_MERGE_WINDOW)
            val windowPageable = PageRequest.of(0, window)
            val postsPage = postRepository.findFollowingPosts(
                currentUserId = currentUserId,
                status = FollowStatus.ACCEPTED,
                category = category,
                pageable = windowPageable
            )
            val repostsPage = postRepostRepository.findFollowingReposts(
                currentUserId = currentUserId,
                status = FollowStatus.ACCEPTED,
                category = category,
                pageable = windowPageable
            )
            val merged = postHydrator.mergeSlice(postsPage, repostsPage, safePage, safeSize)
            val content = postHydrator.hydrate(merged.entries, currentUserId)
            return PagedFeedResponse(
                content = content,
                page = safePage,
                size = safeSize,
                totalElements = merged.totalElements,
                totalPages = merged.totalPages,
                hasNext = merged.hasNext
            )
        }

        val pageable = PageRequest.of(safePage, safeSize)
        val postsPage = postRepository.findFollowingPosts(
            currentUserId = currentUserId,
            status = FollowStatus.ACCEPTED,
            category = category,
            pageable = pageable
        )

        return buildPagedFeedResponse(postsPage, currentUserId)
    }

    private fun buildPagedFeedResponse(postsPage: Page<Post>, currentUserId: Long?): PagedFeedResponse {
        if (postsPage.isEmpty) {
            return PagedFeedResponse(
                content = emptyList(),
                page = postsPage.number,
                size = postsPage.size,
                totalElements = postsPage.totalElements,
                totalPages = postsPage.totalPages,
                hasNext = postsPage.hasNext()
            )
        }

        if (postHydrator != null) {
            val content = postHydrator.hydrate(postsPage.content.map { PostFeedEntry(it) }, currentUserId)
            return PagedFeedResponse(
                content = content,
                page = postsPage.number,
                size = postsPage.size,
                totalElements = postsPage.totalElements,
                totalPages = postsPage.totalPages,
                hasNext = postsPage.hasNext()
            )
        }

        val posts = postsPage.content
        val postIds = posts.map { checkNotNull(it.id) { "Loaded Post has null ID" } }
        val imagesByPostId = postImageRepository
            .findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(postIds)
            .groupBy { it.postId }
        val mentionsByPostId = postMentionRepository
            .findAllByPostIdIn(postIds)
            .groupBy { it.postId }
        val likedPostIds = if (currentUserId != null) {
            postLikeRepository.findLikedPostIds(currentUserId, postIds).toHashSet()
        } else {
            emptySet()
        }
        val bookmarkedPostIds = if (currentUserId != null) {
            postBookmarkRepository.findBookmarkedPostIds(currentUserId, postIds).toHashSet()
        } else {
            emptySet()
        }
        val latestCommentByPostId = postCommentRepository
            .findLatestByPostIdIn(postIds)
            .associateBy { it.postId }
        val allUserIds = buildSet {
            posts.forEach { add(it.authorId) }
            latestCommentByPostId.values.forEach { add(it.authorId) }
        }
        val authorsById = authorSummaryResolver.resolveAll(allUserIds)
        val followStatusByAuthorId = if (currentUserId != null) {
            val nonSelfAuthorIds = posts.map { it.authorId }.filter { it != currentUserId }.distinct()
            if (nonSelfAuthorIds.isEmpty()) {
                emptyMap()
            } else {
                userFollowRepository.findAllByFollowerIdAndFollowingIdIn(currentUserId, nonSelfAuthorIds)
                    .mapNotNull { follow ->
                        follow.status
                            .takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                            ?.let { follow.followingId to it.name }
                    }
                    .toMap()
            }
        } else {
            emptyMap()
        }

        val content = posts.mapNotNull { post ->
            val id = checkNotNull(post.id) { "Loaded Post has null ID" }
            val author = authorsById[post.authorId] ?: return@mapNotNull null
            val topComment = latestCommentByPostId[id]?.let { comment ->
                authorsById[comment.authorId]?.let { commentAuthor ->
                    postResponseMapper.toCommentResponse(comment, commentAuthor)
                }
            }
            postResponseMapper.toPostResponse(
                post = post,
                author = author,
                images = imagesByPostId[id].orEmpty(),
                mentions = mentionsByPostId[id].orEmpty(),
                isLikedByMe = id in likedPostIds,
                isBookmarked = id in bookmarkedPostIds,
                topComment = topComment,
                authorFollowStatus = followStatusByAuthorId[post.authorId]
            )
        }

        return PagedFeedResponse(
            content = content,
            page = postsPage.number,
            size = postsPage.size,
            totalElements = postsPage.totalElements,
            totalPages = postsPage.totalPages,
            hasNext = postsPage.hasNext()
        )
    }

    companion object {
        private const val MAX_PAGE_SIZE = 50
        private const val MAX_QUERY_LENGTH = 100
        private const val MAX_MERGE_WINDOW = 500
        private const val TRENDING_WINDOW_HOURS = 48L
    }
}
