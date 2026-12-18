package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostCategory
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface PostRepository : JpaRepository<Post, Long> {

    fun findAllByAuthorIdOrderByCreatedAtDescIdDesc(authorId: Long, pageable: Pageable): Page<Post>
    fun countByAuthorId(authorId: Long): Long

    @Query(
        """
        SELECT p FROM Post p
        JOIN User u ON p.authorId = u.id
          AND u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
        ORDER BY p.createdAt DESC
        """
    )
    fun findForYouLatestPosts(
        @Param("category") category: PostCategory?,
        pageable: Pageable
    ): Page<Post>

    @Query(
        """
        SELECT p FROM Post p
        JOIN User u ON p.authorId = u.id
          AND u.deletedAt IS NULL
          AND u.isBanned = false
          AND (u.isPrivate = false OR p.isPublic = true)
          AND (:category IS NULL OR p.category = :category)
          AND p.createdAt >= :since
        ORDER BY (p.likesCount + p.commentsCount) DESC, p.createdAt DESC
        """
    )
    fun findForYouTrendingPosts(
        @Param("category") category: PostCategory?,
        @Param("since") since: Instant,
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
