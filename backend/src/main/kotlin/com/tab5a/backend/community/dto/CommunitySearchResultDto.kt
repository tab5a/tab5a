package com.tab5a.backend.community.dto

data class CommunitySearchResultDto(
    val id: Long,
    val name: String,
    val avatarUrl: String?,
    val type: CommunitySearchType
)
