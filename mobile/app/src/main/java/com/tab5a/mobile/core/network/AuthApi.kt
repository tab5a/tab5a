package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

// auth-06: body of POST /api/auth/sync (name is optional, google users have none)
data class AuthSyncRequest(
    val name: String? = null
)

// auth-06: what the backend returns for the user record
data class AuthSyncResponse(
    val userId: Long,
    val firebaseUid: String,
    val name: String,
    val email: String,
    val role: String,
    val emailVerified: Boolean
)

data class MessageResponse(val message: String)

/**
 * REST API Endpoints contract between Mobile and Spring Boot backend
 */
interface AuthApi {
    // 201 when the user record was created, 200 when it already existed
    @POST("/api/auth/sync")
    suspend fun syncUser(
        @Header("Authorization") authorization: String,
        @Body request: AuthSyncRequest
    ): AuthSyncResponse

    @GET("/api/public/ping")
    suspend fun testPublic(): Response<MessageResponse>

    @GET("/api/customer/hello")
    suspend fun testCustomer(): Response<MessageResponse>

    @GET("/api/admin/hello")
    suspend fun testAdmin(): Response<MessageResponse>
}
