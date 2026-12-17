package com.tab5a.backend.community.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(
    name = "post_likes",
    uniqueConstraints = [UniqueConstraint(name = "uq_post_likes_user_post", columnNames = ["user_id", "post_id"])]
)
class PostLike(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Column(name = "post_id", nullable = false)
    val postId: Long,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
