package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.CreatePostRequest
import com.tab5a.backend.community.dto.PostResponse
import com.tab5a.backend.community.dto.UpdatePostRequest
import com.tab5a.backend.community.dto.UploadedPostImageResponse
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

        val savedPost = postRepository.save(
            Post(
                authorId = userId,
                category = request.category,
                title = cleanTitle,
                caption = cleanCaption,
                isPublic = resolvedIsPublic,
                prepTimeBadge = cleanPrepTimeBadge,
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

        val distinctUserMentions = request.mentionedUserIds.distinct()
        val distinctKitchenMentions = request.mentionedKitchenIds.distinct()

        val allMentions = distinctUserMentions.map { PostMention(postId = postId, mentionedUserId = it) } +
                distinctKitchenMentions.map { PostMention(postId = postId, mentionedKitchenId = it) }

        if (allMentions.isNotEmpty()) {
            postMentionRepository.saveAll(allMentions)
        }

        return postResponseMapper.toPostResponse(savedPost, author, savedImages, allMentions)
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


        val author = userRepository.findById(userId).orElseThrow {
            CommunityException(
                status = HttpStatus.NOT_FOUND,
                code = "USER_NOT_FOUND",
                message = "Update post failed: user with id $userId was not found"
            )
        }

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

        val isLikedByMe = postLikeRepository.existsByUserIdAndPostId(userId, postId)
        val isBookmarked = postBookmarkRepository.existsByUserIdAndPostId(userId, postId)

        return postResponseMapper.toPostResponse(
            post = savedPost,
            author = author,
            images = savedImages,
            mentionedUserIds = newUserIds.toList(),
            mentionedKitchenIds = newKitchenIds.toList(),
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

        if (!canViewPost(post, author, currentUserId)) {
            throw CommunityException(
                status = HttpStatus.FORBIDDEN,
                code = "POST_ACCESS_FORBIDDEN",
                message = "Get post failed: you do not have permission to view post $postId"
            )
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

        return postResponseMapper.toPostResponse(
            post = post,
            author = author,
            images = images,
            mentions = mentions,
            isLikedByMe = isLikedByMe,
            isBookmarked = isBookmarked,
            topComment = topComment
        )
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
