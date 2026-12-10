package com.tab5a.backend.config

import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class KitchenMenuSeederOffersTest {

    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private lateinit var menuItemRepository: MenuItemRepository
    private lateinit var seeder: KitchenMenuSeeder

    @BeforeEach
    fun setUp() {
        menuItemRepository = mockk()
        every { menuItemRepository.saveAll(any<List<MenuItem>>()) } answers { firstArg() }
        seeder = KitchenMenuSeeder(
            menuItemRepository,
            mockk<MenuCategoryRepository>(),
            mockk<MenuItemOptionGroupRepository>(),
            mockk<MenuItemOptionRepository>(),
            Clock.fixed(now, ZoneOffset.UTC)
        )
    }

    private fun item(id: Long, price: String, soldOut: Boolean = false, offerPrice: String? = null, endsAt: Instant? = null) =
        MenuItem(
            id = id,
            vendorId = 5L,
            name = "Dish $id",
            price = BigDecimal(price),
            isSoldOut = soldOut,
            isAvailable = !soldOut,
            offerPrice = offerPrice?.let(::BigDecimal),
            offerEndsAt = endsAt
        )

    private fun stub(items: List<MenuItem>) {
        every { menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc(5L) } returns items
    }

    @Test
    fun `puts a timed and an open-ended offer on the first two available dishes`() {
        val items = listOf(item(1, "100.00", soldOut = true), item(2, "145.00"), item(3, "90.00"), item(4, "60.00"))
        stub(items)

        assertEquals(2, seeder.seedOffers(5L))

        assertNull(items[0].offerPrice)
        assertEquals(BigDecimal("115.00"), items[1].offerPrice) // 145 - 20% = 116 -> 115
        assertEquals(now.plus(Duration.ofHours(8)), items[1].offerEndsAt)
        assertEquals(BigDecimal("75.00"), items[2].offerPrice)  // 90 - 15% = 76.5 -> 75
        assertNull(items[2].offerEndsAt)
        assertNull(items[3].offerPrice)
        items.filter { it.offerPrice != null }.forEach { assertTrue(it.offerPrice!! < it.price) }
    }

    @Test
    fun `leaves kitchens that already have an active offer alone`() {
        stub(listOf(item(1, "100.00", offerPrice = "80.00", endsAt = now.plusSeconds(60)), item(2, "50.00")))

        assertEquals(0, seeder.seedOffers(5L))
        verify(exactly = 0) { menuItemRepository.saveAll(any<List<MenuItem>>()) }
    }

    @Test
    fun `starts fresh offers once the old one has ended`() {
        val items = listOf(item(1, "100.00", offerPrice = "80.00", endsAt = now.minusSeconds(60)), item(2, "50.00"))
        stub(items)

        assertEquals(2, seeder.seedOffers(5L))
        assertEquals(now.plus(Duration.ofHours(8)), items[0].offerEndsAt)
    }

    @Test
    fun `a cheap dish still gets an offer below its price`() {
        val items = listOf(item(1, "4.00"))
        stub(items)

        seeder.seedOffers(5L)

        assertTrue(items[0].offerPrice!! < items[0].price)
        assertTrue(items[0].offerPrice!!.signum() > 0)
    }
}
