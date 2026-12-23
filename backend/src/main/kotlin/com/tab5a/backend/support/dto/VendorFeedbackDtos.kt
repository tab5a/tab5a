package com.tab5a.backend.support.dto

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

enum class VendorSupportCategory { ORDER_ISSUE, ACCOUNT_ISSUE, PLATFORM_ISSUE, OTHER }

data class SubmitVendorSupportRequest(
    val category: VendorSupportCategory,
    @field:NotBlank @field:Size(max = 2000) val description: String
)

data class VendorSupportRequestDto(
    val id: Long,
    val category: VendorSupportCategory,
    val description: String,
    val status: SupportCaseStatus,
    val response: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class AdminVendorSupportRequestDto(
    val id: Long,
    val vendorId: Long,
    val vendorName: String,
    val vendorEmail: String,
    val category: VendorSupportCategory,
    val description: String,
    val status: SupportCaseStatus,
    val response: String?,
    val internalNote: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class SubmitKitchenReviewRequest(
    val orderId: Long,
    @field:Min(1) @field:Max(5) val rating: Int,
    @field:Size(max = 1000) val reviewText: String? = null
)

data class UpdateKitchenReviewRequest(
    @field:Min(1) @field:Max(5) val rating: Int,
    @field:Size(max = 1000) val reviewText: String? = null
)

data class KitchenReviewDto(
    val id: Long,
    val customerName: String,
    val rating: Int,
    val reviewText: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    val isMine: Boolean = false
)

data class AdminKitchenReviewDto(
    val id: Long,
    val kitchenId: Long,
    val kitchenName: String,
    val vendorId: Long,
    val vendorName: String,
    val customerId: Long,
    val customerName: String,
    val orderId: Long,
    val rating: Int,
    val reviewText: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class KitchenReviewPageDto(
    val kitchenId: Long,
    val averageRating: Double,
    val reviewCount: Long,
    val page: Int,
    val size: Int,
    val totalPages: Int,
    val reviews: List<KitchenReviewDto>
)

data class ReviewEligibilityDto(val eligibleOrderIds: List<Long>, val ownReviews: List<KitchenReviewDto>)
