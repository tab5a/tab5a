package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.springframework.web.server.ResponseStatusException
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

    // menu-01 (TAB-111): service tests for adding a menu item
    @Test
    fun `createMenuItem saves item for vendor and returns response`() {
        val request = CreateMenuItemRequest(
            name = "Stuffed Vine Leaves",
            description = "Herbed Egyptian spiced rice",
            price = BigDecimal("130.00"),
            prepTimeMinutes = 30,
            category = "Single Portions",
            imageKey = "dishes/vine-leaves.jpg",
            maxQuantityPerOrder = 5,
            isAvailable = true
        )
        `when`(menuItemRepository.save(any(MenuItem::class.java))).thenAnswer { invocation ->
            val saved = invocation.getArgument<MenuItem>(0)
            MenuItem(
                id = 42L,
                vendorId = saved.vendorId,
                name = saved.name,
                description = saved.description,
                price = saved.price,
                prepTimeMinutes = saved.prepTimeMinutes,
                category = saved.category,
                imageKey = saved.imageKey,
                maxQuantityPerOrder = saved.maxQuantityPerOrder,
                isSoldOut = saved.isSoldOut,
                isAvailable = saved.isAvailable
            )
        }

        val result = vendorMenuService.createMenuItem(5L, request)

        assertEquals(42L, result.id)
        assertEquals("Stuffed Vine Leaves", result.name)
        assertEquals(BigDecimal("130.00"), result.price)
        assertEquals(30, result.prepTimeMinutes)
        assertEquals("Single Portions", result.category)
        assertEquals("dishes/vine-leaves.jpg", result.imageKey)
        assertEquals(5, result.maxQuantityPerOrder)
        assertTrue(result.isAvailable)
        verify(menuItemRepository).save(any(MenuItem::class.java))
    }

    @Test
    fun `createMenuItem rejects blank name`() {
        val request = CreateMenuItemRequest(
            name = "   ",
            description = "Desc",
            price = BigDecimal("50.00"),
            prepTimeMinutes = 20,
            category = "Single Portions"
        )

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }
    }

    @Test
    fun `createMenuItem rejects non-positive price`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            description = "Classic bowl",
            price = BigDecimal.ZERO,
            prepTimeMinutes = 15,
            category = "Single Portions"
        )

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }
    }

    @Test
    fun `createMenuItem rejects non-positive prep time`() {
        val request = CreateMenuItemRequest(
            name = "Koshary",
            description = "Classic bowl",
            price = BigDecimal("80.00"),
            prepTimeMinutes = 0,
            category = "Single Portions"
        )

        assertThrows(ResponseStatusException::class.java) {
            vendorMenuService.createMenuItem(5L, request)
        }
    }
}
