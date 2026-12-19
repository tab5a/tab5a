package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PostRepository : JpaRepository<Post, Long> {

    fun findAllByAuthorIdOrderByCreatedAtDescIdDesc(authorId: Long, pageable: Pageable): Page<Post>
    fun countByAuthorId(authorId: Long): Long
    fun findAllByIdIn(ids: Collection<Long>): List<Post>

    @Modifying
    @Query("UPDATE Post p SET p.likesCount = p.likesCount + 1 WHERE p.id = :id")
    fun incrementLikesCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE Post p SET p.likesCount = CASE WHEN p.likesCount > 0 THEN p.likesCount - 1 ELSE 0 END WHERE p.id = :id")
    fun decrementLikesCount(@Param("id") id: Long): Int

    @Query("SELECT p.likesCount FROM Post p WHERE p.id = :id")
    fun findLikesCount(@Param("id") id: Long): Int?

    @Modifying
    @Query("UPDATE Post p SET p.commentsCount = p.commentsCount + 1 WHERE p.id = :id")
    fun incrementCommentsCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE Post p SET p.commentsCount = CASE WHEN p.commentsCount > 0 THEN p.commentsCount - 1 ELSE 0 END WHERE p.id = :id")
    fun decrementCommentsCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE Post p SET p.commentsCount = CASE WHEN p.commentsCount >= :delta THEN p.commentsCount - :delta ELSE 0 END WHERE p.id = :id")
    fun decrementCommentsCountBy(@Param("id") id: Long, @Param("delta") delta: Int): Int

    @Query("SELECT p.commentsCount FROM Post p WHERE p.id = :id")
    fun findCommentsCount(@Param("id") id: Long): Int?

    @Modifying
    @Query("UPDATE Post p SET p.repostsCount = p.repostsCount + 1 WHERE p.id = :id")
    fun incrementRepostsCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE Post p SET p.repostsCount = CASE WHEN p.repostsCount > 0 THEN p.repostsCount - 1 ELSE 0 END WHERE p.id = :id")
    fun decrementRepostsCount(@Param("id") id: Long): Int

    @Query("SELECT p.repostsCount FROM Post p WHERE p.id = :id")
    fun findRepostsCount(@Param("id") id: Long): Int?

    @Modifying
    @Query("UPDATE Post p SET p.quotesCount = p.quotesCount + 1 WHERE p.id = :id")
    fun incrementQuotesCount(@Param("id") id: Long): Int

    @Modifying
    @Query("UPDATE Post p SET p.quotesCount = CASE WHEN p.quotesCount > 0 THEN p.quotesCount - 1 ELSE 0 END WHERE p.id = :id")
    fun decrementQuotesCount(@Param("id") id: Long): Int

    @Query("SELECT p.quotesCount FROM Post p WHERE p.id = :id")
    fun findQuotesCount(@Param("id") id: Long): Int?

    @Query(
        value = """
        SELECT p FROM Post p
        JOIN User u ON p.authorId = u.id
        WHERE u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
          )
          AND (
              :pattern IS NULL
              OR LOWER(COALESCE(p.title, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(p.caption, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(u.name) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!'
              OR EXISTS (
                  SELECT 1 FROM Kitchen ks
                  WHERE ks.ownerUserId = p.authorId
                    AND ks.isActive = true
                    AND LOWER(ks.name) LIKE :pattern ESCAPE '!'
              )
          )
        ORDER BY p.createdAt DESC, p.id DESC
        """,
        countQuery = """
        SELECT COUNT(p) FROM Post p
        JOIN User u ON p.authorId = u.id
        WHERE u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
          )
          AND (
              :pattern IS NULL
              OR LOWER(COALESCE(p.title, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(p.caption, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(u.name) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!'
              OR EXISTS (
                  SELECT 1 FROM Kitchen ks
                  WHERE ks.ownerUserId = p.authorId
                    AND ks.isActive = true
                    AND LOWER(ks.name) LIKE :pattern ESCAPE '!'
              )
          )
        """
    )
    fun findForYouLatestPosts(
        @Param("category") category: PostCategory?,
        @Param("audience") audience: String = "ALL",
        @Param("pattern") pattern: String? = null,
        pageable: Pageable
    ): Page<Post>

    @Query(
        value = """
        SELECT p FROM Post p
        JOIN User u ON p.authorId = u.id
        WHERE u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
          AND p.createdAt >= :since
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
          )
          AND (
              :pattern IS NULL
              OR LOWER(COALESCE(p.title, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(p.caption, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(u.name) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!'
              OR EXISTS (
                  SELECT 1 FROM Kitchen ks
                  WHERE ks.ownerUserId = p.authorId
                    AND ks.isActive = true
                    AND LOWER(ks.name) LIKE :pattern ESCAPE '!'
              )
          )
        ORDER BY (p.likesCount + p.commentsCount) DESC, p.createdAt DESC, p.id DESC
        """,
        countQuery = """
        SELECT COUNT(p) FROM Post p
        JOIN User u ON p.authorId = u.id
        WHERE u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
          AND p.createdAt >= :since
          AND (
              :audience = 'ALL'
              OR (:audience = 'KITCHENS' AND EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
              OR (:audience = 'USERS' AND NOT EXISTS (
                  SELECT 1 FROM Kitchen k WHERE k.ownerUserId = p.authorId AND k.isActive = true
              ))
          )
          AND (
              :pattern IS NULL
              OR LOWER(COALESCE(p.title, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(p.caption, '')) LIKE :pattern ESCAPE '!'
              OR LOWER(u.name) LIKE :pattern ESCAPE '!'
              OR LOWER(COALESCE(u.handle, '')) LIKE :pattern ESCAPE '!'
              OR EXISTS (
                  SELECT 1 FROM Kitchen ks
                  WHERE ks.ownerUserId = p.authorId
                    AND ks.isActive = true
                    AND LOWER(ks.name) LIKE :pattern ESCAPE '!'
              )
          )
        """
    )
    fun findForYouTrendingPosts(
        @Param("category") category: PostCategory?,
        @Param("since") since: Instant,
        @Param("audience") audience: String = "ALL",
        @Param("pattern") pattern: String? = null,
        pageable: Pageable
    ): Page<Post>

    @Query(
        """
    SELECT p FROM Post p
    JOIN User u ON p.authorId = u.id
    JOIN UserFollow f ON f.followingId = p.authorId
    WHERE f.followerId = :currentUserId
      AND f.status = :status
      AND u.deletedAt IS NULL
      AND u.isBanned = false
      AND (:category IS NULL OR p.category = :category)
    ORDER BY p.createdAt DESC
    """
    )
    fun findFollowingPosts(
        @Param("currentUserId") currentUserId: Long,
        @Param("status") status: FollowStatus,
        @Param("category") category: PostCategory?,
        pageable: Pageable
    ): Page<Post>
}
