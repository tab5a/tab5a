package com.tab5a.backend.discovery.dto

data class PopularKitchensPageResponse(
    val content: List<PopularKitchenResponse>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean
)