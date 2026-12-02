package com.tab5a.backend.onboarding.dto

// vend-04 (TAB-56 / TAB-165): paginated admin queue response with status tab counts
data class AdminVendorApplicationPageResponse(
    val content: List<AdminVendorApplicationSummaryDto>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
    val hasNext: Boolean,
    val pendingCount: Long,
    val approvedCount: Long,
    val rejectedCount: Long
)