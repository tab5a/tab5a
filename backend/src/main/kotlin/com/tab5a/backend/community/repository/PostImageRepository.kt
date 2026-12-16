package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostImage
import org.springframework.data.jpa.repository.JpaRepository

interface PostImageRepository : JpaRepository<PostImage, Long> {
    fun findAllByPostIdOrderByDisplayOrderAsc(postId: Long): List<PostImage>
    fun findAllByPostIdInOrderByPostIdAscDisplayOrderAsc(postIds: Collection<Long>): List<PostImage>
    fun deleteAllByPostId(postId: Long)
}
