package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class VendorMenuService(
    private val menuItemRepository: MenuItemRepository
) {
    @Transactional(readOnly = true)
    fun getVendorMenu(vendorId: Long): List<MenuItemResponse> {
        return menuItemRepository
            .findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId)
            .map { MenuItemResponse.from(it) }
    }
}
