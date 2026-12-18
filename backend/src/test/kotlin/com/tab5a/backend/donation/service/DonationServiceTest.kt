package com.tab5a.backend.donation.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.discovery.service.DeliveryQuoteCalculator
import com.tab5a.backend.donation.dto.SaveDonationRequest
import com.tab5a.backend.donation.model.CharityPartner
import com.tab5a.backend.donation.model.DonationBatch
import com.tab5a.backend.donation.model.DonationHandoffMode
import com.tab5a.backend.donation.model.DonationRecipientType
import com.tab5a.backend.donation.model.DonationStatus
import com.tab5a.backend.donation.model.DonationUnit
import com.tab5a.backend.donation.repository.CharityPartnerRepository
import com.tab5a.backend.donation.repository.DonationBatchRepository
import com.tab5a.backend.image.model.ProcessedImage
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ValidatedImage
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.UploadedImageKeys
import com.tab5a.backend.menu.repository.MenuItemRepository
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.Optional

class DonationServiceTest {

    private val now = Instant.parse("2026-12-18T12:00:00Z") // 14:00 Cairo
    private lateinit var batchRepo: DonationBatchRepository
    private lateinit var partnerRepo: CharityPartnerRepository
    private lateinit var menuRepo: MenuItemRepository
    private lateinit var kitchenRepo: KitchenRepository
    private lateinit var processingService: ImageProcessingService
    private lateinit var storageService: ImageStorageService
    private lateinit var service: DonationService

    private val kitchen = Kitchen(
        id = 1L, ownerUserId = 10L, name = "Mama's Kitchen", phoneNumber = "01001234567",
        neighborhoodArea = "Sidi Gaber", primaryCategory = "Trays & Feasts",
        latitude = BigDecimal("31.219000"), longitude = BigDecimal("29.942500")
    )

    private val resala = CharityPartner(
        id = 100L, name = "Resala Charity", branchArea = "Sidi Gaber",
        latitude = BigDecimal("31.219400"), longitude = BigDecimal("29.942000")
    )

    private val foodBank = CharityPartner(
        id = 101L, name = "Egyptian Food Bank", branchArea = "Alexandria Hub",
        latitude = BigDecimal("31.200000"), longitude = BigDecimal("29.900000")
    )

    @BeforeEach
    fun setUp() {
        batchRepo = mockk()
        partnerRepo = mockk()
        menuRepo = mockk()
        kitchenRepo = mockk()
        processingService = mockk()
        storageService = mockk()

        every { kitchenRepo.findByOwnerUserId(10L) } returns kitchen
        every { partnerRepo.findAllByIsActiveTrueAndIsVerifiedTrueOrderByNameAsc() } returns listOf(foodBank, resala)
        every { storageService.resolveUrl(any()) } answers { firstArg<String?>()?.let { "https://cdn/$it" } }
        every { storageService.deleteImagesSafely(*anyVararg()) } just runs

        service = DonationService(
            batchRepo, partnerRepo, menuRepo, kitchenRepo,
            DeliveryQuoteCalculator(), processingService, storageService,
            Clock.fixed(now, ZoneOffset.UTC)
        )
    }

    private fun validRequest(
        startOffset: Duration = Duration.ofMinutes(30),
        endOffset: Duration = Duration.ofMinutes(90),
        safetyConfirmed: Boolean = true,
        quantity: Int = 6,
        unit: DonationUnit = DonationUnit.PORTIONS,
        menuDishId: Long? = null,
        recipientType: DonationRecipientType = DonationRecipientType.NEAREST_CHARITY,
        partnerId: Long? = null
    ) = SaveDonationRequest(
        menuDishId = menuDishId,
        title = "Molokhia & Rice",
        quantity = quantity,
        unit = unit,
        notes = "Warm & sealed",
        tags = setOf("Halal", "Cooked Today", "halal"),
        recipientType = recipientType,
        partnerId = partnerId,
        pickupStart = now.plus(startOffset),
        pickupEnd = now.plus(endOffset),
        handoffMode = DonationHandoffMode.PICKUP,
        safetyConfirmed = safetyConfirmed
    )

