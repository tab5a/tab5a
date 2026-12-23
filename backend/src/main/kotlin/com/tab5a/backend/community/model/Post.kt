package com.tab5a.backend.community.model

import jakarta.persistence.*
import java.time.Instant

@Entity
@Table(name = "posts")
class Post(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @Column(name = "author_id", nullable = false)
    val authorId: Long,

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    var category: PostCategory,

    @Column(name = "title", length = 150)
    var title: String? = null,

    @Column(name = "caption", length = 1000)
    var caption: String? = null,

    @Column(name = "is_public", nullable = false)
    var isPublic: Boolean = true,

    @Column(name = "prep_time_badge", length = 64)
    var prepTimeBadge: String? = null,

    @Column(name = "kitchen_id")
    var kitchenId: Long? = null,

    @Column(name = "is_recommended")
    var isRecommended: Boolean? = null,

    @Column(name = "likes_count", nullable = false)
    var likesCount: Int = 0,

    @Column(name = "comments_count", nullable = false)
    var commentsCount: Int = 0,

    @Column(name = "reposts_count", nullable = false)
    var repostsCount: Int = 0,

    @Column(name = "quotes_count", nullable = false)
    var quotesCount: Int = 0,

    @Column(name = "quoted_post_id")
    var quotedPostId: Long? = null,

    @Column(name = "has_quoted_post", nullable = false)
    var hasQuotedPost: Boolean = false,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),

    @Column(name = "edited_at")
    var editedAt: Instant? = null
)
