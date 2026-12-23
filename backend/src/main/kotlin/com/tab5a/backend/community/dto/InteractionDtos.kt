package com.tab5a.backend.community.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

data class LikeStatusResponse(
    val postId: Long,
    val liked: Boolean,
    val likesCount: Int
)

data class BookmarkStatusResponse(
    val postId: Long,
    val bookmarked: Boolean
)

data class RepostStatusResponse(
    val postId: Long,
    val reposted: Boolean,
    val repostsCount: Int,
    val quotesCount: Int
)

data class CreateCommentRequest(
    @field:NotBlank(message = "Comment content cannot be blank")
    @field:Size(max = 1000, message = "Comment cannot exceed 1000 characters")
    val content: String,
    val parentCommentId: Long? = null
)

data class UpdateCommentRequest(
    @field:NotBlank(message = "Comment content cannot be blank")
    @field:Size(max = 1000, message = "Comment cannot exceed 1000 characters")
    val content: String
)

data class DeleteCommentResponse(
    val deletedCommentId: Long,
    val deletedCount: Int,
    val commentsCount: Int
)

data class CommentResponse(
    val id: Long,
    val postId: Long,
    val author: AuthorSummaryDto,
    val authorId: Long = author.id,
    val content: String,
    val parentCommentId: Long? = null,
    val replyToUserId: Long? = null,
    val replyToAuthorName: String? = null,
    val replyToAuthorHandle: String? = null,
    val createdAt: Instant,
    val editedAt: Instant? = null,
    val isEdited: Boolean = editedAt != null,
    val replyCount: Int = 0,
    val replies: List<CommentResponse> = emptyList()
)

data class PagedCommentsResponse(
    val content: List<CommentResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
