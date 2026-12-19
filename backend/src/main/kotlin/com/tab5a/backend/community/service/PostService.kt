package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.PostMentionDto
import com.tab5a.backend.community.dto.PostMentionRequest
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.dto.UploadedPostImageResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.mapper.PostResponseMapper
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostCommentRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.time.Instant
import com.tab5a.backend.identity.repository.UserRepository

@Service
class PostService(
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val postCommentRepository: PostCommentRepository,
    private val userFollowRepository: UserFollowRepository,
    private val userRepository: UserRepository,
    private val postResponseMapper: PostResponseMapper,
    private val imageValidationService: ImageValidationService,
    private val imageProcessingService: ImageProcessingService,
    private val imageStorageService: ImageStorageService,
    private val postHydrator: PostHydrator? = null,
    private val kitchenRepository: KitchenRepository? = null
) {
    companion object {
        const val MAX_POST_IMAGES = 5
        private fun mentionKey(userId: Long?, kitchenId: Long?): String =
            if (userId != null) "U:$userId" else "K:${kitchenId ?: -1L}"
    }

    fun uploadPostImages(userId: Long, files: List<MultipartFile>): List<UploadedPostImageResponse> {
        if (files.isEmpty()) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "POST_IMAGES_EMPTY",
                message = "Upload failed: at least one image is required"
            )
        }

        if (files.size > MAX_POST_IMAGES) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "POST_IMAGES_LIMIT_EXCEEDED",
                message = "Upload failed: maximum $MAX_POST_IMAGES images allowed per post"
            )
        }

        val processedImages = files
            .map { imageValidationService.validate(it) }
            .map { imageProcessingService.processImage(it.bytes) }

        val uploadedKeys = imageStorageService.uploadPostImages(userId, processedImages)

        return uploadedKeys.map { keys ->
            UploadedPostImageResponse(
                imageKey = keys.imageKey,
                thumbnailKey = keys.thumbnailKey,
                imageUrl = imageStorageService.resolveUrl(keys.imageKey),
                thumbnailUrl = imageStorageService.resolveUrl(keys.thumbnailKey)
            )
        }
    }

    @Transactional
    fun createPost(userId: Long, request: CreatePostRequest): PostResponse {
        val cleanTitle = request.title?.let(CommunityTextSanitizer::sanitize)?.takeIf { it.isNotEmpty() }
        val cleanCaption = request.caption?.let(CommunityTextSanitizer::sanitize)?.takeIf { it.isNotEmpty() }

        if (cleanTitle == null && cleanCaption == null && request.images.isEmpty()) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "POST_CONTENT_EMPTY",
                message = "Create post failed: title, caption, and images are empty; you must provide at least one of them"
            )
        }

        if (request.category == PostCategory.REVIEWS && request.kitchenId != null && request.isRecommended == null) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "REVIEW_RECOMMENDATION_REQUIRED",
                message = "Create post failed: isRecommended is required when reviewing a specific kitchen"
            )
        }

        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "USER_NOT_FOUND",
                message = "Create post failed: user with id $userId was not found"
            )
        }

        val resolvedIsPublic = if (author.isPrivate) {
            request.isPublic ?: false
        } else {
            true
        }

        val cleanPrepTimeBadge = if (request.category == PostCategory.RECIPES) {
            request.prepTimeBadge?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }

        val quotedPost = request.quotedPostId?.let { qId ->
            val target = postRepository.findById(qId).orElseThrow {
                CommunityException(
                    status = HttpStatus.NOT_FOUND,
                    code = "QUOTED_POST_NOT_FOUND",
                    message = "Quoted post with id $qId was not found"
                )
            }
            val targetAuthor = userRepository.findById(target.authorId).orElseThrow {
                CommunityException(
                    status = HttpStatus.NOT_FOUND,
                    code = "QUOTED_POST_NOT_FOUND",
                    message = "Quoted post with id $qId was not found"
                )
            }
            if (targetAuthor.isDeleted || targetAuthor.isBanned || !canViewPost(target, targetAuthor, userId)) {
                throw CommunityException(
                    status = HttpStatus.FORBIDDEN,
                    code = "QUOTED_POST_FORBIDDEN",
                    message = "You do not have permission to quote post $qId"
                )
            }
            target to targetAuthor
        }

        val normalizedMentions = normalizeMentionInputs(
            structured = request.mentions,
            legacyUserIds = request.mentionedUserIds,
            legacyKitchenIds = request.mentionedKitchenIds
        )
        val validatedMentions = validateMentions(normalizedMentions, existingUserIds = emptySet(), existingKitchenIds = emptySet())

        val savedPost = postRepository.save(
            Post(
                authorId = userId,
                category = request.category,
                title = cleanTitle,
                caption = cleanCaption,
                isPublic = resolvedIsPublic,
                prepTimeBadge = cleanPrepTimeBadge,
                kitchenId = if (request.category == PostCategory.REVIEWS) request.kitchenId else null,
                isRecommended = if (request.category == PostCategory.REVIEWS) request.isRecommended else null,
                quotedPostId = quotedPost?.first?.id,
                hasQuotedPost = quotedPost != null
            )
        )

        quotedPost?.first?.id?.let { qId ->
            postRepository.incrementQuotesCount(qId)
        }

        val postId = checkNotNull(savedPost.id) {
            "Post was saved but generated ID is null"
        }

        val savedImages = if (request.images.isNotEmpty()) {
            val entities = request.images.mapIndexed { index, img ->
                PostImage(
                    postId = postId,
                    imageKey = img.imageKey.trim(),
                    thumbnailKey = img.thumbnailKey?.trim(),
                    displayOrder = index
                )
            }
            postImageRepository.saveAll(entities)
        } else {
            emptyList()
        }

        val allMentions = validatedMentions.map { item ->
            PostMention(
                postId = postId,
                mentionedUserId = item.userId,
                mentionedKitchenId = item.kitchenId,
                label = item.label
            )
        }

        if (allMentions.isNotEmpty()) {
            postMentionRepository.saveAll(allMentions)
        }

        if (postHydrator != null) {
            postMentionRepository.flush()
            return postHydrator.hydrateSingle(savedPost, userId)
        }

        val quotedSummary = quotedPost?.let { (target, targetAuthor) ->
            val qId = checkNotNull(target.id)
            val qImages = postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(qId)
            postResponseMapper.toQuotedPostSummary(target, postResponseMapper.toAuthorResponse(targetAuthor), qImages)
        }

        return postResponseMapper.toPostResponse(
            post = savedPost,
            author = author,
            images = savedImages,
            mentions = allMentions,
            resolvedMentions = validatedMentions.map { it.toDto() },
            quotedPost = quotedSummary
        )
    }


    @Transactional
    fun deletePost(userId: Long, postId: Long) {
        val post = postRepository.findById(postId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "POST_NOT_FOUND",
                message = "Delete post failed: post with id $postId was not found"
            )
        }

        if (post.authorId != userId) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "POST_DELETE_FORBIDDEN",
                message = "Delete post failed: user $userId is not the owner of post $postId"
            )
        }

        val images = postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(postId)
        val keysToDelete = images.flatMap { listOfNotNull(it.imageKey, it.thumbnailKey) }


        val quotedPostId = post.quotedPostId
        postMentionRepository.deleteAllByPostId(postId)
        postImageRepository.deleteAllByPostId(postId)
        postRepository.delete(post)
        if (quotedPostId != null) {
            postRepository.decrementQuotesCount(quotedPostId)
        }

        if (keysToDelete.isNotEmpty()) {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                    override fun afterCommit() {
                        imageStorageService.deleteImagesSafely(*keysToDelete.toTypedArray())
                    }
                })
            } else {
                imageStorageService.deleteImagesSafely(*keysToDelete.toTypedArray())
            }
        }
    }

    @Transactional
    fun updatePost(userId: Long, postId: Long, request: UpdatePostRequest): PostResponse {
        val post = postRepository.findById(postId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "POST_NOT_FOUND",
                message = "Update post failed: post with id $postId was not found"
            )
        }

        if (post.authorId != userId) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "POST_EDIT_FORBIDDEN",
                message = "Update post failed: user $userId is not the owner of post $postId"
            )
        }

        val cleanTitle = request.title?.let(CommunityTextSanitizer::sanitize)?.takeIf { it.isNotEmpty() }
        val cleanCaption = request.caption?.let(CommunityTextSanitizer::sanitize)?.takeIf { it.isNotEmpty() }

        if (cleanTitle == null && cleanCaption == null && request.images.isEmpty()) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "POST_CONTENT_EMPTY",
                message = "Update post failed: title, caption, and images are empty; you must provide at least one of them"
            )
        }

        if (request.category == PostCategory.REVIEWS && request.kitchenId != null && request.isRecommended == null) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "REVIEW_RECOMMENDATION_REQUIRED",
                message = "Update post failed: isRecommended is required when reviewing a specific kitchen"
            )
        }


        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "USER_NOT_FOUND",
                message = "Update post failed: user with id $userId was not found"
            )
        }

        val oldMentions = postMentionRepository.findAllByPostId(postId)
        val oldUserIds = oldMentions.mapNotNull { it.mentionedUserId }.toSet()
        val oldKitchenIds = oldMentions.mapNotNull { it.mentionedKitchenId }.toSet()
        val normalizedMentions = normalizeMentionInputs(
            structured = request.mentions,
            legacyUserIds = request.mentionedUserIds,
            legacyKitchenIds = request.mentionedKitchenIds
        )
        val validatedMentions = validateMentions(
            inputs = normalizedMentions,
            existingUserIds = oldUserIds,
            existingKitchenIds = oldKitchenIds
        )

        val now = Instant.now()
        post.category = request.category
        post.title = cleanTitle
        post.caption = cleanCaption
        post.isPublic = if (author.isPrivate) {
            request.isPublic ?: post.isPublic
        } else {
            true
        }
        post.prepTimeBadge = if (request.category == PostCategory.RECIPES) {
            request.prepTimeBadge?.trim()?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        post.kitchenId = if (request.category == PostCategory.REVIEWS) request.kitchenId else null
        post.isRecommended = if (request.category == PostCategory.REVIEWS) request.isRecommended else null
        post.updatedAt = now
        post.editedAt = now

        val savedPost = postRepository.save(post)

        val oldImages = postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(postId)
        val oldImagesByKey = oldImages.associateBy { it.imageKey }
        val newImageKeysSet = request.images.map { it.imageKey.trim() }.toSet()

        val removedImages = oldImages.filter { it.imageKey !in newImageKeysSet }
        val removedS3Keys = removedImages.flatMap { listOfNotNull(it.imageKey, it.thumbnailKey) }

        if (removedImages.isNotEmpty()) {
            postImageRepository.deleteAll(removedImages)
        }

        val imagesToSave = request.images.mapIndexed { index, img ->
            val key = img.imageKey.trim()
            val existing = oldImagesByKey[key]
            if (existing != null) {
                existing.displayOrder = index
                existing
            } else {
                PostImage(
                    postId = postId,
                    imageKey = key,
                    thumbnailKey = img.thumbnailKey?.trim(),
                    displayOrder = index
                )
            }
        }
        val savedImages = if (imagesToSave.isNotEmpty()) {
            postImageRepository.saveAll(imagesToSave)
        } else {
            emptyList()
        }



        val desiredByKey = validatedMentions.associateBy { it.key }
        val removedMentions = oldMentions.filter { mention ->
            val key = mentionKey(mention.mentionedUserId, mention.mentionedKitchenId)
            key !in desiredByKey
        }
        if (removedMentions.isNotEmpty()) {
            postMentionRepository.deleteAll(removedMentions)
        }

        val existingByKey = oldMentions.associateBy { mentionKey(it.mentionedUserId, it.mentionedKitchenId) }
        val mentionsToSave = validatedMentions.mapNotNull { desired ->
            val existing = existingByKey[desired.key]
            if (existing != null) {
                if (existing.label != desired.label) {
                    existing.label = desired.label
                    existing
                } else {
                    null
                }
            } else {
                PostMention(
                    postId = postId,
                    mentionedUserId = desired.userId,
                    mentionedKitchenId = desired.kitchenId,
                    label = desired.label
                )
            }
        }
        if (mentionsToSave.isNotEmpty()) {
            postMentionRepository.saveAll(mentionsToSave)
        }

        if (removedS3Keys.isNotEmpty()) {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                    override fun afterCommit() {
                        imageStorageService.deleteImagesSafely(*removedS3Keys.toTypedArray())
                    }
                })
            } else {
                imageStorageService.deleteImagesSafely(*removedS3Keys.toTypedArray())
            }
        }

        if (postHydrator != null) {
            postMentionRepository.flush()
            return postHydrator.hydrateSingle(savedPost, userId)
        }

        val isLikedByMe = postLikeRepository.existsByUserIdAndPostId(userId, postId)
        val isBookmarked = postBookmarkRepository.existsByUserIdAndPostId(userId, postId)

        return postResponseMapper.toPostResponse(
            post = savedPost,
            author = author,
            images = savedImages,
            mentionedUserIds = validatedMentions.mapNotNull { it.userId },
            mentionedKitchenIds = validatedMentions.mapNotNull { it.kitchenId },
            resolvedMentions = validatedMentions.map { it.toDto() },
            isLikedByMe = isLikedByMe,
            isBookmarked = isBookmarked
        )
    }

    @Transactional(readOnly = true)
    fun getPostById(postId: Long, currentUserId: Long?): PostResponse {
        val post = postRepository.findById(postId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "POST_NOT_FOUND",
                message = "Get post failed: post with id $postId was not found"
            )
        }

        val author = userRepository.findById(post.authorId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "USER_NOT_FOUND",
                message = "Author with id ${post.authorId} was not found"
            )
        }

        if (author.isDeleted || author.isBanned) {
            throw CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "POST_NOT_FOUND",
                message = "Get post failed: post with id $postId was not found"
            )
        }

        if (!canViewPost(post, author, currentUserId)) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "POST_ACCESS_FORBIDDEN",
                message = "Get post failed: you do not have permission to view post $postId"
            )
        }

        if (postHydrator != null) {
            return postHydrator.hydrateSingle(post, currentUserId)
        }

        val images = postImageRepository.findAllByPostIdOrderByDisplayOrderAsc(postId)
        val mentions = postMentionRepository.findAllByPostId(postId)

        val isLikedByMe = currentUserId != null && postLikeRepository.existsByUserIdAndPostId(currentUserId, postId)
        val isBookmarked = currentUserId != null && postBookmarkRepository.existsByUserIdAndPostId(currentUserId, postId)

        val latestComment = postCommentRepository.findFirstByPostIdOrderByCreatedAtDesc(postId)
        val topComment = latestComment?.let { comment ->
            userRepository.findById(comment.authorId).orElse(null)?.let { commentAuthor ->
                postResponseMapper.toCommentResponse(comment, commentAuthor)
            }
        }

        val authorFollowStatus = if (currentUserId != null && currentUserId != post.authorId) {
            userFollowRepository.findByFollowerIdAndFollowingId(currentUserId, post.authorId)
                ?.status
                ?.takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                ?.name
        } else {
            null
        }

        return postResponseMapper.toPostResponse(
            post = post,
            author = author,
            images = images,
            mentionedUserIds = mentions.mapNotNull { it.mentionedUserId },
            mentionedKitchenIds = mentions.mapNotNull { it.mentionedKitchenId },
            isLikedByMe = isLikedByMe,
            isBookmarked = isBookmarked,
            topComment = topComment,
            authorFollowStatus = authorFollowStatus
        )
    }


    private data class NormalizedMention(
        val userId: Long? = null,
        val kitchenId: Long? = null,
        val rawLabel: String? = null
    ) {
        val key: String get() = mentionKey(userId, kitchenId)
    }

    private data class ValidatedMention(
        val userId: Long? = null,
        val kitchenId: Long? = null,
        val label: String,
        val displayName: String? = null,
        val handle: String? = null,
        val isActive: Boolean = true
    ) {
        val key: String get() = mentionKey(userId, kitchenId)
        fun toDto() = PostMentionDto(
            targetType = if (userId != null) "USER" else "KITCHEN",
            targetId = userId ?: kitchenId!!,
            label = label,
            displayName = displayName,
            handle = handle,
            isActive = isActive
        )
    }

    private fun normalizeMentionInputs(
        structured: List<PostMentionRequest>?,
        legacyUserIds: List<Long>,
        legacyKitchenIds: List<Long>
    ): List<NormalizedMention> {
        val combined = LinkedHashMap<String, NormalizedMention>()
        if (structured != null) {
            for (req in structured) {
                val type = req.targetType.trim().uppercase()
                val cleanLabel = req.label
                    ?.let(CommunityTextSanitizer::sanitize)
                    ?.removePrefix("@")
                    ?.trim()
                    ?.take(120)
                    ?.takeIf { it.isNotEmpty() }
                val entry = when (type) {
                    "USER" -> NormalizedMention(userId = req.targetId, rawLabel = cleanLabel)
                    "KITCHEN" -> NormalizedMention(kitchenId = req.targetId, rawLabel = cleanLabel)
                    else -> throw CommunityException(
                        status = HttpStatus.BAD_REQUEST,
                        code = "INVALID_MENTION_TYPE",
                        message = "Unsupported mention targetType '${req.targetType}'"
                    )
                }
                combined.putIfAbsent(entry.key, entry)
            }
        }
        for (uid in legacyUserIds.distinct()) {
            val entry = NormalizedMention(userId = uid)
            combined.putIfAbsent(entry.key, entry)
        }
        for (kid in legacyKitchenIds.distinct()) {
            val entry = NormalizedMention(kitchenId = kid)
            combined.putIfAbsent(entry.key, entry)
        }
        if (combined.size > 20) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "MENTIONS_LIMIT_EXCEEDED",
                message = "A post can have at most 20 mentions"
            )
        }
        return combined.values.toList()
    }

    private fun validateMentions(
        inputs: List<NormalizedMention>,
        existingUserIds: Set<Long>,
        existingKitchenIds: Set<Long>
    ): List<ValidatedMention> {
        if (inputs.isEmpty()) return emptyList()
        val userIds = inputs.mapNotNull { it.userId }.distinct()
        val kitchenIds = inputs.mapNotNull { it.kitchenId }.distinct()
        val usersById = if (userIds.isEmpty()) emptyMap() else userRepository.findAllById(userIds).associateBy { it.id }
        val kitchensById = if (kitchenIds.isEmpty() || kitchenRepository == null) {
            emptyMap()
        } else {
            kitchenRepository.findAllById(kitchenIds).associateBy { it.id }
        }
        return inputs.map { input ->
            val uid = input.userId
            val kid = input.kitchenId
            if (uid != null) {
                val user = usersById[uid]
                val active = user != null && !user.isDeleted && !user.isBanned
                if (!active && uid !in existingUserIds) {
                    throw CommunityException(
                        status = HttpStatus.BAD_REQUEST,
                        code = "INVALID_MENTION_TARGET",
                        message = "Mentioned user $uid does not exist or is unavailable"
                    )
                }
                val handle = user?.handle?.trim()?.takeIf { it.isNotEmpty() }
                val displayName = user?.name?.trim()?.takeIf { it.isNotEmpty() }
                val label = input.rawLabel ?: handle ?: displayName ?: "user"
                ValidatedMention(
                    userId = uid,
                    label = label.take(120),
                    displayName = displayName,
                    handle = handle,
                    isActive = active
                )
            } else {
                val kitchenId = checkNotNull(kid)
                val kitchen = kitchensById[kitchenId]
                val active = if (kitchenRepository == null) true else (kitchen != null && kitchen.isActive)
                if (!active && kitchenId !in existingKitchenIds) {
                    throw CommunityException(
                        status = HttpStatus.BAD_REQUEST,
                        code = "INVALID_MENTION_TARGET",
                        message = "Mentioned kitchen $kitchenId does not exist or is inactive"
                    )
                }
                val displayName = kitchen?.name?.trim()?.takeIf { it.isNotEmpty() }
                val label = input.rawLabel ?: displayName ?: "kitchen"
                ValidatedMention(
                    kitchenId = kitchenId,
                    label = label.take(120),
                    displayName = displayName,
                    isActive = active
                )
            }
        }
    }

    private fun canViewPost(post: Post, author: User, currentUserId: Long?): Boolean {
        if (post.isPublic || !author.isPrivate) return true
        if (currentUserId == null) return false
        if (post.authorId == currentUserId) return true

        return userFollowRepository.existsByFollowerIdAndFollowingIdAndStatus(
            followerId = currentUserId,
            followingId = post.authorId,
            status = FollowStatus.ACCEPTED
        )
    }




}
