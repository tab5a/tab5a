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
    fun findByUserIdAndPostId(userId: Long, postId: Long): PostBookmark?

    @Query(
        """
        SELECT p FROM PostBookmark b
        JOIN Post p ON b.postId = p.id
        JOIN User u ON p.authorId = u.id
        WHERE b.userId = :userId
          AND u.deletedAt IS NULL
          AND u.isBanned = false
        ORDER BY b.createdAt DESC
        """
    )
    fun findBookmarkedPostsByUserId(
        @Param("userId") userId: Long,
        pageable: Pageable
    ): Page<Post>
}
