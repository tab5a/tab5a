package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import java.math.BigDecimal

class VendorMenuServiceTest {

    private val menuItemRepository: MenuItemRepository = mock(MenuItemRepository::class.java)
    private val vendorMenuService = VendorMenuService(menuItemRepository)

    @Test
    fun `getVendorMenu returns mapped non-deleted items for vendor`() {
        val item = MenuItem(
            id = 10L,
            vendorId = 5L,
            name = "Authentic Egyptian Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = BigDecimal("190.00"),
            prepTimeMinutes = 45,
            category = "Trays & Feasts",
            isAvailable = true
        )
        `when`(menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(5L))
            .thenReturn(listOf(item))

        val result = vendorMenuService.getVendorMenu(5L)

        assertEquals(1, result.size)
        assertEquals(10L, result[0].id)
        assertEquals("Authentic Egyptian Meat Tagine", result[0].name)
        assertEquals(BigDecimal("190.00"), result[0].price)
        assertEquals("Trays & Feasts", result[0].category)
        assertTrue(result[0].isAvailable)
        verify(menuItemRepository).findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(5L)
    }

    @Test
    fun `getVendorMenu returns empty list when vendor has no items`() {
        `when`(menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(99L))
            .thenReturn(emptyList())

        val result = vendorMenuService.getVendorMenu(99L)

        assertTrue(result.isEmpty())
    }
}
