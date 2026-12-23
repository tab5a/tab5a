package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

// vend-04 (TAB-56 / TAB-165): queue summary card DTO
data class AdminVendorApplicationSummaryDto(
    val applicationId: Long,
    val userId: Long,
    val applicantName: String,
    val applicantEmail: String,
    val kitchenName: String,
    val neighborhoodArea: String,
    val primaryCategory: String,
    val status: String,
    val submittedAt: String,
    val reviewedAt: String? = null,
    val reviewedByAdminId: Long? = null,
    val reviewedByAdminName: String? = null
)

// vend-04 (TAB-56 / TAB-165): paginated admin queue response with status tab counts
data class AdminVendorApplicationPageResponseDto(
    val content: List<AdminVendorApplicationSummaryDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 20,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val pendingCount: Long = 0,
    val approvedCount: Long = 0,
    val rejectedCount: Long = 0
)

// vend-04 (TAB-56 / TAB-165): full admin-only application detail including private exactAddress
data class AdminVendorApplicationDetailDto(
    val applicationId: Long,
    val userId: Long,
    val applicantName: String,
    val applicantEmail: String,
    val applicantRole: String? = null,
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val exactAddress: String,
    val primaryCategory: String,
    val kitchenBio: String? = null,
    val acceptedTerms: Boolean = true,
    val status: String,
    val submittedAt: String,
    val reviewedByAdminId: Long? = null,
    val reviewedByAdminName: String? = null,
    val reviewedAt: String? = null,
    val rejectionReason: String? = null,
    val phoneVerifiedAt: String? = null,
    val hasNationalIdFront: Boolean = false,
    val hasNationalIdBack: Boolean = false,
    val hasSelfie: Boolean = false
)

// adm-04 & adm-05: admin decision request payload
data class VendorApplicationDecisionRequestDto(
    val decision: String,
    val reason: String? = null
)

interface AdminVendorApplicationsApi {
    @GET("/api/admin/vendor-applications")
    suspend fun listApplications(
        @Query("status") status: String? = null,
        @Query("neighborhood") neighborhood: String? = null,
        @Query("category") category: String? = null,
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
        @Query("sort") sort: String = "createdAt,desc"
    ): Response<AdminVendorApplicationPageResponseDto>

    @GET("/api/admin/vendor-applications/{id}")
    suspend fun getApplicationDetail(
        @Path("id") id: Long
    ): Response<AdminVendorApplicationDetailDto>

    @PUT("/api/admin/vendor-applications/{id}/decision")
    suspend fun decideApplication(
        @Path("id") id: Long,
        @Body request: VendorApplicationDecisionRequestDto
    ): Response<AdminVendorApplicationDetailDto>
}
