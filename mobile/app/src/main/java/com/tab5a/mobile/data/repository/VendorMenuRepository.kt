package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.CreateCategoryRequestDto
import com.tab5a.mobile.core.network.CreateMenuItemRequestDto
import com.tab5a.mobile.core.network.MenuCategoryResponseDto
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.ReplaceMenuItemOptionsRequestDto
import com.tab5a.mobile.core.network.UpdateAvailabilityRequestDto
import com.tab5a.mobile.core.network.UpdateMenuItemOfferRequestDto
import com.tab5a.mobile.core.network.UpdateMenuItemPriceRequestDto
import com.tab5a.mobile.core.network.UpdateMenuItemRequestDto
import com.tab5a.mobile.core.network.VendorMenuApi
import com.tab5a.mobile.core.network.VendorOptionGroupDto
import com.tab5a.mobile.core.network.ImageValidationResponseDto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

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
            throw HttpException(response)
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

    open suspend fun updateAvailability(id: Long, isAvailable: Boolean): MenuItemDto {
        return vendorMenuApi.updateAvailability(id, UpdateAvailabilityRequestDto(isAvailable))
    }

    open suspend fun updatePrice(id: Long, price: Double, version: Long? = null): MenuItemDto {
        return vendorMenuApi.updatePrice(id, UpdateMenuItemPriceRequestDto(price, version))
    }

    open suspend fun updateOffer(
        id: Long,
        offerPrice: Double?,
        offerEndsAt: String?,
        version: Long? = null
    ): MenuItemDto {
        return vendorMenuApi.updateOffer(id, UpdateMenuItemOfferRequestDto(offerPrice, offerEndsAt, version))
    }

    open suspend fun getCategories(): List<String> {
        return vendorMenuApi.getCategories()
    }

    open suspend fun createCategory(name: String, itemIds: List<Long> = emptyList()): MenuCategoryResponseDto {
        return vendorMenuApi.createCategory(CreateCategoryRequestDto(name, itemIds))
    }

    open suspend fun getMenuItemOptions(id: Long): List<VendorOptionGroupDto> {
        return vendorMenuApi.getMenuItemOptions(id)
    }

    open suspend fun replaceMenuItemOptions(
        id: Long,
        groups: List<VendorOptionGroupDto>
    ): List<VendorOptionGroupDto> {
        return vendorMenuApi.replaceMenuItemOptions(id, ReplaceMenuItemOptionsRequestDto(groups))
    }
}
