package com.tab5a.backend.community.dto

import java.time.Instant

data class FollowUserDto(
    val user: AuthorSummaryDto,
    val bio: String?,
    val isMe: Boolean,
    val followStatusByMe: String?,
    val followsMe: Boolean,
    val followedAt: Instant
)

data class FollowUsersPageResponse(
    val content: List<FollowUserDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)
