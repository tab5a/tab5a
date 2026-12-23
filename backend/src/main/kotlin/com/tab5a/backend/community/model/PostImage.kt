package com.tab5a.backend.community.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "post_images")
class PostImage(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "post_id", nullable = false)
    val postId: Long,

    @Column(name = "image_key", nullable = false, length = 512)
    val imageKey: String,

    @Column(name = "thumbnail_key", length = 512)
    val thumbnailKey: String? = null,

    @Column(name = "display_order", nullable = false)
    var displayOrder: Int = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
