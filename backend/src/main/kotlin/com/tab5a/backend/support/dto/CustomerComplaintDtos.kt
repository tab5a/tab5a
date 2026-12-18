package com.tab5a.backend.support.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import java.time.Instant

enum class ComplaintCategory { ORDER_ISSUE, FOOD_QUALITY, SAFETY_CONCERN, SERVICE, OTHER }
enum class SupportCaseStatus { OPEN, IN_PROGRESS, RESOLVED }

data class SubmitCustomerComplaintRequest(
    val kitchenId: Long,
    val category: ComplaintCategory,
    @field:NotBlank @field:Size(max = 2000) val description: String
)

data class UpdateSupportCaseRequest(
    val status: SupportCaseStatus? = null,
    val response: String? = null,
    val internalNote: String? = null
)

data class CustomerComplaintDto(
    val id: Long,
    val kitchenId: Long,
    val kitchenName: String,
    val category: ComplaintCategory,
    val description: String,
    val status: SupportCaseStatus,
    val response: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class AdminCustomerComplaintDto(
    val id: Long,
    val customerId: Long,
    val customerName: String,
    val customerEmail: String,
    val kitchenId: Long,
    val kitchenName: String,
    val category: ComplaintCategory,
    val description: String,
    val status: SupportCaseStatus,
    val response: String?,
    val internalNote: String?,
    val createdAt: Instant,
    val updatedAt: Instant
)

data class SupportPageDto<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)
