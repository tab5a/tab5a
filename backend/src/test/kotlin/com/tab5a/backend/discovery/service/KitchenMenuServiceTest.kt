package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.model.AllergenTag
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.util.Optional

class KitchenMenuServiceTest {

    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var optionGroupRepository: MenuItemOptionGroupRepository
    private lateinit var optionRepository: MenuItemOptionRepository
    private lateinit var service: KitchenMenuService

    @BeforeEach
    fun setUp() {
        kitchenRepository = mockk()
        menuItemRepository = mockk()
        optionGroupRepository = mockk()
        optionRepository = mockk()
        service = KitchenMenuService(kitchenRepository, menuItemRepository, optionGroupRepository, optionRepository)
        every { kitchenRepository.findByIdAndIsActiveTrue(7L) } returns Optional.of(kitchen())
    }

    private fun kitchen() = Kitchen(
        id = 7L,
        ownerUserId = 107L,
        name = "Teta Nadia's Kitchen",
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        primaryCategory = "SAVORY_HOME_FEASTS"
    )

    private fun item(
        id: Long,
        category: String,
        isSoldOut: Boolean = false,
        imageKey: String? = null
    ) = MenuItem(
        id = id,
        vendorId = 107L,
        name = "Dish $id",
        description = "Description $id",
        price = BigDecimal("100.00"),
        category = category,
        imageKey = imageKey,
        isSoldOut = isSoldOut,
        isAvailable = !isSoldOut
    )

    private fun stubItems(items: List<MenuItem>) {
        every { menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(107L) } returns items
    }

    private fun stubNoOptions() {
        every { optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(any()) } returns emptyList()
    }

    @Test
    fun `orders sections by default categories then custom categories A-Z`() {
        stubItems(
            listOf(
                item(1, "Drinks"),
                item(2, "Desserts"),
                item(3, "Appetizers"),
                item(4, "Single Portions"),
                item(5, "Trays & Feasts"),
                item(6, "Single Portions")
            )
        )
        stubNoOptions()

        val menu = service.getKitchenMenu(7L)

        assertEquals(7L, menu.kitchenId)
        assertEquals(
            listOf("Single Portions", "Trays & Feasts", "Desserts", "Appetizers", "Drinks"),
            menu.sections.map { it.title }
        )
        assertEquals(listOf(4L, 6L), menu.sections.first().items.map { it.id })
    }

    @Test
    fun `looks up the menu through the kitchen owner and skips the offers section until offers exist`() {
        stubItems(listOf(item(1, "Single Portions")))
        stubNoOptions()

        val menu = service.getKitchenMenu(7L)

        assertTrue(menu.sections.none { it.key == "offers" })
        val dish = menu.sections.single().items.single()
        assertNull(dish.offerPrice)
        assertNull(dish.offerEndsAt)
        verify { menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(107L) }
    }

    @Test
    fun `attaches option groups in order and marks hasOptions`() {
        stubItems(listOf(item(1, "Single Portions"), item(2, "Single Portions")))
        every { optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(1L, 2L)) } returns listOf(
            MenuItemOptionGroup(id = 11, menuItemId = 1, name = "Size", isRequired = true, minSelect = 1, maxSelect = 1, sortOrder = 0),
            MenuItemOptionGroup(id = 12, menuItemId = 1, name = "Extras", isRequired = false, minSelect = 0, maxSelect = 3, sortOrder = 1),
            // a group with no options is not shown
            MenuItemOptionGroup(id = 13, menuItemId = 2, name = "Empty", sortOrder = 0)
        )
        every { optionRepository.findAllByGroupIdInOrderBySortOrderAscIdAsc(listOf(11L, 12L, 13L)) } returns listOf(
            MenuItemOption(id = 101, groupId = 11, name = "Regular", extraPrice = BigDecimal.ZERO, sortOrder = 0),
            MenuItemOption(id = 102, groupId = 11, name = "Large", extraPrice = BigDecimal("40.00"), sortOrder = 1),
            MenuItemOption(id = 103, groupId = 12, name = "Extra rice", extraPrice = BigDecimal("20.00"), sortOrder = 0)
        )

        val items = service.getKitchenMenu(7L).sections.single().items

        val withOptions = items.first { it.id == 1L }
        assertTrue(withOptions.hasOptions)
        assertEquals(listOf("Size", "Extras"), withOptions.optionGroups.map { it.name })
        assertEquals(listOf("Regular", "Large"), withOptions.optionGroups.first().options.map { it.name })
        assertTrue(withOptions.optionGroups.first().isRequired)
        assertEquals(3, withOptions.optionGroups[1].maxSelect)

        val withoutOptions = items.first { it.id == 2L }
        assertFalse(withoutOptions.hasOptions)
        assertTrue(withoutOptions.optionGroups.isEmpty())
    }

    @Test
    fun `maps sold out, image key and allergens`() {
        val soldOut = item(1, "Desserts", isSoldOut = true, imageKey = "https://img.example/om-ali.jpg")
        soldOut.allergens = mutableSetOf(AllergenTag.NUTS, AllergenTag.DAIRY)
        stubItems(listOf(soldOut, item(2, "Desserts", imageKey = " ")))
        stubNoOptions()

        val items = service.getKitchenMenu(7L).sections.single().items

        assertTrue(items[0].isSoldOut)
        assertEquals("https://img.example/om-ali.jpg", items[0].imageUrl)
        assertEquals(listOf(AllergenTag.DAIRY, AllergenTag.NUTS), items[0].allergens)
        assertFalse(items[1].isSoldOut)
        assertNull(items[1].imageUrl)
    }

    @Test
    fun `a kitchen without items returns no sections`() {
        stubItems(emptyList())

        val menu = service.getKitchenMenu(7L)

        assertTrue(menu.sections.isEmpty())
        verify(exactly = 0) { optionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(any()) }
    }

    @Test
    fun `missing or inactive kitchen is 404`() {
        every { kitchenRepository.findByIdAndIsActiveTrue(99L) } returns Optional.empty()

        val error = assertThrows<ResponseStatusException> { service.getKitchenMenu(99L) }

        assertEquals(HttpStatus.NOT_FOUND, error.statusCode)
    }
}
