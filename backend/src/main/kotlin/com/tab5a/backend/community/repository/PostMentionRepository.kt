package com.tab5a.backend.community.repository

import com.tab5a.backend.community.model.PostMention
import org.springframework.data.jpa.repository.JpaRepository

interface PostMentionRepository : JpaRepository<PostMention, Long> {
    fun findAllByPostId(postId: Long): List<PostMention>
    fun findAllByPostIdIn(postIds: Collection<Long>): List<PostMention>
    fun deleteAllByPostId(postId: Long)
}
