package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AdminMenuItemPageDto
import com.tab5a.mobile.core.network.AdminMenuModerationApi
import com.tab5a.mobile.core.network.AdminRemoveMenuItemRequestDto

class AdminMenuModerationRepository(private val api: AdminMenuModerationApi) {
    suspend fun listMenuItems(search: String?, page: Int, size: Int): AdminMenuItemPageDto {
        val response = api.listMenuItems(search, page, size)
        if (!response.isSuccessful) {
            throw IllegalStateException(apiError(response, "Could not load menu items."))
        }
        return response.body() ?: throw IllegalStateException("The server returned an empty menu list.")
    }

    suspend fun removeMenuItem(menuItemId: Long, reason: String) {
        val response = api.removeMenuItem(menuItemId, AdminRemoveMenuItemRequestDto(reason))
        if (!response.isSuccessful) {
            throw IllegalStateException(apiError(response, "Could not remove this menu item."))
        }
    }

    private fun apiError(response: retrofit2.Response<*>, fallback: String): String {
        val body = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val message = Regex("\"(?:message|error)\"\\s*:\\s*\"([^\"]+)\"")
            .find(body)?.groupValues?.getOrNull(1)
        return message ?: "$fallback (HTTP ${response.code()})."
    }
}
