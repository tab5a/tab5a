package com.tab5a.mobile.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

data class AdminUserDirectoryItemDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String,
    val isBanned: Boolean,
    val isDeleted: Boolean,
    val createdAt: String
)

data class AdminUserPageMetadataDto(
    val size: Int? = null,
    val number: Int? = null,
    val totalElements: Long? = null,
    val totalPages: Int? = null
)

/** Supports Spring's paged response serialization used by the admin directory. */
data class AdminUserPageDto(
    val content: List<AdminUserDirectoryItemDto>? = null,
    val page: AdminUserPageMetadataDto? = null,
    val number: Int? = null,
    val size: Int? = null,
    val totalElements: Long? = null,
    val totalPages: Int? = null
)

data class UpdateAdminUserStatusRequestDto(val isBanned: Boolean)

data class AdminUserStatusDto(
    val id: Long,
    val firebaseUid: String,
    val email: String,
    val role: String,
    val isBanned: Boolean
)

interface AdminUsersApi {
    @GET("/api/admin/users")
    suspend fun listUsers(
        @Query("search") search: String? = null,
        @Query("isBanned") isBanned: Boolean? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): Response<AdminUserPageDto>

    @PATCH("/api/admin/users/{id}/status")
    suspend fun updateBanStatus(
        @Path("id") userId: Long,
        @Body request: UpdateAdminUserStatusRequestDto
    ): Response<AdminUserStatusDto>
}
