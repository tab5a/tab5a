package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.UpdateVendorKitchenSettingsRequest
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.PaymentMethod
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.image.model.ProcessedImage
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.image.service.InvalidImageException
import com.tab5a.backend.image.service.ValidatedImage
import com.tab5a.backend.menu.service.DailyBatchService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.LocalTime

// kit-06 (TAB-286): unit tests for vendor kitchen profile, location, delivery, opening hours, and photo
class VendorKitchenSettingsServiceTest {

    private val kitchenRepository: KitchenRepository = mock(KitchenRepository::class.java)
    private val dailyBatchService: DailyBatchService = mock(DailyBatchService::class.java)
    private val imageValidationService: ImageValidationService = mock(ImageValidationService::class.java)
    private val imageProcessingService: ImageProcessingService = mock(ImageProcessingService::class.java)
    private val imageStorageService: ImageStorageService = mock(ImageStorageService::class.java).also { storage ->
        `when`(storage.resolveUrl(any())).thenAnswer { it.getArgument<String?>(0) }
    }
    private val service = VendorKitchenSettingsService(
        kitchenRepository,
        dailyBatchService,
        imageValidationService,
        imageProcessingService,
        imageStorageService
    )

    private fun sampleKitchen(ownerUserId: Long = 5L) = Kitchen(
        id = 10L,
        ownerUserId = ownerUserId,
        name = "Mama's Kitchen",
        phoneNumber = "01012345678",
        neighborhoodArea = "Sidi Gaber",
        primaryCategory = "SAVORY_HOME_FEASTS"
    )

    private fun validRequest() = UpdateVendorKitchenSettingsRequest(
        name = "Nadia's Home Kitchen",
        bio = "Fresh Alexandrian trays",
        phoneNumber = "01198765432",
        neighborhoodArea = "Smouha",
        imageUrl = "https://cdn.tab5a.com/kitchen.jpg",
        latitude = BigDecimal("31.215600"),
        longitude = BigDecimal("29.955300"),
        baseDeliveryFee = BigDecimal("20.00"),
        deliveryFeePerKm = BigDecimal("6.50"),
        maxDeliveryKm = BigDecimal("15.00"),
        prepTimeMinutes = 45,
        opensAt = LocalTime.of(18, 0),
        closesAt = LocalTime.of(2, 0)
    )

    @Test
    fun `getSettings returns kitchen settings for owner`() {
        val kitchen = sampleKitchen()
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)

        val result = service.getSettings(5L)

