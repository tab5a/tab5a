package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.CommunitySearchRequest
import com.tab5a.backend.community.dto.CommunitySearchResultDto
import com.tab5a.backend.community.dto.CommunitySearchType
import com.tab5a.backend.community.dto.PagedFeedResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FeedSort
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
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
    private val userRepository: UserRepository,
    private val postResponseMapper: PostResponseMapper,
    private val kitchenRepository: KitchenRepository,
    private val imageStorageService: ImageStorageService,
    private val userFollowRepository: UserFollowRepository,
    ) {

    @Transactional(readOnly = true)
    fun getForYouFeed(
        currentUserId: Long?,
        category: PostCategory?,
        sort: FeedSort,
        page: Int,
        size: Int
    ): PagedFeedResponse {
        val pageable = PageRequest.of(
            page.coerceAtLeast(0),
            size.coerceIn(1, MAX_PAGE_SIZE)
        )

        val postsPage = when (sort) {
            FeedSort.LATEST -> postRepository.findForYouLatestPosts(category, pageable)
            FeedSort.TRENDING -> {
                val since = Instant.now().minus(TRENDING_WINDOW_HOURS, ChronoUnit.HOURS)
                postRepository.findForYouTrendingPosts(category, since, pageable)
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
        val pageable = PageRequest.of(
            page.coerceAtLeast(0),
            size.coerceIn(1, MAX_PAGE_SIZE)
        )

        val postsPage = postRepository.findFollowingPosts(
            currentUserId = currentUserId,
            status = FollowStatus.ACCEPTED,
            category = category,
            pageable = pageable
        )

        return buildPagedFeedResponse(postsPage, currentUserId)
    }

    @Transactional(readOnly = true)
    fun search(request: CommunitySearchRequest , currentUserId: Long): List<CommunitySearchResultDto> {
        val query = request.q.trim()
        if (query.isBlank()) return emptyList()

        val limit = PageRequest.of(0, 15)

        return when (request.type) {
            CommunitySearchType.USER -> {
                userRepository
                    .findByNameContainingIgnoreCaseAndDeletedAtIsNullAndIsBannedFalseAndIdNot(
                        name = query,
                        id = currentUserId,
                        pageable = limit
                    )
                    .map { user ->
                        CommunitySearchResultDto(
                            id = user.id,
                            name = user.name,
                            avatarUrl = imageStorageService.resolveUrl(user.profileImageKey),
                            type = CommunitySearchType.USER
                        )
                    }
            }

            CommunitySearchType.VENDOR -> {
                kitchenRepository
                    .findByNameContainingIgnoreCaseAndIsActiveTrue(query, limit)
                    .map { kitchen ->
                        CommunitySearchResultDto(
                            id = kitchen.id,
                            name = kitchen.name,
                            avatarUrl = imageStorageService.resolveUrl(kitchen.imageUrl),
                            type = CommunitySearchType.VENDOR
                        )
                    }
            }
        }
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

        val posts = postsPage.content
        val postIds = posts.map { checkNotNull(it.id) { "Loaded Post has null ID" } }

        val imagesByPostId = postImageRepository
            .findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(postIds)
            .groupBy { it.postId }

        val mentionsByPostId = postMentionRepository
            .findAllByPostIdIn(postIds)
            .groupBy { it.postId }

        val authorIds = posts.map { it.authorId }.distinct()
        val followStatusByAuthorId = if (currentUserId != null && authorIds.isNotEmpty()) {
            userFollowRepository
                .findAllByFollowerIdAndFollowingIdIn(currentUserId, authorIds)
                .filter { it.status == FollowStatus.ACCEPTED || it.status == FollowStatus.PENDING }
                .associate { it.followingId to it.status }
        } else {
            emptyMap()
        }

        val content = posts.map { post ->
            val id = checkNotNull(post.id) { "Loaded Post has null ID" }
            val author = userRepository.findById(post.authorId).orElseThrow {
                CommunityException(
                    status = HttpStatus.NOT_FOUND,
                    code = "USER_NOT_FOUND",
                    message = "Author with id ${post.authorId} was not found"
                )
            }

            val isLikedByMe = currentUserId != null && postLikeRepository.existsByUserIdAndPostId(currentUserId, id)
            val isBookmarked = currentUserId != null && postBookmarkRepository.existsByUserIdAndPostId(currentUserId, id)

            val latestComment = postCommentRepository.findFirstByPostIdOrderByCreatedAtDesc(id)
            val topComment = latestComment?.let { comment ->
                userRepository.findById(comment.authorId).orElse(null)?.let { commentAuthor ->
                    postResponseMapper.toCommentResponse(comment, commentAuthor)
                }
            }

            postResponseMapper.toPostResponse(
                post = post,
                author = author,
                images = imagesByPostId[id].orEmpty(),
                mentions = mentionsByPostId[id].orEmpty(),
                isLikedByMe = isLikedByMe,
                isBookmarked = isBookmarked,
                followStatus = followStatusByAuthorId[post.authorId],
                topComment = topComment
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
        private const val TRENDING_WINDOW_HOURS = 48L
    }
}

