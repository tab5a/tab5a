package com.tab5a.backend.community.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "post_comments")
class PostComment(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "post_id", nullable = false)
    val postId: Long,

    @Column(name = "author_id", nullable = false)
    val authorId: Long,

    @Column(name = "content", nullable = false, length = 1000)
    var content: String,

    @Column(name = "parent_comment_id")
    val parentCommentId: Long? = null,

    @Column(name = "reply_to_user_id")
    val replyToUserId: Long? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "edited_at")
    var editedAt: Instant? = null
)
