package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.PostImageResponse
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.dto.UploadedPostImageResponse
import com.tab5a.backend.community.exception.CommunityException
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostImage
import com.tab5a.backend.community.model.PostMention
import com.tab5a.backend.community.repository.PostBookmarkRepository
import com.tab5a.backend.community.repository.PostImageRepository
import com.tab5a.backend.community.repository.PostLikeRepository
import com.tab5a.backend.community.repository.PostMentionRepository
import com.tab5a.backend.community.repository.PostRepository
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

@Service
class PostService(
    private val postRepository: PostRepository,
    private val postImageRepository: PostImageRepository,
    private val postMentionRepository: PostMentionRepository,
    private val postLikeRepository: PostLikeRepository,
    private val postBookmarkRepository: PostBookmarkRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val imageValidationService: ImageValidationService,
    private val imageProcessingService: ImageProcessingService,
    private val imageStorageService: ImageStorageService
) {
    companion object {
        const val MAX_POST_IMAGES = 5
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
        val cleanTitle = request.title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCaption = request.caption?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanTitle == null && cleanCaption == null && request.images.isEmpty()) {
            throw CommunityException(
                status = HttpStatus.BAD_REQUEST,
                code = "POST_CONTENT_EMPTY",
                message = "Create post failed: title, caption, and images are empty; you must provide at least one of them"
            )
        }


        if (request.category == PostCategory.REVIEWS) {
            if (request.kitchenId != null && request.isRecommended == null) {
                throw CommunityException(
                    status = HttpStatus.BAD_REQUEST,
                    code = "REVIEW_RECOMMENDATION_REQUIRED",
                    message = "Create post failed: isRecommended is required when reviewing a specific kitchen"
                )
            }
        }


        val savedPost = postRepository.save(
            Post(
                authorId = userId,
                category = request.category,
                title = cleanTitle,
                caption = cleanCaption,
                isPublic = request.isPublic ?: true,
                prepTimeBadge = if (request.category == PostCategory.RECIPES) request.prepTimeBadge?.trim() else null,
                kitchenId = if (request.category == PostCategory.REVIEWS) request.kitchenId else null,
                isRecommended = if (request.category == PostCategory.REVIEWS) request.isRecommended else null
            )
        )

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

        val userMentions = request.mentionedUserIds.distinct().map { mentionedId ->
            PostMention(postId = postId, mentionedUserId = mentionedId)
        }
        val kitchenMentions = request.mentionedKitchenIds.distinct().map { mentionedId ->
            PostMention(postId = postId, mentionedKitchenId = mentionedId)
        }
        val allMentions = userMentions + kitchenMentions
        if (allMentions.isNotEmpty()) {
            postMentionRepository.saveAll(allMentions)
        }

        val author = authorSummaryResolver.resolveAll(listOf(savedPost.authorId))[savedPost.authorId]

        return PostResponse(
            id = postId,
            authorId = savedPost.authorId,
            author = author,
            category = savedPost.category,
            title = savedPost.title,
            caption = savedPost.caption,
            isPublic = savedPost.isPublic,
            prepTimeBadge = savedPost.prepTimeBadge,
            kitchenId = savedPost.kitchenId,
            isRecommended = savedPost.isRecommended,
            likesCount = savedPost.likesCount,
            commentsCount = savedPost.commentsCount,
            isLiked = false,
            isBookmarked = false,
            images = savedImages.map { img ->
                PostImageResponse(
                    id = checkNotNull(img.id) { "PostImage was saved but generated ID is null" },
                    imageKey = img.imageKey,
                    thumbnailKey = img.thumbnailKey,
                    imageUrl = imageStorageService.resolveUrl(img.imageKey),
                    thumbnailUrl = imageStorageService.resolveUrl(img.thumbnailKey),
                    displayOrder = img.displayOrder
                )
            },
            mentionedUserIds = request.mentionedUserIds.distinct(),
            mentionedKitchenIds = request.mentionedKitchenIds.distinct(),
            createdAt = savedPost.createdAt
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


        postMentionRepository.deleteAllByPostId(postId)
        postImageRepository.deleteAllByPostId(postId)
        postRepository.delete(post)

        if (keysToDelete.isNotEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    imageStorageService.deleteImagesSafely(*keysToDelete.toTypedArray())
                }
            })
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

        val cleanTitle = request.title?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCaption = request.caption?.trim()?.takeIf { it.isNotEmpty() }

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


        post.category = request.category
        post.title = cleanTitle
        post.caption = cleanCaption
        request.isPublic?.let { post.isPublic = it }
        post.prepTimeBadge = if (request.category == PostCategory.RECIPES) request.prepTimeBadge?.trim() else null
        post.kitchenId = if (request.category == PostCategory.REVIEWS) request.kitchenId else null
        post.isRecommended = if (request.category == PostCategory.REVIEWS) request.isRecommended else null
        post.updatedAt = Instant.now()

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



        val oldMentions = postMentionRepository.findAllByPostId(postId)
        val newUserIds = request.mentionedUserIds.distinct().toSet()
        val newKitchenIds = request.mentionedKitchenIds.distinct().toSet()


        val removedMentions = oldMentions.filter { mention ->
            (mention.mentionedUserId != null && mention.mentionedUserId !in newUserIds) ||
                    (mention.mentionedKitchenId != null && mention.mentionedKitchenId !in newKitchenIds)
        }
        if (removedMentions.isNotEmpty()) {
            postMentionRepository.deleteAll(removedMentions)
        }

        val oldUserIds = oldMentions.mapNotNull { it.mentionedUserId }.toSet()
        val oldKitchenIds = oldMentions.mapNotNull { it.mentionedKitchenId }.toSet()

        val addedMentions = (newUserIds - oldUserIds).map { PostMention(postId = postId, mentionedUserId = it) } +
                (newKitchenIds - oldKitchenIds).map { PostMention(postId = postId, mentionedKitchenId = it) }

        if (addedMentions.isNotEmpty()) {
            postMentionRepository.saveAll(addedMentions)
        }


        if (removedS3Keys.isNotEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    imageStorageService.deleteImagesSafely(*removedS3Keys.toTypedArray())
                }
            })
        }

        val author = authorSummaryResolver.resolveAll(listOf(savedPost.authorId))[savedPost.authorId]
        val isLiked = postLikeRepository.existsByUserIdAndPostId(userId, postId)
        val isBookmarked = postBookmarkRepository.existsByUserIdAndPostId(userId, postId)

        return PostResponse(
            id = postId,
            authorId = savedPost.authorId,
            author = author,
            category = savedPost.category,
            title = savedPost.title,
            caption = savedPost.caption,
            isPublic = savedPost.isPublic,
            prepTimeBadge = savedPost.prepTimeBadge,
            kitchenId = savedPost.kitchenId,
            isRecommended = savedPost.isRecommended,
            likesCount = savedPost.likesCount,
            commentsCount = savedPost.commentsCount,
            isLiked = isLiked,
            isBookmarked = isBookmarked,
            images = savedImages.map { img ->
                PostImageResponse(
                    id = checkNotNull(img.id) { "PostImage was saved but generated ID is null" },
                    imageKey = img.imageKey,
                    thumbnailKey = img.thumbnailKey,
                    imageUrl = imageStorageService.resolveUrl(img.imageKey),
                    thumbnailUrl = imageStorageService.resolveUrl(img.thumbnailKey),
                    displayOrder = img.displayOrder
                )
            },
            mentionedUserIds = newUserIds.toList(),
            mentionedKitchenIds = newKitchenIds.toList(),
            createdAt = savedPost.createdAt
        )
    }



}
