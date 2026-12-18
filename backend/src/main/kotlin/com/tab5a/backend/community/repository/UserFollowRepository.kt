package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import org.springframework.data.jpa.repository.JpaRepository

interface UserFollowRepository : JpaRepository<UserFollow, Long> {
    fun existsByFollowerIdAndFollowingIdAndStatus(
        followerId: Long,
        followingId: Long,
        status: FollowStatus
    ): Boolean

    fun findByFollowerIdAndFollowingId(
        followerId: Long,
        followingId: Long
    ): UserFollow?

    fun findAllByFollowerIdAndFollowingIdIn(
        followerId: Long,
        followingIds: Collection<Long>
    ): List<UserFollow>
}