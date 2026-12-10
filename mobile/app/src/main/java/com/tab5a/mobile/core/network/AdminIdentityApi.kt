package com.tab5a.mobile.core.network

import retrofit2.http.GET

data class AdminIdentityDto(
    val id: Long,
    val adminCode: String,
    val name: String,
    val email: String,
    val role: String,
    val createdAt: String
)

interface AdminIdentityApi {
    @GET("/api/admin/me")
    suspend fun getCurrentAdmin(): AdminIdentityDto
}
