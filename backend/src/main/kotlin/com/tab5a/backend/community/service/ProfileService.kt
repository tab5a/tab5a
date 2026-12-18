package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.HandleAvailabilityResponse
import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.PublicProfileResponse
import com.tab5a.backend.community.dto.UpdateProfileRequest
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.repository.FollowGraphRepository
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepostRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.multipart.MultipartFile
import java.util.Locale

@Service
class ProfileService(
    private val userRepository: UserRepository,
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val imageStorageService: ImageStorageService,
    private val imageValidationService: ImageValidationService,
    private val imageProcessingService: ImageProcessingService,
    private val followGraphRepository: FollowGraphRepository,
    private val postRepostRepository: PostRepostRepository? = null,
    private val postHydrator: PostHydrator? = null
) {

    companion object {
        const val DEFAULT_PAGE_SIZE = 10
        const val MAX_PAGE_SIZE = 50
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 50
        const val MAX_BIO_LENGTH = 160
        const val MAX_LOCATION_LENGTH = 100

        private val HANDLE_REGEX = Regex("^(?!\\.)[a-z0-9_.]{3,30}(?<!\\.)$")
        private val CONTROL_CHARS_REGEX = Regex("[\\p{Cntrl}]")
        val RESERVED_HANDLES = setOf("admin", "tab5a", "support", "help", "me", "settings", "api")

        fun normalizeHandle(raw: String): String =
            raw.trim().removePrefix("@").trim().lowercase(Locale.ROOT)

        fun isValidHandle(normalized: String): Boolean = HANDLE_REGEX.matches(normalized)
    }

    @Transactional(readOnly = true)
    fun getMyProfile(userId: Long): UserProfileResponse {
        val user = requireActiveUser(userId)
        return toProfileResponse(user)
    }

    @Transactional(readOnly = true)
    fun getMyPosts(userId: Long, page: Int = 0, size: Int = DEFAULT_PAGE_SIZE): PostsPageResponse {
        requireActiveUser(userId)
        return loadProfilePostsWithReposts(targetUserId = userId, viewerUserId = userId, page = page, size = size)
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

    @Transactional
    fun updateProfile(userId: Long, request: UpdateProfileRequest): UserProfileResponse {
        val user = requireActiveUser(userId)
        var changed = false

        if (request.name != null) {
            val cleanedName = request.name.replace(CONTROL_CHARS_REGEX, "").trim()
            if (cleanedName.length !in MIN_NAME_LENGTH..MAX_NAME_LENGTH) {
                throw CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "PROFILE_INVALID_NAME",
                    message = "Display name must be between $MIN_NAME_LENGTH and $MAX_NAME_LENGTH characters"
                )
            }
            if (user.name != cleanedName) {
                user.name = cleanedName
                changed = true
            }
        }

        if (request.handle != null) {
            val normalized = normalizeHandle(request.handle)
            if (normalized.isEmpty()) {
                if (user.handle != null) {
                    user.handle = null
                    changed = true
                }
            } else {
                if (!isValidHandle(normalized)) {
                    throw CommunityException(
                        status = HttpStatus.BAD_REQUEST,
                        code = "PROFILE_INVALID_HANDLE",
                        message = "Username must be 3–30 lowercase letters, numbers, dots, or underscores and cannot start or end with a dot"
                    )
                }
                if (normalized in RESERVED_HANDLES) {
                    throw CommunityException(
                        status = HttpStatus.BAD_REQUEST,
                        code = "PROFILE_HANDLE_RESERVED",
                        message = "This username is reserved"
                    )
                }
                if (user.handle != normalized && userRepository.existsByHandleAndIdNot(normalized, user.id)) {
                    throw CommunityException(
                        status = HttpStatus.CONFLICT,
                        code = "PROFILE_HANDLE_TAKEN",
                        message = "This username is already taken"
                    )
                }
                if (user.handle != normalized) {
                    user.handle = normalized
                    changed = true
                }
            }
        }

        if (request.bio != null) {
            val cleanedBio = request.bio.trim()
            if (cleanedBio.length > MAX_BIO_LENGTH) {
                throw CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "PROFILE_INVALID_BIO",
                    message = "Bio must be at most $MAX_BIO_LENGTH characters"
                )
            }
            val nextBio = cleanedBio.ifEmpty { null }
            if (user.bio != nextBio) {
                user.bio = nextBio
                changed = true
            }
        }

        if (request.location != null) {
            val cleanedLocation = request.location.trim()
            if (cleanedLocation.length > MAX_LOCATION_LENGTH) {
                throw CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "PROFILE_INVALID_LOCATION",
                    message = "Location must be at most $MAX_LOCATION_LENGTH characters"
                )
            }
            val nextLocation = cleanedLocation.ifEmpty { null }
            if (user.location != nextLocation) {
                user.location = nextLocation
                changed = true
            }
        }

        if (changed) {
            try {
                userRepository.saveAndFlush(user)
            } catch (ex: DataIntegrityViolationException) {
                throw CommunityException(
                    status = HttpStatus.CONFLICT,
                    code = "PROFILE_HANDLE_TAKEN",
                    message = "This username is already taken"
                )
            }
        }

        return toProfileResponse(user)
    }

    @Transactional(readOnly = true)
    fun checkHandleAvailability(userId: Long, rawHandle: String): HandleAvailabilityResponse {
        val normalized = normalizeHandle(rawHandle)
        if (normalized.isEmpty()) {
            return HandleAvailabilityResponse(
                handle = "",
                available = false,
                reason = "Username is required"
            )
        }
        if (!isValidHandle(normalized)) {
            return HandleAvailabilityResponse(
                handle = normalized,
                available = false,
                reason = "Use 3–30 letters, numbers, dots, or underscores (no leading/trailing dot)"
            )
        }
        if (normalized in RESERVED_HANDLES) {
            return HandleAvailabilityResponse(
                handle = normalized,
                available = false,
                reason = "This username is reserved"
            )
        }
        if (userRepository.existsByHandleAndIdNot(normalized, userId)) {
            return HandleAvailabilityResponse(
                handle = normalized,
                available = false,
                reason = "This username is already taken"
            )
        }
        return HandleAvailabilityResponse(handle = normalized, available = true, reason = null)
    }

    @Transactional
    fun updateAvatar(userId: Long, file: MultipartFile): UserProfileResponse {
        val user = requireActiveUser(userId)
        val validated = imageValidationService.validate(file)
        val processed = imageProcessingService.processAvatar(validated.bytes)
        val previousKey = user.profileImageKey?.trim()?.takeIf { it.isNotEmpty() }
        val newKey = imageStorageService.uploadProfileImage(userId, processed)

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        if (previousKey != null && previousKey != newKey) {
                            imageStorageService.deleteImagesSafely(previousKey)
                        }
                    }

                    override fun afterCompletion(status: Int) {
                        if (status != TransactionSynchronization.STATUS_COMMITTED) {
                            imageStorageService.deleteImagesSafely(newKey)
                        }
                    }
                }
            )
            user.profileImageKey = newKey
            userRepository.save(user)
        } else {
            try {
                user.profileImageKey = newKey
                userRepository.save(user)
            } catch (ex: RuntimeException) {
                imageStorageService.deleteImagesSafely(newKey)
                throw ex
            }
            if (previousKey != null && previousKey != newKey) {
                imageStorageService.deleteImagesSafely(previousKey)
            }
        }

        return toProfileResponse(user)
    }

    @Transactional
    fun removeAvatar(userId: Long): UserProfileResponse {
        val user = requireActiveUser(userId)
        val previousKey = user.profileImageKey?.trim()?.takeIf { it.isNotEmpty() }
        if (previousKey != null) {
            user.profileImageKey = null
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                    object : TransactionSynchronization {
                        override fun afterCommit() {
                            imageStorageService.deleteImagesSafely(previousKey)
                        }
                    }
                )
                userRepository.save(user)
            } else {
                userRepository.save(user)
                imageStorageService.deleteImagesSafely(previousKey)
            }
        }
        return toProfileResponse(user)
    }

    @Transactional(readOnly = true)
    fun getPublicProfile(viewerId: Long, targetUserId: Long): PublicProfileResponse {
        val target = requireVisibleUser(viewerId, targetUserId)
        val isMe = viewerId == target.id
        val outgoing = if (isMe) null else followGraphRepository.findByFollowerIdAndFollowingId(viewerId, target.id)
        val followStatusByMe = outgoing?.status
            ?.takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
            ?.name
        val followsMe = if (isMe) {
            false
        } else {
            followGraphRepository.existsByFollowerIdAndFollowingIdAndStatus(target.id, viewerId, FollowStatus.ACCEPTED)
        }
        val canViewContent = isMe || !target.isPrivate || followStatusByMe == FollowStatus.ACCEPTED.name
        val postsCount = postRepository.countByAuthorId(target.id)
        val ownedKitchen = authorSummaryResolver.resolveOwnedKitchen(target)

        return PublicProfileResponse(
            id = target.id,
            name = target.name,
            handle = target.handle?.trim()?.takeIf { it.isNotEmpty() },
            role = target.role,
            bio = target.bio?.trim()?.takeIf { it.isNotEmpty() },
            location = target.location?.trim()?.takeIf { it.isNotEmpty() },
            profileImageUrl = imageStorageService.resolveUrl(target.profileImageKey),
            isPrivate = target.isPrivate,
            isVerified = target.isVerified,
            postsCount = postsCount,
            followersCount = target.followersCount,
            followingCount = target.followingCount,
            ownedKitchen = ownedKitchen,
            createdAt = target.createdAt,
            isMe = isMe,
            followStatusByMe = followStatusByMe,
            followsMe = followsMe,
            canViewContent = canViewContent
        )
    }

    @Transactional(readOnly = true)
    fun getUserPosts(
        viewerId: Long,
        targetUserId: Long,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): PostsPageResponse {
        val target = requireVisibleUser(viewerId, targetUserId)
        if (!canViewContent(viewerId, target)) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "PROFILE_PRIVATE",
                message = "This account is private"
            )
        }
        return loadProfilePostsWithReposts(targetUserId = target.id, viewerUserId = viewerId, page = page, size = size)
    }

    private fun loadProfilePostsWithReposts(
        targetUserId: Long,
        viewerUserId: Long,
        page: Int,
        size: Int
    ): PostsPageResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        if (postRepostRepository != null && postHydrator != null) {
            val window = ((safePage + 1) * safeSize).coerceAtMost(500)
            val windowPageable = PageRequest.of(0, window)
            val postsPage = postRepository.findAllByAuthorIdOrderByCreatedAtDescIdDesc(targetUserId, windowPageable)
            val repostsPage = postRepostRepository.findVisibleRepostsByUser(
                targetUserId = targetUserId,
                viewerId = viewerUserId,
                acceptedStatus = FollowStatus.ACCEPTED,
                pageable = windowPageable
            )
            val merged = postHydrator.mergeSlice(postsPage, repostsPage, safePage, safeSize)
            val content = postHydrator.hydrate(
                entries = merged.entries,
                viewerUserId = viewerUserId,
                includeTopComment = false,
                includeFollowStatus = false,
                allBookmarked = false,
                dropMissingAuthor = false
            )
            return PostsPageResponse(
                content = content,
                page = safePage,
                size = safeSize,
                totalElements = merged.totalElements,
                totalPages = merged.totalPages,
                hasNext = merged.hasNext
            )
        }
        val pageable = PageRequest.of(safePage, safeSize)
        val postsPage = postRepository.findAllByAuthorIdOrderByCreatedAtDescIdDesc(targetUserId, pageable)
        return toPostsPageResponse(postsPage, viewerUserId = viewerUserId, allBookmarked = false)
    }

    private fun canViewContent(viewerId: Long, target: User): Boolean =
        viewerId == target.id ||
            !target.isPrivate ||
            followGraphRepository.existsByFollowerIdAndFollowingIdAndStatus(viewerId, target.id, FollowStatus.ACCEPTED)

    private fun requireVisibleUser(viewerId: Long, targetUserId: Long): User {
        val user = requireActiveUser(targetUserId)
        if (user.isBanned && viewerId != user.id) {
            throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "PROFILE_NOT_FOUND",
                message = "Profile not found for user $targetUserId"
            )
        }
        return user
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
        val postsCount = postRepository.countByAuthorId(user.id)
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

        if (postHydrator != null) {
            val responses = postHydrator.hydrate(
                entries = posts.map { PostFeedEntry(it) },
                viewerUserId = viewerUserId,
                includeTopComment = false,
                includeFollowStatus = false,
                allBookmarked = allBookmarked,
                dropMissingAuthor = false
            )
            return PostsPageResponse(
                content = responses,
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
                isLikedByMe = postId in likedPostIds,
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
