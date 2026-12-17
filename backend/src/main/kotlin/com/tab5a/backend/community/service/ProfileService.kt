package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ProfileService(
    private val userRepository: UserRepository,
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val imageStorageService: ImageStorageService
) {

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
        const val MAX_PAGE_SIZE = 50
    }

    @Transactional(readOnly = true)
    fun getMyProfile(userId: Long): UserProfileResponse {
        val user = requireActiveUser(userId)
        return toProfileResponse(user)
    }

    @Transactional(readOnly = true)
    fun getMyPosts(userId: Long, page: Int = 0, size: Int = DEFAULT_PAGE_SIZE): PostsPageResponse {
        requireActiveUser(userId)
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val postsPage = postRepository.findAllByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(userId, pageable)
        return toPostsPageResponse(postsPage, viewerUserId = userId, allBookmarked = false)
    }

    @Transactional(readOnly = true)
    fun getMySavedPosts(userId: Long, page: Int = 0, size: Int = DEFAULT_PAGE_SIZE): PostsPageResponse {
        requireActiveUser(userId)
        val pageable = PageRequest.of(page.coerceAtLeast(0), size.coerceIn(1, MAX_PAGE_SIZE))
        val postsPage = postBookmarkRepository.findVisibleBookmarkedPosts(userId, pageable)
        return toPostsPageResponse(postsPage, viewerUserId = userId, allBookmarked = true)
    }

    @Transactional
    fun updatePrivacy(userId: Long, isPrivate: Boolean): UserProfileResponse {
        val user = requireActiveUser(userId)
        if (user.isPrivate != isPrivate) {
            user.isPrivate = isPrivate
            userRepository.save(user)
        }
        return toProfileResponse(user)
    }

    private fun requireActiveUser(userId: Long): User {
        val user = userRepository.findById(userId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "PROFILE_NOT_FOUND",
                message = "Profile not found for user $userId"
            )
        }
        if (user.isDeleted) {
            throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "PROFILE_NOT_FOUND",
                message = "Profile not found for user $userId"
            )
        }
        return user
    }

    private fun toProfileResponse(user: User): UserProfileResponse {
        val postsCount = postRepository.countByAuthorIdAndDeletedAtIsNull(user.id)
        val savedPostsCount = postBookmarkRepository.countVisibleByUserId(user.id)
        val ownedKitchen = authorSummaryResolver.resolveOwnedKitchen(user)

        return UserProfileResponse(
            id = user.id,
            name = user.name,
            handle = user.handle?.trim()?.takeIf { it.isNotEmpty() },
            email = user.email,
            role = user.role,
            bio = user.bio?.trim()?.takeIf { it.isNotEmpty() },
            location = user.location?.trim()?.takeIf { it.isNotEmpty() },
            profileImageUrl = imageStorageService.resolveUrl(user.profileImageKey),
            isPrivate = user.isPrivate,
            isVerified = user.isVerified,
            postsCount = postsCount,
            savedPostsCount = savedPostsCount,
            followersCount = user.followersCount,
            followingCount = user.followingCount,
            ownedKitchen = ownedKitchen,
            createdAt = user.createdAt
        )
    }

    private fun toPostsPageResponse(
        postsPage: Page<Post>,
        viewerUserId: Long,
        allBookmarked: Boolean
    ): PostsPageResponse {
        val posts = postsPage.content
        if (posts.isEmpty()) {
            return PostsPageResponse(
                content = emptyList(),
                page = postsPage.number,
                size = postsPage.size,
                totalElements = postsPage.totalElements,
                totalPages = postsPage.totalPages,
                hasNext = postsPage.hasNext()
            )
        }

        val postIds = posts.mapNotNull { it.id }
        val imagesByPostId = if (postIds.isEmpty()) {
            emptyMap()
        } else {
            postImageRepository.findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(postIds)
                .groupBy { it.postId }
        }
        val mentionsByPostId = if (postIds.isEmpty()) {
            emptyMap()
        } else {
            postMentionRepository.findAllByPostIdIn(postIds)
                .groupBy { it.postId }
        }
        val likedPostIds = if (postIds.isEmpty()) {
            emptySet()
        } else {
            postLikeRepository.findLikedPostIds(viewerUserId, postIds).toHashSet()
        }
        val bookmarkedPostIds = when {
            allBookmarked -> postIds.toHashSet()
            postIds.isEmpty() -> emptySet()
            else -> postBookmarkRepository.findBookmarkedPostIds(viewerUserId, postIds).toHashSet()
        }
        val authorsById = authorSummaryResolver.resolveAll(posts.map { it.authorId })

        val responses = posts.map { post ->
            val postId = checkNotNull(post.id) { "Persisted post has null ID" }
            val mentions = mentionsByPostId[postId].orEmpty()
            PostResponse(
                id = postId,
                authorId = post.authorId,
                author = authorsById[post.authorId],
                category = post.category,
                title = post.title,
                caption = post.caption,
                isPublic = post.isPublic,
                prepTimeBadge = post.prepTimeBadge,
                kitchenId = post.kitchenId,
                isRecommended = post.isRecommended,
                likesCount = post.likesCount,
                commentsCount = post.commentsCount,
                isLiked = postId in likedPostIds,
                isBookmarked = postId in bookmarkedPostIds,
                images = imagesByPostId[postId].orEmpty().map { img ->
                    PostImageResponse(
                        id = checkNotNull(img.id) { "Persisted PostImage has null ID" },
                        imageKey = img.imageKey,
                        thumbnailKey = img.thumbnailKey,
                        imageUrl = imageStorageService.resolveUrl(img.imageKey),
                        thumbnailUrl = imageStorageService.resolveUrl(img.thumbnailKey),
                        displayOrder = img.displayOrder
                    )
                },
                mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
                mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
                createdAt = post.createdAt
            )
        }

        return PostsPageResponse(
            content = responses,
            page = postsPage.number,
            size = postsPage.size,
            totalElements = postsPage.totalElements,
            totalPages = postsPage.totalPages,
            hasNext = postsPage.hasNext()
        )
    }
}
