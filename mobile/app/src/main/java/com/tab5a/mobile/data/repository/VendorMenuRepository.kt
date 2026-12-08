package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.CreateMenuItemRequestDto
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.UpdateMenuItemRequestDto
import com.tab5a.mobile.core.network.VendorMenuApi
import com.tab5a.mobile.core.network.ImageValidationResponseDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

open class VendorMenuRepository(
    private val vendorMenuApi: VendorMenuApi
) {
    open suspend fun getMenuItems(): List<MenuItemDto> {
        return vendorMenuApi.getMenuItems()
    }

    open suspend fun createMenuItem(request: CreateMenuItemRequestDto): MenuItemDto {
        return vendorMenuApi.createMenuItem(request)
    }

    open suspend fun updateMenuItem(id: Long, request: UpdateMenuItemRequestDto): MenuItemDto {
        return vendorMenuApi.updateMenuItem(id, request)
    }

    open suspend fun deleteMenuItem(id: Long) {
        val response = vendorMenuApi.deleteMenuItem(id)
        if (!response.isSuccessful) {
            throw RuntimeException("Failed to delete menu item (${response.code()})")
        }
    }

    open suspend fun uploadMenuItemImage(
        id: Long,
        bytes: ByteArray,
        mimeType: String
    ): ImageValidationResponseDto {
        val body = bytes.toRequestBody(mimeType.toMediaType())
        val fileName = if (mimeType == "image/png") "dish.png" else "dish.jpg"
        val part = MultipartBody.Part.createFormData("file", fileName, body)
        return vendorMenuApi.uploadMenuItemImage(id, part)
    }
}
