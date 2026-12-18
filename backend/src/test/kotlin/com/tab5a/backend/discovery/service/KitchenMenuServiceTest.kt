package com.tab5a.backend.discovery.service

import com.tab5a.backend.menu.service.DailyBatchService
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
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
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
        service = KitchenMenuService(kitchenRepository, menuItemRepository, optionGroupRepository, optionRepository, noDailyLimits())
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

    private val now = Instant.parse("2026-12-10T12:00:00Z")

    private fun serviceAt(instant: Instant) = KitchenMenuService(
        kitchenRepository, menuItemRepository, optionGroupRepository, optionRepository, noDailyLimits(),
        Clock.fixed(instant, ZoneOffset.UTC)
    )

    // no dish has a daily batch limit in these tests
    private fun noDailyLimits() = mockk<DailyBatchService>(relaxed = true).also { every { it.getCurrentStates(any(), any()) } returns emptyMap() }

    private fun item(
        id: Long,
        category: String,
        isSoldOut: Boolean = false,
        imageKey: String? = null,
        offerPrice: String? = null,
        offerEndsAt: Instant? = null
    ) = MenuItem(
        id = id,
        vendorId = 107L,
        name = "Dish $id",
        description = "Description $id",
        price = BigDecimal("100.00"),
        category = category,
        imageKey = imageKey,
        isSoldOut = isSoldOut,
        isAvailable = !isSoldOut,
        offerPrice = offerPrice?.let(::BigDecimal),
        offerEndsAt = offerEndsAt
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
    fun `looks up the menu through the kitchen owner and has no offers section when nothing is on offer`() {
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

    @Test
    fun `active offers come first and also stay in their own category with the offer price`() {
        val endsAt = now.plusSeconds(4 * 3600)
        stubItems(
            listOf(
                item(1, "Single Portions", offerPrice = "80.00", offerEndsAt = endsAt),
                item(2, "Desserts")
            )
        )
        stubNoOptions()

        val menu = serviceAt(now).getKitchenMenu(7L)

        assertEquals(listOf("offers", "Single Portions", "Desserts"), menu.sections.map { it.key })
        assertEquals("Offers", menu.sections[0].title)
        val offer = menu.sections[0].items.single()
        assertEquals(1L, offer.id)
        assertEquals(BigDecimal("80.00"), offer.offerPrice)
        assertEquals(endsAt, offer.offerEndsAt)
        assertEquals(BigDecimal("80.00"), menu.sections[1].items.single().offerPrice)
        assertNull(menu.sections[2].items.single().offerPrice)
    }

    @Test
    fun `expired and not-cheaper offers are sent as no offer and make no offers section`() {
        stubItems(
            listOf(
                item(1, "Single Portions", offerPrice = "80.00", offerEndsAt = now.minusSeconds(60)),
                item(2, "Single Portions", offerPrice = "100.00")
            )
        )
        stubNoOptions()

        val menu = serviceAt(now).getKitchenMenu(7L)

        assertEquals(listOf("Single Portions"), menu.sections.map { it.key })
        menu.sections.single().items.forEach {
            assertNull(it.offerPrice)
            assertNull(it.offerEndsAt)
        }
    }

    @Test
    fun `a sold-out dish on offer stays out of offers but keeps the offer price in its category`() {
        stubItems(listOf(item(1, "Desserts", isSoldOut = true, offerPrice = "70.00")))
        stubNoOptions()

        val menu = serviceAt(now).getKitchenMenu(7L)

        assertEquals(listOf("Desserts"), menu.sections.map { it.key })
        assertEquals(BigDecimal("70.00"), menu.sections.single().items.single().offerPrice)
    }

    @Test
    fun `offers are ordered by soonest end, open-ended last`() {
        stubItems(
            listOf(
                item(1, "Single Portions", offerPrice = "90.00"),
                item(2, "Single Portions", offerPrice = "90.00", offerEndsAt = now.plusSeconds(7200)),
                item(3, "Single Portions", offerPrice = "90.00", offerEndsAt = now.plusSeconds(600))
            )
        )
        stubNoOptions()

        val offers = serviceAt(now).getKitchenMenu(7L).sections.first()

        assertEquals(listOf(3L, 2L, 1L), offers.items.map { it.id })
    }
}
