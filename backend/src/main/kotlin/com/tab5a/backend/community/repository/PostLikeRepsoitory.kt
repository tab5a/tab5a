package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostLike
import org.springframework.data.jpa.repository.JpaRepository

interface PostLikeRepository : JpaRepository<PostLike, Long> {
    fun existsByUserIdAndPostId(userId: Long, postId: Long): Boolean
    fun findByUserIdAndPostId(userId: Long, postId: Long): PostLike?
}
