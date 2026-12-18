package com.tab5a.mobile.core.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

data class SubmitVendorSupportRequestDto(val category: String, val description: String)
data class VendorSupportRequestDto(
    val id: Long,
    val category: String,
    val description: String,
    val status: String,
    val response: String?,
    val createdAt: String,
    val updatedAt: String
)
data class AdminVendorSupportRequestDto(
    val id: Long,
    val vendorId: Long,
    val vendorName: String,
    val vendorEmail: String,
    val category: String,
    val description: String,
    val status: String,
    val response: String?,
    val internalNote: String?,
    val createdAt: String,
    val updatedAt: String
)

interface VendorSupportApi {
    @POST("/api/vendor/support-requests")
    suspend fun submit(@Body request: SubmitVendorSupportRequestDto): VendorSupportRequestDto

    @GET("/api/vendor/support-requests")
    suspend fun mine(@Query("page") page: Int = 0, @Query("size") size: Int = 50): SupportPageDto<VendorSupportRequestDto>

    @GET("/api/vendor/support-requests/{id}")
    suspend fun getMine(@Path("id") id: Long): VendorSupportRequestDto

    @GET("/api/admin/vendor-support-requests")
    suspend fun adminList(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("search") search: String? = null,
        @Query("status") status: String? = null,
        @Query("fromDate") fromDate: String? = null,
        @Query("toDate") toDate: String? = null
    ): SupportPageDto<AdminVendorSupportRequestDto>

    @GET("/api/admin/vendor-support-requests/{id}")
    suspend fun adminGet(@Path("id") id: Long): AdminVendorSupportRequestDto

    @PATCH("/api/admin/vendor-support-requests/{id}")
    suspend fun adminUpdate(@Path("id") id: Long, @Body request: UpdateSupportCaseRequestDto): AdminVendorSupportRequestDto
}
