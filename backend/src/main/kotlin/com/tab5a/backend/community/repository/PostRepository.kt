package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.Post
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository

interface PostRepository : JpaRepository<Post, Long> {
    fun findByIdAndDeletedAtIsNull(id: Long): Post?
    fun findAllByAuthorIdAndDeletedAtIsNullOrderByCreatedAtDescIdDesc(authorId: Long, pageable: Pageable): Page<Post>
    fun countByAuthorIdAndDeletedAtIsNull(authorId: Long): Long
}
