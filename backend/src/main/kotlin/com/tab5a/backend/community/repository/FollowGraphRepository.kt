package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.UserFollow
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface FollowGraphRepository : JpaRepository<UserFollow, Long> {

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

    @Query(
        """
        SELECT f.followerId FROM UserFollow f
        WHERE f.followerId IN :followerIds
          AND f.followingId = :followingId
          AND f.status = :status
        """
    )
    fun findFollowerIdsByFollowerIdInAndFollowingIdAndStatus(
        @Param("followerIds") followerIds: Collection<Long>,
        @Param("followingId") followingId: Long,
        @Param("status") status: FollowStatus
    ): List<Long>

    @Query(
        value = """
            SELECT f FROM UserFollow f
            JOIN User u ON u.id = f.followerId
            WHERE f.followingId = :userId
              AND f.status = :status
              AND u.deletedAt IS NULL
              AND u.isBanned = false
              AND (:pattern IS NULL
                OR LOWER(u.name) LIKE :pattern ESCAPE '!'
                OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!')
            ORDER BY f.createdAt DESC, f.id DESC
        """,
        countQuery = """
            SELECT COUNT(f) FROM UserFollow f
            JOIN User u ON u.id = f.followerId
            WHERE f.followingId = :userId
              AND f.status = :status
              AND u.deletedAt IS NULL
              AND u.isBanned = false
              AND (:pattern IS NULL
                OR LOWER(u.name) LIKE :pattern ESCAPE '!'
                OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!')
        """
    )
    fun findFollowers(
        @Param("userId") userId: Long,
        @Param("status") status: FollowStatus,
        @Param("pattern") pattern: String?,
        pageable: Pageable
    ): Page<UserFollow>

    @Query(
        value = """
            SELECT f FROM UserFollow f
            JOIN User u ON u.id = f.followingId
            WHERE f.followerId = :userId
              AND f.status = :status
              AND u.deletedAt IS NULL
              AND u.isBanned = false
              AND (:pattern IS NULL
                OR LOWER(u.name) LIKE :pattern ESCAPE '!'
                OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!')
            ORDER BY f.createdAt DESC, f.id DESC
        """,
        countQuery = """
            SELECT COUNT(f) FROM UserFollow f
            JOIN User u ON u.id = f.followingId
            WHERE f.followerId = :userId
              AND f.status = :status
              AND u.deletedAt IS NULL
              AND u.isBanned = false
              AND (:pattern IS NULL
                OR LOWER(u.name) LIKE :pattern ESCAPE '!'
                OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!')
        """
    )
    fun findFollowing(
        @Param("userId") userId: Long,
        @Param("status") status: FollowStatus,
        @Param("pattern") pattern: String?,
        pageable: Pageable
    ): Page<UserFollow>

    fun countByFollowingIdAndStatus(followingId: Long, status: FollowStatus): Long

    fun countByFollowerIdAndStatus(followerId: Long, status: FollowStatus): Long

    @Modifying
    @Query(
        """
        UPDATE User u
        SET u.followersCount = CASE WHEN u.followersCount > 0 THEN u.followersCount - 1 ELSE 0 END
        WHERE u.id = :id
        """
    )
    fun decrementFollowersCount(@Param("id") id: Long): Int

    @Modifying
    @Query(
        """
        UPDATE User u
        SET u.followingCount = CASE WHEN u.followingCount > 0 THEN u.followingCount - 1 ELSE 0 END
        WHERE u.id = :id
        """
    )
    fun decrementFollowingCount(@Param("id") id: Long): Int
}
