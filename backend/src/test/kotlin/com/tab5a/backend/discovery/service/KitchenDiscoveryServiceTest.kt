package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.PopularKitchenResponse
import com.tab5a.backend.discovery.dto.PopularKitchensPageResponse
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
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
        val pageable = PageRequest.of(0, 10)
        val pageableSlot = slot<Pageable>()
        val kitchenPage = PageImpl(listOf(sampleKitchen()), pageable, 1)
        every {
            kitchenRepository.findPopularKitchens(null, null, capture(pageableSlot))
        } returns kitchenPage

        val result = service.getPopularKitchens(category = "All", query = "   ", page = 0, size = 10)

        assertEquals(1, result.content.size)
        assertEquals("SAVORY_HOME_FEASTS", result.content.first().primaryCategory)
        assertEquals(10, pageableSlot.captured.pageSize)
        assertEquals(0, result.page)
        assertEquals(1, result.totalPages)
        assertEquals(1L, result.totalElements)
        assertEquals(false, result.hasNext)
        verify(exactly = 1) {
            kitchenRepository.findPopularKitchens(null, null, any())
        }
    }

    @Test
    fun `getPopularKitchens forwards trimmed category and search query and clamps size`() {
        val pageable = PageRequest.of(0, KitchenDiscoveryService.MAX_POPULAR_LIMIT)
        val pageableSlot = slot<Pageable>()
        val kitchenPage = PageImpl(listOf(sampleKitchen(name = "Sweet Bites Home", category = "SWEET_DESSERTS")), pageable, 1)
        every {
            kitchenRepository.findPopularKitchens("SWEET_DESSERTS", "kunafa", capture(pageableSlot))
        } returns kitchenPage

        val result = service.getPopularKitchens(
            category = " SWEET_DESSERTS ",
            query = " kunafa ",
            page = 0,
            size = 200
        )

        assertEquals(1, result.content.size)
        assertEquals("SWEET_DESSERTS", result.content.first().primaryCategory)
        assertEquals(KitchenDiscoveryService.MAX_POPULAR_LIMIT, pageableSlot.captured.pageSize)
        assertEquals(0, result.page)
        assertEquals(1, result.totalPages)
        assertEquals(1L, result.totalElements)
        assertEquals(false, result.hasNext)
    }

    @Test
    fun `getPopularKitchens returns paginated response with hasNext`() {
        val pageable = PageRequest.of(0, 10)
        val pageableSlot = slot<Pageable>()
        val kitchens = (1..15).map { sampleKitchen(id = it.toLong()) }
        val kitchenPage = PageImpl(kitchens.take(10), pageable, 100)
        every {
            kitchenRepository.findPopularKitchens(null, null, capture(pageableSlot))
        } returns kitchenPage

        val result = service.getPopularKitchens(page = 0, size = 10)

        assertEquals(10, result.content.size)
        assertEquals(0, result.page)
        assertEquals(10, result.size)
        assertEquals(100L, result.totalElements)
        assertEquals(10, result.totalPages)
        assertEquals(true, result.hasNext)
    }

    @Test
    fun `getPopularKitchens clamps page to 0 if negative`() {
        val pageable = PageRequest.of(0, 10)
        val pageableSlot = slot<Pageable>()
        val kitchenPage = PageImpl(listOf(sampleKitchen()), pageable, 1)
        every {
            kitchenRepository.findPopularKitchens(null, null, capture(pageableSlot))
        } returns kitchenPage

        val result = service.getPopularKitchens(page = -5, size = 10)

        assertEquals(0, pageableSlot.captured.pageNumber)
        assertEquals(0, result.page)
    }
}
