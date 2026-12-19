package com.tab5a.backend.community.dto

import com.tab5a.backend.community.model.PostCategory
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class PostMentionRequest(
    @field:NotBlank(message = "Mention targetType is required")
    val targetType: String, // "USER" or "KITCHEN"

    @field:NotNull(message = "Mention targetId is required")
    val targetId: Long,

    @field:Size(max = 120, message = "Mention label cannot exceed 120 characters")
    val label: String? = null
)

data class CreatePostRequest(
    @field:NotNull(message = "Category is required")
    val category: PostCategory,

    @field:Size(max = 150, message = "Title cannot exceed 150 characters")
    val title: String? = null,

    @field:Size(max = 1000, message = "Caption cannot exceed 1000 characters")
    val caption: String? = null,

    val isPublic: Boolean? = null,

    @field:Size(max = 64, message = "Prep time badge cannot exceed 64 characters")
    val prepTimeBadge: String? = null,

    val kitchenId: Long? = null,
    val isRecommended: Boolean? = null,

    @field:Valid
    @field:Size(max = 5, message = "A post can have at most 5 images")
    val images: List<PostImageRequest> = emptyList(),

    val mentionedUserIds: List<Long> = emptyList(),
    val mentionedKitchenIds: List<Long> = emptyList(),

    @field:Valid
    @field:Size(max = 20, message = "A post can have at most 20 mentions")
    val mentions: List<PostMentionRequest>? = null,

    val quotedPostId: Long? = null
)
