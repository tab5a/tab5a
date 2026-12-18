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
    val content: String
)

data class CommentResponse(
    val id: Long,
    val postId: Long,
    val author: AuthorSummaryDto,
    val authorId: Long = author.id,
    val content: String,
    val createdAt: Instant
)

data class PagedCommentsResponse(
    val content: List<CommentResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
