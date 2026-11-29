package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.core.network.VendorMenuApi

open class VendorMenuRepository(
    private val vendorMenuApi: VendorMenuApi
) {
    open suspend fun getMenuItems(): List<MenuItemDto> {
        return vendorMenuApi.getMenuItems()
    }
}
