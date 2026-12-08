package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.CreateCategoryRequestDto
import com.tab5a.mobile.core.network.CreateMenuItemRequestDto
import com.tab5a.mobile.core.network.MenuCategoryResponseDto
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.UpdateAvailabilityRequestDto
import com.tab5a.mobile.core.network.UpdateMenuItemRequestDto
import com.tab5a.mobile.core.network.VendorMenuApi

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

    open suspend fun updateAvailability(id: Long, isAvailable: Boolean): MenuItemDto {
        return vendorMenuApi.updateAvailability(id, UpdateAvailabilityRequestDto(isAvailable))
    }

    open suspend fun getCategories(): List<String> {
        return vendorMenuApi.getCategories()
    }

    open suspend fun createCategory(name: String, itemIds: List<Long> = emptyList()): MenuCategoryResponseDto {
        return vendorMenuApi.createCategory(CreateCategoryRequestDto(name, itemIds))
    }
}
