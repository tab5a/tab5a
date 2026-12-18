package com.tab5a.backend.community.dto

import jakarta.validation.constraints.Size

enum class CommunitySearchType {
    USER,
    VENDOR
}

data class CommunitySearchRequest(
    @field:Size(max = 100, message = "Search query must not exceed 100 characters")
    val q: String = "",
    val type: CommunitySearchType = CommunitySearchType.USER
)
