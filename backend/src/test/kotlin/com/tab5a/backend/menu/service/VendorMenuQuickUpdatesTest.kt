package com.tab5a.backend.menu.service

import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.menu.dto.UpdateMenuItemOfferRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemPriceRequest
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant
import java.util.Optional

class VendorMenuQuickUpdatesTest {

    private lateinit var itemRepo: MenuItemRepository
    private lateinit var appRepo: VendorApplicationRepository
    private lateinit var batchService: DailyBatchService
    private lateinit var service: VendorMenuService

    @BeforeEach
    fun setUp() {
        itemRepo = mockk()
        appRepo = mockk()
        batchService = mockk()
        val storage = mockk<ImageStorageService>()
        every { storage.resolveUrl(any()) } returns null
        every { appRepo.existsByUserIdAndStatus(10L, VendorApplicationStatus.APPROVED) } returns true
        every { batchService.getCurrentStates(any(), any()) } returns emptyMap()

        service = VendorMenuService(
            itemRepo,
            mockk<MenuCategoryRepository>(),
            mockk<MenuItemOptionGroupRepository>(),
            mockk<MenuItemOptionRepository>(),
            storage,
            mockk<ImageProcessingService>(),
            appRepo,
            batchService
        )
    }

    @Test
    fun `updatePrice enforces ownership, optimistic version, and active offer ceiling`() {
        val foreign = MenuItem(id = 1L, vendorId = 99L, name = "Dish", price = BigDecimal("100.00"))
        every { itemRepo.findActiveByIdForUpdate(1L) } returns Optional.of(foreign)
        assertEquals(HttpStatus.FORBIDDEN, assertThrows<ResponseStatusException> {
            service.updatePrice(10L, 1L, UpdateMenuItemPriceRequest(BigDecimal("120.00")))
        }.statusCode)

        val own = MenuItem(
            id = 2L, vendorId = 10L, name = "Dish", price = BigDecimal("200.00"),
            offerPrice = BigDecimal("150.00"), version = 3L
        )
        every { itemRepo.findActiveByIdForUpdate(2L) } returns Optional.of(own)
        assertEquals(HttpStatus.CONFLICT, assertThrows<ResponseStatusException> {
            service.updatePrice(10L, 2L, UpdateMenuItemPriceRequest(BigDecimal("210.00"), version = 1L))
        }.statusCode)

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows<ResponseStatusException> {
            service.updatePrice(10L, 2L, UpdateMenuItemPriceRequest(BigDecimal("140.00"), version = 3L))
        }.statusCode)

        every { itemRepo.save(own) } returns own
        val updated = service.updatePrice(10L, 2L, UpdateMenuItemPriceRequest(BigDecimal("220.00"), version = 3L))
        assertEquals(BigDecimal("220.00"), updated.price)
    }

    @Test
    fun `updateOffer sets and clears valid flash offers`() {
        val own = MenuItem(id = 3L, vendorId = 10L, name = "Dish", price = BigDecimal("200.00"), version = 0L)
        every { itemRepo.findActiveByIdForUpdate(3L) } returns Optional.of(own)
        every { itemRepo.save(own) } returns own

        val future = Instant.now().plusSeconds(3600)
        val setRes = service.updateOffer(10L, 3L, UpdateMenuItemOfferRequest(BigDecimal("160.00"), future, 0L))
        assertEquals(BigDecimal("160.00"), setRes.offerPrice)
        assertEquals(future, setRes.offerEndsAt)

        val clearRes = service.updateOffer(10L, 3L, UpdateMenuItemOfferRequest(null, null, 0L))
        assertNull(clearRes.offerPrice)
        assertNull(clearRes.offerEndsAt)
    }
}
