package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal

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

    @Transactional
    fun createMenuItem(vendorId: Long, request: CreateMenuItemRequest): MenuItemResponse {
        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Dish name is required")
        }
        if (request.price <= BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero")
        }
        if (request.prepTimeMinutes <= 0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Prep time must be at least 1 minute")
        }

        val item = MenuItem(
            vendorId = vendorId,
            name = trimmedName,
            description = request.description.trim(),
            price = request.price,
            prepTimeMinutes = request.prepTimeMinutes,
            category = request.category.trim().ifEmpty { "Single Portions" },
            imageKey = request.imageKey?.trim()?.ifEmpty { null },
            maxQuantityPerOrder = request.maxQuantityPerOrder,
            isSoldOut = !request.isAvailable,
            isAvailable = request.isAvailable
        )

        return MenuItemResponse.from(menuItemRepository.save(item))
    }
}