        assertEquals(10L, result.id)
        assertEquals("Mama's Kitchen", result.name)
        assertEquals("Sidi Gaber", result.neighborhoodArea)
        assertEquals(BigDecimal("15.00"), result.baseDeliveryFee)
    }

    @Test
    fun `getSettings throws 404 when vendor has no kitchen`() {
        `when`(kitchenRepository.findByOwnerUserId(99L)).thenReturn(null)

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.getSettings(99L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `updateSettings saves valid profile, location, delivery fees, and after-midnight hours`() {
        val kitchen = sampleKitchen()
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        val result = service.updateSettings(5L, validRequest())

        assertEquals("Nadia's Home Kitchen", result.name)
        assertEquals("Fresh Alexandrian trays", result.bio)
        assertEquals("01198765432", result.phoneNumber)
        assertEquals("Smouha", result.neighborhoodArea)
        assertEquals(BigDecimal("31.215600"), result.latitude)
        assertEquals(BigDecimal("29.955300"), result.longitude)
        assertEquals(BigDecimal("20.00"), result.baseDeliveryFee)
        assertEquals(BigDecimal("6.50"), result.deliveryFeePerKm)
        assertEquals(BigDecimal("15.00"), result.maxDeliveryKm)
        assertEquals(45, result.prepTimeMinutes)
        assertEquals(LocalTime.of(18, 0), result.opensAt)
        assertEquals(LocalTime.of(2, 0), result.closesAt)
    }

    @Test
    fun `updateSettings allows clearing opening hours to null`() {
        val kitchen = sampleKitchen().apply {
            opensAt = LocalTime.of(10, 0)
            closesAt = LocalTime.of(22, 0)
        }
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        val result = service.updateSettings(5L, validRequest().copy(opensAt = null, closesAt = null))

        assertNull(result.opensAt)
        assertNull(result.closesAt)
    }

    @Test
    fun `updateSettings rejects blank kitchen name`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(name = "   "))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects non-Egyptian phone number`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(phoneNumber = "12345"))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects negative delivery fees`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(deliveryFeePerKm = BigDecimal("-1.00")))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects maxDeliveryKm outside 1 to 50`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(maxDeliveryKm = BigDecimal("55.00")))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects prepTimeMinutes outside 5 to 180`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(prepTimeMinutes = 200))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects invalid latitude or longitude`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(latitude = BigDecimal("95.00")))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings rejects setting only one of opensAt or closesAt`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(opensAt = LocalTime.of(9, 0), closesAt = null))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `updateSettings saves accepted payment methods`() {
        val kitchen = sampleKitchen()
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        val methods = setOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.VODAFONE_CASH)
        val result = service.updateSettings(5L, validRequest().copy(acceptedPaymentMethods = methods))

        assertEquals(methods, result.acceptedPaymentMethods)
    }

    @Test
    fun `updateSettings rejects empty acceptedPaymentMethods`() {
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(sampleKitchen())

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.updateSettings(5L, validRequest().copy(acceptedPaymentMethods = emptySet()))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `uploadPhoto stores key and deletes previous managed key only after commit`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "kitchen-images/5/old.jpg"
        }
        val file = MockMultipartFile("file", "kitchen.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        val validated = ValidatedImage(bytes = byteArrayOf(1, 2, 3), contentType = "image/jpeg", width = 1200, height = 800)
        val processed = ProcessedImage(displayBytes = byteArrayOf(4, 5), thumbnailBytes = byteArrayOf(6))

        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(imageValidationService.validate(file)).thenReturn(validated)
        `when`(imageProcessingService.processImage(validated.bytes)).thenReturn(processed)
        `when`(imageStorageService.uploadKitchenImage(5L, processed)).thenReturn("kitchen-images/5/new.jpg")
        `when`(imageStorageService.resolveUrl("kitchen-images/5/new.jpg")).thenReturn("https://cdn.tab5a.com/kitchen-images/5/new.jpg")
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        TransactionSynchronizationManager.initSynchronization()
        try {
            val result = service.uploadPhoto(5L, file)

            assertEquals("kitchen-images/5/new.jpg", kitchen.imageUrl)
            assertEquals("https://cdn.tab5a.com/kitchen-images/5/new.jpg", result.imageUrl)
            verify(imageStorageService, never()).deleteImagesSafely(anyString())

            TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }
            TransactionSynchronizationManager.getSynchronizations().forEach {
                it.afterCompletion(TransactionSynchronization.STATUS_COMMITTED)
            }

            verify(imageStorageService).deleteImagesSafely("kitchen-images/5/old.jpg")
            verify(imageStorageService, never()).deleteImagesSafely("kitchen-images/5/new.jpg")
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun `uploadPhoto deletes newly uploaded key on rollback and keeps old key`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "kitchen-images/5/old.jpg"
        }
        val file = MockMultipartFile("file", "kitchen.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        val validated = ValidatedImage(bytes = byteArrayOf(1, 2, 3), contentType = "image/jpeg", width = 1200, height = 800)
        val processed = ProcessedImage(displayBytes = byteArrayOf(4, 5), thumbnailBytes = byteArrayOf(6))

        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(imageValidationService.validate(file)).thenReturn(validated)
        `when`(imageProcessingService.processImage(validated.bytes)).thenReturn(processed)
        `when`(imageStorageService.uploadKitchenImage(5L, processed)).thenReturn("kitchen-images/5/new.jpg")
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        TransactionSynchronizationManager.initSynchronization()
        try {
            service.uploadPhoto(5L, file)
            TransactionSynchronizationManager.getSynchronizations().forEach {
                it.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK)
            }

            verify(imageStorageService).deleteImagesSafely("kitchen-images/5/new.jpg")
            verify(imageStorageService, never()).deleteImagesSafely("kitchen-images/5/old.jpg")
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun `uploadPhoto does not delete external image URLs when replacing`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "https://external.example/banner.jpg"
        }
        val file = MockMultipartFile("file", "kitchen.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        val validated = ValidatedImage(bytes = byteArrayOf(1, 2, 3), contentType = "image/jpeg", width = 800, height = 600)
        val processed = ProcessedImage(displayBytes = byteArrayOf(4, 5), thumbnailBytes = byteArrayOf(6))

        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(imageValidationService.validate(file)).thenReturn(validated)
        `when`(imageProcessingService.processImage(validated.bytes)).thenReturn(processed)
        `when`(imageStorageService.uploadKitchenImage(5L, processed)).thenReturn("kitchen-images/5/new.jpg")
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        service.uploadPhoto(5L, file)

        verify(imageStorageService, never()).deleteImagesSafely("https://external.example/banner.jpg")
    }

    @Test
    fun `uploadPhoto rejects invalid image without uploading`() {
        val kitchen = sampleKitchen(ownerUserId = 5L)
        val file = MockMultipartFile("file", "bad.txt", "text/plain", byteArrayOf(0))

        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(imageValidationService.validate(file)).thenThrow(InvalidImageException("Only JPEG and PNG images are allowed"))

        assertThrows(InvalidImageException::class.java) {
            service.uploadPhoto(5L, file)
        }
        verifyNoInteractions(imageProcessingService)
        verify(imageStorageService, never()).uploadKitchenImage(anyLong(), any(ProcessedImage::class.java) ?: ProcessedImage(byteArrayOf(), byteArrayOf()))
    }

    @Test
    fun `uploadPhoto returns 404 when vendor has no kitchen`() {
        val file = MockMultipartFile("file", "kitchen.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        `when`(kitchenRepository.findByOwnerUserId(99L)).thenReturn(null)

        val ex = assertThrows(ResponseStatusException::class.java) {
            service.uploadPhoto(99L, file)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    @Test
    fun `removePhoto clears managed key and deletes it after commit`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "kitchen-images/5/current.jpg"
        }
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        TransactionSynchronizationManager.initSynchronization()
        try {
            val result = service.removePhoto(5L)

            assertNull(kitchen.imageUrl)
            assertNull(result.imageUrl)
            verify(imageStorageService, never()).deleteImagesSafely(anyString())

            TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }
            verify(imageStorageService).deleteImagesSafely("kitchen-images/5/current.jpg")
        } finally {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    @Test
    fun `removePhoto clears external URL without deleting from storage`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "https://external.example/banner.jpg"
        }
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        val result = service.removePhoto(5L)

        assertNull(result.imageUrl)
        verify(imageStorageService, never()).deleteImagesSafely("https://external.example/banner.jpg")
    }

    @Test
    fun `updateSettings preserves managed key when client echoes resolved URL`() {
        val kitchen = sampleKitchen(ownerUserId = 5L).apply {
            imageUrl = "kitchen-images/5/current.jpg"
        }
        `when`(kitchenRepository.findByOwnerUserId(5L)).thenReturn(kitchen)
        `when`(imageStorageService.resolveUrl("kitchen-images/5/current.jpg"))
            .thenReturn("http://10.0.2.2:9000/tab5a/kitchen-images/5/current.jpg")
        `when`(kitchenRepository.save(any(Kitchen::class.java))).thenAnswer { it.getArgument<Kitchen>(0) }

        val result = service.updateSettings(
            5L,
            validRequest().copy(imageUrl = "http://10.0.2.2:9000/tab5a/kitchen-images/5/current.jpg")
        )

        assertEquals("kitchen-images/5/current.jpg", kitchen.imageUrl)
        assertEquals("http://10.0.2.2:9000/tab5a/kitchen-images/5/current.jpg", result.imageUrl)
        verify(imageStorageService, never()).deleteImagesSafely(anyString())
    }
}
