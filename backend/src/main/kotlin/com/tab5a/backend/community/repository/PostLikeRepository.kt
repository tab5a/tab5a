package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostLike
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PostLikeRepository : JpaRepository<PostLike, Long> {
    fun existsByUserIdAndPostId(userId: Long, postId: Long): Boolean
    fun findByUserIdAndPostId(userId: Long, postId: Long): PostLike?

    @Query("SELECT l.postId FROM PostLike l WHERE l.userId = :userId AND l.postId IN :postIds")
    fun findLikedPostIds(
        @Param("userId") userId: Long,
        @Param("postIds") postIds: Collection<Long>
    ): List<Long>
}
