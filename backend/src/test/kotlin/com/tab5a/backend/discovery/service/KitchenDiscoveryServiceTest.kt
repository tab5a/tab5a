package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.Pageable
import java.math.BigDecimal

class KitchenDiscoveryServiceTest {

    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var service: KitchenDiscoveryService

    @BeforeEach
    fun setUp() {
        kitchenRepository = mockk()
        service = KitchenDiscoveryService(kitchenRepository)
    }

    private fun sampleKitchen(
        id: Long = 1L,
        name: String = "Teta Nadia's Kitchen",
        category: String = "SAVORY_HOME_FEASTS",
        followerCount: Int = 340,
        rating: BigDecimal = BigDecimal("4.90")
    ) = Kitchen(
        id = id,
        ownerUserId = id + 100,
        name = name,
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        primaryCategory = category,
        bio = "Authentic Alexandrian home cooking",
        rating = rating,
        ratingCount = 128,
        followerCount = followerCount,
        isActive = true
    )

    @Test
    fun `getPopularKitchens normalizes All and blank filters to null`() {
        val pageableSlot = slot<Pageable>()
        every {
            kitchenRepository.findPopularKitchens(null, null, capture(pageableSlot))
        } returns listOf(sampleKitchen())

        val result = service.getPopularKitchens(category = "All", query = "   ", limit = 10)

        assertEquals(1, result.size)
        assertEquals("SAVORY_HOME_FEASTS", result.first().primaryCategory)
        assertEquals(10, pageableSlot.captured.pageSize)
        verify(exactly = 1) {
            kitchenRepository.findPopularKitchens(null, null, any())
        }
    }

    @Test
    fun `getPopularKitchens forwards trimmed category and search query and clamps limit`() {
        val pageableSlot = slot<Pageable>()
        every {
            kitchenRepository.findPopularKitchens("SWEET_DESSERTS", "kunafa", capture(pageableSlot))
        } returns listOf(sampleKitchen(name = "Sweet Bites Home", category = "SWEET_DESSERTS"))

        val result = service.getPopularKitchens(
            category = " SWEET_DESSERTS ",
            query = " kunafa ",
            limit = 200
        )

        assertEquals(1, result.size)
        assertEquals("SWEET_DESSERTS", result.first().primaryCategory)
        assertEquals(KitchenDiscoveryService.MAX_POPULAR_LIMIT, pageableSlot.captured.pageSize)
    }
}
