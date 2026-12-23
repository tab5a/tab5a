package com.tab5a.backend.community.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "post_mentions")
class PostMention(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "post_id", nullable = false)
    val postId: Long,

    @Column(name = "mentioned_user_id")
    val mentionedUserId: Long? = null,

    @Column(name = "mentioned_kitchen_id")
    val mentionedKitchenId: Long? = null,

    @Column(name = "label", length = 120)
    var label: String? = null,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
