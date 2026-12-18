package com.tab5a.backend.community.dto

import java.time.Instant

data class CommentResponse(
    val id: Long,
    val postId: Long,
    val authorId: Long,
    val author: AuthorSummaryDto,
    val content: String,
    val createdAt: Instant
)
