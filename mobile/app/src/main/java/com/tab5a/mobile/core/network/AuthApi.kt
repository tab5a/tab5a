package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST

data class UserSyncResponse(
    val id: Long,
    val email: String,
    val role: String,
    val isBanned: Boolean
)

data class MessageResponse(val message: String)

/**
 * REST API Endpoints contract between Mobile and Spring Boot backend
 */
interface AuthApi {
    @POST("/api/auth/sync")
    suspend fun syncUser(): Response<UserSyncResponse>

    @GET("/api/public/ping")
    suspend fun testPublic(): Response<MessageResponse>

    @GET("/api/customer/hello")
    suspend fun testCustomer(): Response<MessageResponse>

    @GET("/api/admin/hello")
    suspend fun testAdmin(): Response<MessageResponse>
}