    @Test
    fun `createDonation selects nearest charity and sets AWAITING_PICKUP for imminent window`() {
        val savedSlot = slot<DonationBatch>()
        every { batchRepo.save(capture(savedSlot)) } answers { savedSlot.captured }

        val result = service.createDonation(10L, validRequest())

        assertEquals(DonationStatus.AWAITING_PICKUP, result.status)
        assertEquals(resala.id, result.partnerId)
        assertEquals("Resala Charity – Sidi Gaber", result.recipientName)
        assertEquals(listOf("Cooked Today", "Halal"), result.tags)
    }

    @Test
    fun `createDonation sets SCHEDULED when pickup is more than 2 hours away`() {
        val savedSlot = slot<DonationBatch>()
        every { batchRepo.save(capture(savedSlot)) } answers { savedSlot.captured }

        val result = service.createDonation(10L, validRequest(Duration.ofHours(4), Duration.ofHours(5)))

        assertEquals(DonationStatus.SCHEDULED, result.status)
    }

    @Test
    fun `createDonation rejects unconfirmed food safety, past window, and invalid range`() {
        val exSafety = assertThrows<ResponseStatusException> {
            service.createDonation(10L, validRequest(safetyConfirmed = false))
        }
        assertEquals(HttpStatus.BAD_REQUEST, exSafety.statusCode)

        val exRange = assertThrows<ResponseStatusException> {
            service.createDonation(10L, validRequest(Duration.ofHours(2), Duration.ofHours(2)))
        }
        assertEquals(HttpStatus.BAD_REQUEST, exRange.statusCode)

        val exPast = assertThrows<ResponseStatusException> {
            service.createDonation(10L, validRequest(Duration.ofHours(-2), Duration.ofHours(-1)))
        }
        assertEquals(HttpStatus.BAD_REQUEST, exPast.statusCode)

        val exQty = assertThrows<ResponseStatusException> {
            service.createDonation(10L, validRequest(quantity = 0))
        }
        assertEquals(HttpStatus.BAD_REQUEST, exQty.statusCode)
    }

    @Test
    fun `createDonation rejects another vendor's menu dish with 403`() {
        every { menuRepo.findByIdAndDeletedAtIsNull(55L) } returns Optional.of(
            MenuItem(id = 55L, vendorId = 99L, name = "Other", price = BigDecimal("100.00"))
        )

        val ex = assertThrows<ResponseStatusException> {
            service.createDonation(10L, validRequest(menuDishId = 55L))
        }
        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
    }

    @Test
    fun `markHandedOver and cancel enforce ownership and reject terminal states`() {
        every { batchRepo.findByIdAndVendorIdForUpdate(7L, 10L) } returns null
        assertEquals(HttpStatus.NOT_FOUND, assertThrows<ResponseStatusException> {
            service.markHandedOver(10L, 7L)
        }.statusCode)

        val completed = DonationBatch(
            id = 8L, vendorId = 10L, title = "Done", quantity = 2, unit = DonationUnit.TRAYS,
            recipientType = DonationRecipientType.LOCAL_NEIGHBORS,
            pickupStart = now, pickupEnd = now.plusSeconds(3600),
            handoffMode = DonationHandoffMode.DROP_OFF, safetyConfirmed = true,
            status = DonationStatus.COMPLETED, completedAt = now
        )
        every { batchRepo.findByIdAndVendorIdForUpdate(8L, 10L) } returns completed
        assertEquals(HttpStatus.CONFLICT, assertThrows<ResponseStatusException> {
            service.cancelDonation(10L, 8L)
        }.statusCode)
        assertEquals(HttpStatus.CONFLICT, assertThrows<ResponseStatusException> {
            service.updateDonation(10L, 8L, validRequest())
        }.statusCode)

        val active = DonationBatch(
            id = 9L, vendorId = 10L, title = "Active", quantity = 2, unit = DonationUnit.TRAYS,
            recipientType = DonationRecipientType.LOCAL_NEIGHBORS,
            pickupStart = now, pickupEnd = now.plusSeconds(3600),
            handoffMode = DonationHandoffMode.PICKUP, safetyConfirmed = true,
            status = DonationStatus.AWAITING_PICKUP
        )
        every { batchRepo.findByIdAndVendorIdForUpdate(9L, 10L) } returns active
        every { batchRepo.save(active) } returns active
        val handed = service.markHandedOver(10L, 9L)
        assertEquals(DonationStatus.COMPLETED, handed.status)
        assertNotNull(handed.completedAt)
    }

