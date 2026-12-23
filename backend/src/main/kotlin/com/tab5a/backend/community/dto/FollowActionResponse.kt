package com.tab5a.backend.community.dto

import com.tab5a.backend.community.model.FollowStatus

data class FollowActionResponse(
    val followerId: Long,
    val followingId: Long,
    val status: FollowStatus
)