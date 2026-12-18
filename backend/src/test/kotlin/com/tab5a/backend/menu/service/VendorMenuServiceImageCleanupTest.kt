package com.tab5a.backend.menu.service

import com.tab5a.backend.image.model.ProcessedImage
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ValidatedImage
import org.mockito.ArgumentMatchers.anyLong
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.UploadedImageKeys
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.math.BigDecimal
import java.util.Optional
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository

class VendorMenuServiceImageCleanupTest {

    private val menuItemRepository: MenuItemRepository = mock(MenuItemRepository::class.java)
    private val menuCategoryRepository: MenuCategoryRepository = mock(MenuCategoryRepository::class.java)
    private val menuItemOptionGroupRepository: MenuItemOptionGroupRepository = mock(MenuItemOptionGroupRepository::class.java)
    private val menuItemOptionRepository: MenuItemOptionRepository = mock(MenuItemOptionRepository::class.java)
    private val imageStorageService: ImageStorageService = mock(ImageStorageService::class.java)
    private val imageProcessingService: ImageProcessingService = mock(ImageProcessingService::class.java)
    private val vendorApplicationRepository: VendorApplicationRepository = mock(VendorApplicationRepository::class.java)
    private val dailyBatchService: DailyBatchService = mock(DailyBatchService::class.java)
    private val vendorMenuService = VendorMenuService(
        menuItemRepository = menuItemRepository,
        menuCategoryRepository = menuCategoryRepository,
        menuItemOptionGroupRepository = menuItemOptionGroupRepository,
        menuItemOptionRepository = menuItemOptionRepository,
        vendorApplicationRepository = vendorApplicationRepository,
        imageStorageService = imageStorageService,
        imageProcessingService = imageProcessingService,
        dailyBatchService = dailyBatchService
    )

    @BeforeEach
    fun setUp() {
        // update / delete load the dish with a row lock; answer it like the plain lookup each test stubs
        `when`(menuItemRepository.findActiveByIdForUpdate(anyLong())).thenAnswer {
            menuItemRepository.findByIdAndDeletedAtIsNull(it.getArgument(0))
        }
        TransactionSynchronizationManager.initSynchronization()
        `when`(vendorApplicationRepository.existsByUserIdAndStatus(1L, VendorApplicationStatus.APPROVED))
            .thenReturn(true)
    }

    @AfterEach
    fun tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization()
        }
    }

    private fun sampleItem(
        imageKey: String? = "menu-items/1/old_display.jpg",
        thumbnailKey: String? = "menu-items/1/old_thumb.jpg"
    ) = MenuItem(
        vendorId = 1L,
        name = "Koshary",
        description = "Classic",
        price = BigDecimal("50.00"),
        category = "Single Portions",
        imageKey = imageKey,
        thumbnailKey = thumbnailKey
    )

    @Test
    fun `uploadMenuItemImage deletes old display and thumbnail keys after DB commit`() {
        val item = sampleItem()
        val validatedImage = mock(ValidatedImage::class.java)
        val processed = ProcessedImage(byteArrayOf(1, 2), byteArrayOf(1), "image/jpeg")
        val newKeys = UploadedImageKeys("menu-items/1/new_display.jpg", "menu-items/1/new_thumb.jpg")

        `when`(validatedImage.bytes).thenReturn(byteArrayOf(1, 2, 3))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))
        `when`(imageProcessingService.processImage(validatedImage.bytes)).thenReturn(processed)
        `when`(imageStorageService.upload(1L, processed)).thenReturn(newKeys)
        `when`(menuItemRepository.save(item)).thenReturn(item)
        `when`(imageStorageService.resolveUrl(newKeys.imageKey)).thenReturn("http://cdn/new_display.jpg")
        `when`(imageStorageService.resolveUrl(newKeys.thumbnailKey)).thenReturn("http://cdn/new_thumb.jpg")

        vendorMenuService.uploadMenuItemImage(1L, 10L, validatedImage)


        verify(imageStorageService, never()).deleteImagesSafely("menu-items/1/old_display.jpg", "menu-items/1/old_thumb.jpg")


        TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }

        verify(imageStorageService).deleteImagesSafely("menu-items/1/old_display.jpg", "menu-items/1/old_thumb.jpg")
    }

    @Test
    fun `uploadMenuItemImage keeps old keys intact when DB save fails and rolls back`() {
        val item = sampleItem()
        val validatedImage = mock(ValidatedImage::class.java)
        val processed = ProcessedImage(byteArrayOf(1, 2), byteArrayOf(1), "image/jpeg")
        val newKeys = UploadedImageKeys("menu-items/1/new_display.jpg", "menu-items/1/new_thumb.jpg")

        `when`(validatedImage.bytes).thenReturn(byteArrayOf(1, 2, 3))
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))
        `when`(imageProcessingService.processImage(validatedImage.bytes)).thenReturn(processed)
        `when`(imageStorageService.upload(1L, processed)).thenReturn(newKeys)
        `when`(menuItemRepository.save(item)).thenThrow(RuntimeException("DB commit failed"))

        assertThrows(RuntimeException::class.java) {
            vendorMenuService.uploadMenuItemImage(1L, 10L, validatedImage)
        }

        verify(imageStorageService, never()).deleteImagesSafely("menu-items/1/old_display.jpg", "menu-items/1/old_thumb.jpg")
    }

    @Test
    fun `deleteMenuItem clears image keys and deletes old objects from S3 after DB commit`() {
        val item = sampleItem()
        `when`(menuItemRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(item))
        `when`(menuItemRepository.save(item)).thenReturn(item)

        vendorMenuService.deleteMenuItem(1L, 10L)

        assertNull(item.imageKey)
        assertNull(item.thumbnailKey)
        verify(imageStorageService, never()).deleteImagesSafely("menu-items/1/old_display.jpg", "menu-items/1/old_thumb.jpg")

        TransactionSynchronizationManager.getSynchronizations().forEach { it.afterCommit() }

        verify(imageStorageService).deleteImagesSafely("menu-items/1/old_display.jpg", "menu-items/1/old_thumb.jpg")
    }
}