    @Test
    fun `getImpact converts trays and portions and rounds families up`() {
        val b1 = DonationBatch(
            id = 1L, vendorId = 10L, title = "Trays", quantity = 2, unit = DonationUnit.TRAYS, // 10 meals
            recipientType = DonationRecipientType.LOCAL_NEIGHBORS,
            pickupStart = now, pickupEnd = now.plusSeconds(3600),
            handoffMode = DonationHandoffMode.PICKUP, safetyConfirmed = true,
            status = DonationStatus.COMPLETED
        )
        val b2 = DonationBatch(
            id = 2L, vendorId = 10L, title = "Boxes", quantity = 3, unit = DonationUnit.BOXES, // 3 meals
            recipientType = DonationRecipientType.LOCAL_NEIGHBORS,
            pickupStart = now, pickupEnd = now.plusSeconds(3600),
            handoffMode = DonationHandoffMode.PICKUP, safetyConfirmed = true,
            status = DonationStatus.COMPLETED
        )
        every { batchRepo.findAllByVendorIdAndStatus(10L, DonationStatus.COMPLETED) } returns listOf(b1, b2)
        every { batchRepo.countActiveOverlappingDay(10L, DonationService.OPEN_STATUSES, any(), any()) } returns 2L

        val impact = service.getImpact(10L)
        assertEquals(13L, impact.mealsDonated)
        assertEquals(4L, impact.familiesFed) // ceil(13 / 4) = 4
        assertEquals(2L, impact.activeToday)
        assertEquals(2L, impact.completedBatches)
    }

    @Test
    fun `uploadPhoto never deletes shared menu-item photo keys`() {
        val batch = DonationBatch(
            id = 12L, vendorId = 10L, menuDishId = 3L, title = "Copied",
            photoKey = "menu-items/10/abc_display.jpg", thumbnailKey = "menu-items/10/abc_thumb.jpg",
            quantity = 4, unit = DonationUnit.PORTIONS,
            recipientType = DonationRecipientType.LOCAL_NEIGHBORS,
            pickupStart = now, pickupEnd = now.plusSeconds(3600),
            handoffMode = DonationHandoffMode.PICKUP, safetyConfirmed = true,
            status = DonationStatus.AWAITING_PICKUP
        )
        every { batchRepo.findByIdAndVendorIdForUpdate(12L, 10L) } returns batch
        every { processingService.processImage(any()) } returns ProcessedImage(byteArrayOf(1), byteArrayOf(2), "image/jpeg")
        every { storageService.uploadDonationImage(10L, any()) } returns UploadedImageKeys(
            "donations/10/new_display.jpg", "donations/10/new_thumb.jpg"
        )
        every { batchRepo.save(batch) } returns batch

        val urls = service.uploadPhoto(10L, 12L, ValidatedImage(byteArrayOf(1, 2), "image/jpeg", 500, 500))
        assertEquals("https://cdn/donations/10/new_display.jpg", urls.imageUrl)
        verify(exactly = 0) { storageService.deleteImagesSafely(*anyVararg()) }
    }

    @Test
    fun `listCharityPartners handles kitchen without coordinates gracefully`() {
        every { kitchenRepo.findByOwnerUserId(10L) } returns null
        val partners = service.listCharityPartners(10L)
        assertEquals(2, partners.size)
        assertNull(partners.first().distanceKm)
    }
}
