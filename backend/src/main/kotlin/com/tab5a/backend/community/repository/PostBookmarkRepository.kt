package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.Post
import com.tab5a.backend.community.model.PostBookmark
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PostBookmarkRepository : JpaRepository<PostBookmark, Long> {
    fun existsByUserIdAndPostId(userId: Long, postId: Long): Boolean

    @Query("SELECT b.postId FROM PostBookmark b WHERE b.userId = :userId AND b.postId IN :postIds")
    fun findBookmarkedPostIds(
        @Param("userId") userId: Long,
        @Param("postIds") postIds: Collection<Long>
    ): List<Long>

    @Query(
        value = """
            SELECT p FROM PostBookmark b
            JOIN Post p ON p.id = b.postId
            WHERE b.userId = :userId
              AND p.deletedAt IS NULL
              AND (p.isPublic = TRUE OR p.authorId = :userId)
            ORDER BY b.createdAt DESC, b.id DESC
        """,
        countQuery = """
            SELECT COUNT(b) FROM PostBookmark b
            JOIN Post p ON p.id = b.postId
            WHERE b.userId = :userId
              AND p.deletedAt IS NULL
              AND (p.isPublic = TRUE OR p.authorId = :userId)
        """
    )
    fun findVisibleBookmarkedPosts(
        @Param("userId") userId: Long,
        pageable: Pageable
    ): Page<Post>

    @Query(
        """
            SELECT COUNT(b) FROM PostBookmark b
            JOIN Post p ON p.id = b.postId
            WHERE b.userId = :userId
              AND p.deletedAt IS NULL
              AND (p.isPublic = TRUE OR p.authorId = :userId)
        """
    )
    fun countVisibleByUserId(@Param("userId") userId: Long): Long
}
