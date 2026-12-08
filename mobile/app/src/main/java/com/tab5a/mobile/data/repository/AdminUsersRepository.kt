package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AdminUserPageDto
import com.tab5a.mobile.core.network.AdminUserStatusDto
import com.tab5a.mobile.core.network.AdminUsersApi
import com.tab5a.mobile.core.network.UpdateAdminUserStatusRequestDto
import retrofit2.Response

class AdminUsersRepository(private val api: AdminUsersApi) {
    suspend fun listUsers(
        search: String?,
        isBanned: Boolean?,
        page: Int,
        size: Int
    ): Response<AdminUserPageDto> = api.listUsers(search, isBanned, page, size)

    suspend fun updateBanStatus(userId: Long, isBanned: Boolean): Response<AdminUserStatusDto> =
        api.updateBanStatus(userId, UpdateAdminUserStatusRequestDto(isBanned))
}
