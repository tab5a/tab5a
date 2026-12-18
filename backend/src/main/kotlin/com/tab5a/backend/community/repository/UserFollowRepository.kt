package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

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

    @Modifying
    @Query(
        value = """
            INSERT IGNORE INTO user_follows (follower_id, following_id, status, created_at, updated_at)
            VALUES (:followerId, :followingId, :status, :now, :now)
        """,
        nativeQuery = true
    )
    fun insertIgnore(
        @Param("followerId") followerId: Long,
        @Param("followingId") followingId: Long,
        @Param("status") status: String,
        @Param("now") now: Instant
    ): Int

    @Modifying
    @Query(
        """
        UPDATE UserFollow f
        SET f.status = :nextStatus, f.updatedAt = :now
        WHERE f.followerId = :followerId
          AND f.followingId = :followingId
          AND f.status = :expectedStatus
        """
    )
    fun transitionStatus(
        @Param("followerId") followerId: Long,
        @Param("followingId") followingId: Long,
        @Param("expectedStatus") expectedStatus: FollowStatus,
        @Param("nextStatus") nextStatus: FollowStatus,
        @Param("now") now: Instant
    ): Int

    @Modifying
    @Query(
        """
        DELETE FROM UserFollow f
        WHERE f.followerId = :followerId
          AND f.followingId = :followingId
          AND f.status = :status
        """
    )
    fun deletePairWithStatus(
        @Param("followerId") followerId: Long,
        @Param("followingId") followingId: Long,
        @Param("status") status: FollowStatus
    ): Int

    @Modifying
    @Query(
        """
        DELETE FROM UserFollow f
        WHERE f.followerId = :followerId
          AND f.followingId = :followingId
        """
    )
    fun deletePair(
        @Param("followerId") followerId: Long,
        @Param("followingId") followingId: Long
    ): Int

    @Modifying
    @Query("UPDATE User u SET u.followersCount = u.followersCount + 1 WHERE u.id = :id")
    fun incrementFollowersCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE User u SET u.followingCount = u.followingCount + 1 WHERE u.id = :id")
    fun incrementFollowingCount(@Param("id") id: Long): Int

    @Modifying
    @Query(
        "UPDATE User u SET u.followersCount = CASE WHEN u.followersCount > 0 THEN u.followersCount - 1 ELSE 0 END WHERE u.id = :id"
    )
    fun decrementFollowersCount(@Param("id") id: Long): Int

    @Modifying
    @Query(
        "UPDATE User u SET u.followingCount = CASE WHEN u.followingCount > 0 THEN u.followingCount - 1 ELSE 0 END WHERE u.id = :id"
    )
    fun decrementFollowingCount(@Param("id") id: Long): Int
}
