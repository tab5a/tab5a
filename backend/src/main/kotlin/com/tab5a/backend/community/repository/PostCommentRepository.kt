package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostComment
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface PostCommentRepository : JpaRepository<PostComment, Long> {
    fun findAllByPostIdOrderByCreatedAtDesc(postId: Long, pageable: Pageable): Page<PostComment>
    fun findFirstByPostIdOrderByCreatedAtDesc(postId: Long): PostComment?
    fun findAllByPostIdOrderByCreatedAtAscIdAsc(
        postId: Long,
        pageable: Pageable
    ): Page<PostComment>
}
