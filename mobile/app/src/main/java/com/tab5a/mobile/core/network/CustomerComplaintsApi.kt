package com.tab5a.mobile.core.network

import retrofit2.http.*

data class SubmitCustomerComplaintRequestDto(val kitchenId: Long, val category: String, val description: String)
data class CustomerComplaintDto(
    val id: Long, val kitchenId: Long, val kitchenName: String, val category: String, val description: String,
    val status: String, val response: String?, val createdAt: String, val updatedAt: String
)
data class AdminCustomerComplaintDto(
    val id: Long, val customerId: Long, val customerName: String, val customerEmail: String,
    val kitchenId: Long, val kitchenName: String, val category: String, val description: String,
    val status: String, val response: String?, val internalNote: String?, val createdAt: String, val updatedAt: String
)
data class SupportPageDto<T>(val content: List<T> = emptyList(), val page: Int, val size: Int, val totalElements: Long, val totalPages: Int)
data class UpdateSupportCaseRequestDto(val status: String? = null, val response: String? = null, val internalNote: String? = null)

interface CustomerComplaintsApi {
    @POST("/api/customer/complaints")
    suspend fun submit(@Body request: SubmitCustomerComplaintRequestDto): CustomerComplaintDto
    @GET("/api/customer/complaints")
    suspend fun mine(@Query("page") page: Int = 0, @Query("size") size: Int = 50): SupportPageDto<CustomerComplaintDto>
    @GET("/api/customer/complaints/{id}")
    suspend fun getMine(@Path("id") id: Long): CustomerComplaintDto
    @GET("/api/admin/customer-complaints")
    suspend fun adminList(
        @Query("page") page: Int = 0, @Query("size") size: Int = 50,
        @Query("search") search: String? = null, @Query("status") status: String? = null,
        @Query("fromDate") fromDate: String? = null, @Query("toDate") toDate: String? = null
    ): SupportPageDto<AdminCustomerComplaintDto>
    @GET("/api/admin/customer-complaints/{id}")
    suspend fun adminGet(@Path("id") id: Long): AdminCustomerComplaintDto
    @PATCH("/api/admin/customer-complaints/{id}")
    suspend fun adminUpdate(@Path("id") id: Long, @Body request: UpdateSupportCaseRequestDto): AdminCustomerComplaintDto
}
