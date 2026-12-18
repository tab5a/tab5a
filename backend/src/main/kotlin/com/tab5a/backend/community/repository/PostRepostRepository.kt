package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.PostCategory
import com.tab5a.backend.community.model.PostRepost
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PostRepostRepository : JpaRepository<PostRepost, Long> {

    fun existsByUserIdAndPostId(userId: Long, postId: Long): Boolean

    @Query("SELECT r.postId FROM PostRepost r WHERE r.userId = :userId AND r.postId IN :postIds")
    fun findRepostedPostIds(
        @Param("userId") userId: Long,
        @Param("postIds") postIds: Collection<Long>
    ): List<Long>

    @Modifying
    @Query(
        value = "INSERT IGNORE INTO post_reposts (user_id, post_id, created_at) VALUES (:userId, :postId, :now)",
        nativeQuery = true
    )
    fun insertIgnore(
        @Param("userId") userId: Long,
        @Param("postId") postId: Long,
        @Param("now") now: Instant
    ): Int

    @Modifying
    @Query("DELETE FROM PostRepost r WHERE r.userId = :userId AND r.postId = :postId")
    fun deletePair(
        @Param("userId") userId: Long,
        @Param("postId") postId: Long
    ): Int

    @Query(
        value = """
        SELECT r FROM PostRepost r
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        JOIN User reposter ON r.userId = reposter.id
        WHERE author.deletedAt IS NULL
          AND author.isBanned = false
          AND (author.isPrivate = false OR p.isPublic = true)
          AND reposter.deletedAt IS NULL
          AND reposter.isBanned = false
          AND reposter.isPrivate = false
          AND (:category IS NULL OR p.category = :category)
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = r.userId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = r.userId AND k.isActive = true
              ))
          )
        ORDER BY r.createdAt DESC, r.id DESC
        """,
        countQuery = """
        SELECT COUNT(r) FROM PostRepost r
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        JOIN User reposter ON r.userId = reposter.id
        WHERE author.deletedAt IS NULL
          AND author.isBanned = false
          AND (author.isPrivate = false OR p.isPublic = true)
          AND reposter.deletedAt IS NULL
          AND reposter.isBanned = false
          AND reposter.isPrivate = false
          AND (:category IS NULL OR p.category = :category)
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = r.userId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = r.userId AND k.isActive = true
              ))
          )
        """
    )
    fun findRecentVisibleReposts(
        @Param("category") category: PostCategory?,
        @Param("audience") audience: String = "ALL",
        pageable: Pageable
    ): Page<PostRepost>

    @Query(
        value = """
        SELECT r FROM PostRepost r
        JOIN UserFollow f ON f.followingId = r.userId
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        JOIN User reposter ON r.userId = reposter.id
        WHERE f.followerId = :currentUserId
          AND f.status = :status
          AND reposter.deletedAt IS NULL
          AND reposter.isBanned = false
          AND author.deletedAt IS NULL
          AND author.isBanned = false
          AND (
              author.isPrivate = false
              OR p.isPublic = true
              OR p.authorId = :currentUserId
              OR EXISTS (
                  SELECT 1 FROM UserFollow af
                  WHERE af.followerId = :currentUserId
                    AND af.followingId = p.authorId
                    AND af.status = :status
              )
          )
          AND (:category IS NULL OR p.category = :category)
        ORDER BY r.createdAt DESC, r.id DESC
        """,
        countQuery = """
        SELECT COUNT(r) FROM PostRepost r
        JOIN UserFollow f ON f.followingId = r.userId
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        JOIN User reposter ON r.userId = reposter.id
        WHERE f.followerId = :currentUserId
          AND f.status = :status
          AND reposter.deletedAt IS NULL
          AND reposter.isBanned = false
          AND author.deletedAt IS NULL
          AND author.isBanned = false
          AND (
              author.isPrivate = false
              OR p.isPublic = true
              OR p.authorId = :currentUserId
              OR EXISTS (
                  SELECT 1 FROM UserFollow af
                  WHERE af.followerId = :currentUserId
                    AND af.followingId = p.authorId
                    AND af.status = :status
              )
          )
          AND (:category IS NULL OR p.category = :category)
        """
    )
    fun findFollowingReposts(
        @Param("currentUserId") currentUserId: Long,
        @Param("status") status: FollowStatus,
        @Param("category") category: PostCategory?,
        pageable: Pageable
    ): Page<PostRepost>

    @Query(
        value = """
        SELECT r FROM PostRepost r
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        WHERE r.userId = :targetUserId
          AND author.deletedAt IS NULL
          AND author.isBanned = false
          AND (
              author.isPrivate = false
              OR p.isPublic = true
              OR p.authorId = :viewerId
              OR EXISTS (
                  SELECT 1 FROM UserFollow af
                  WHERE af.followerId = :viewerId
                    AND af.followingId = p.authorId
                    AND af.status = :acceptedStatus
              )
          )
        ORDER BY r.createdAt DESC, r.id DESC
        """,
        countQuery = """
        SELECT COUNT(r) FROM PostRepost r
        JOIN Post p ON r.postId = p.id
        JOIN User author ON p.authorId = author.id
        WHERE r.userId = :targetUserId
          AND author.deletedAt IS NULL
          AND author.isBanned = false
          AND (
              author.isPrivate = false
              OR p.isPublic = true
              OR p.authorId = :viewerId
              OR EXISTS (
                  SELECT 1 FROM UserFollow af
                  WHERE af.followerId = :viewerId
                    AND af.followingId = p.authorId
                    AND af.status = :acceptedStatus
              )
          )
        """
    )
    fun findVisibleRepostsByUser(
        @Param("targetUserId") targetUserId: Long,
        @Param("viewerId") viewerId: Long,
        @Param("acceptedStatus") acceptedStatus: FollowStatus,
        pageable: Pageable
    ): Page<PostRepost>
}
