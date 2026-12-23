package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.UpdateKitchenHoursRequestDto
import com.tab5a.mobile.core.network.UpdateVendorKitchenSettingsRequestDto
import com.tab5a.mobile.core.network.VendorKitchenSettingsApi
import com.tab5a.mobile.core.network.VendorKitchenSettingsDto
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

// kit-06: repository for vendor kitchen settings
open class VendorKitchenSettingsRepository(
    private val api: VendorKitchenSettingsApi
) {
    open suspend fun getSettings(): VendorKitchenSettingsDto = api.getSettings()

    open suspend fun updateSettings(
        request: UpdateVendorKitchenSettingsRequestDto
    ): VendorKitchenSettingsDto = api.updateSettings(request)

    open suspend fun updateHours(
        opensAt: String?,
        closesAt: String?
    ): VendorKitchenSettingsDto = api.updateHours(UpdateKitchenHoursRequestDto(opensAt, closesAt))

    open suspend fun uploadPhoto(
        bytes: ByteArray,
        fileName: String,
        mimeType: String
    ): VendorKitchenSettingsDto {
        val mediaType = (mimeType.takeIf { it.isNotBlank() } ?: "image/jpeg").toMediaTypeOrNull()
        val body = bytes.toRequestBody(mediaType)
        val part = MultipartBody.Part.createFormData("file", fileName.ifBlank { "kitchen.jpg" }, body)
        return api.uploadPhoto(part)
    }

    open suspend fun removePhoto(): VendorKitchenSettingsDto = api.removePhoto()
}
