package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.UpdateKitchenHoursRequestDto
import com.tab5a.mobile.core.network.UpdateVendorKitchenSettingsRequestDto
import com.tab5a.mobile.core.network.VendorKitchenSettingsApi
import com.tab5a.mobile.core.network.VendorKitchenSettingsDto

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
}
