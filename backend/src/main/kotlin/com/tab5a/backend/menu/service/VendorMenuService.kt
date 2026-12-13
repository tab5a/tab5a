package com.tab5a.backend.menu.service

import com.tab5a.backend.menu.dto.CreateCategoryRequest
import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.MenuCategoryResponse
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.dto.UpdateAvailabilityRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.dto.UploadedImageUrls
import com.tab5a.backend.menu.model.MenuCategory
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.time.Instant
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager

@Service
class VendorMenuService(
    private val menuItemRepository: MenuItemRepository,
    private val menuCategoryRepository: MenuCategoryRepository,
    private val imageStorageService: ImageStorageService,
    private val imageProcessingService: ImageProcessingService,
    private val vendorApplicationRepository: VendorApplicationRepository
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf("Single Portions", "Trays & Feasts", "Desserts")
    }


    // menu-08: restrict menu management to approved vendors only
    private fun requireApprovedVendor(vendorId: Long) {
        if (!vendorApplicationRepository.existsByUserIdAndStatus(vendorId, VendorApplicationStatus.APPROVED)) {
            val latest = vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(vendorId)
            val message = when (latest?.status) {
                VendorApplicationStatus.PENDING -> "Your vendor application is pending approval"
                VendorApplicationStatus.REJECTED -> "Your vendor application was rejected"
                VendorApplicationStatus.WITHDRAWN -> "Your vendor application was withdrawn"
                else -> "Only approved vendors can manage menu items"
            }
            throw ResponseStatusException(HttpStatus.FORBIDDEN, message)
        }
    }

    @Transactional(readOnly = true)
    fun getVendorMenu(vendorId: Long): List<MenuItemResponse> {
        requireApprovedVendor(vendorId)
        return menuItemRepository
            .findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId)
            .map { toResponse(it) }
    }

    @Transactional
    fun createMenuItem(vendorId: Long, request: CreateMenuItemRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Dish name is required")
        }
        if (request.price <= BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero")
        }

        val trimmedCategory = request.category.trim()
        if (trimmedCategory.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required")
        }
        validateOffer(request.price, request.offerPrice, request.offerEndsAt)

        val item = MenuItem(
            vendorId = vendorId,
            name = trimmedName,
            description = request.description.trim(),
            price = request.price,
            offerPrice = request.offerPrice,
            offerEndsAt = request.offerEndsAt,
            category = trimmedCategory,
            maxQuantityPerOrder = request.maxQuantityPerOrder,
            isSoldOut = !request.isAvailable,
            isAvailable = request.isAvailable,
            allergens = request.allergens.toMutableSet()
        )

        return toResponse(menuItemRepository.save(item))
    }

    @Transactional
    fun updateMenuItem(vendorId: Long, itemId: Long, request: UpdateMenuItemRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findByIdAndDeletedAtIsNull(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }

        if (request.version != null && request.version != item.version) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Menu item was modified elsewhere, please reload")
        }

        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Dish name is required")
        }
        if (request.price <= BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero")
        }

        val trimmedCategory = request.category.trim()
        if (trimmedCategory.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required")
        }
        validateOffer(request.price, request.offerPrice, request.offerEndsAt)

        item.name = trimmedName
        item.description = request.description.trim()
        item.price = request.price
        item.offerPrice = request.offerPrice
        item.offerEndsAt = request.offerEndsAt
        item.category = trimmedCategory
        item.maxQuantityPerOrder = request.maxQuantityPerOrder
        item.isAvailable = request.isAvailable
        item.isSoldOut = !request.isAvailable
        item.allergens = request.allergens.toMutableSet()
        item.updatedAt = Instant.now()

        return toResponse(menuItemRepository.save(item))
    }

    // menu-11: validate optional dish offer price (< regular price, > 0) and future end time
    private fun validateOffer(price: BigDecimal, offerPrice: BigDecimal?, offerEndsAt: Instant?) {
        if (offerPrice == null) {
            if (offerEndsAt != null) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer end time requires an offer price")
            }
            return
        }
        if (offerPrice <= BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer price must be greater than zero")
        }
        if (offerPrice >= price) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer price must be lower than regular price")
        }
        if (offerEndsAt != null && !offerEndsAt.isAfter(Instant.now())) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer end time must be in the future")
        }
    }

    @Transactional
    fun deleteMenuItem(vendorId: Long, itemId: Long) {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findByIdAndDeletedAtIsNull(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }

        val oldImageKey = item.imageKey
        val oldThumbnailKey = item.thumbnailKey

        val now = Instant.now()
        item.deletedAt = now
        item.updatedAt = now
        item.imageKey = null
        item.thumbnailKey = null
        menuItemRepository.save(item)

        deleteImagesAfterCommit(oldImageKey, oldThumbnailKey)
    }

    @Transactional
    fun updateAvailability(vendorId: Long, itemId: Long, request: UpdateAvailabilityRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findByIdAndDeletedAtIsNull(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }

        item.isAvailable = request.isAvailable
        item.isSoldOut = !request.isAvailable
        item.updatedAt = Instant.now()

        return toResponse(menuItemRepository.save(item))
    }

    @Transactional(readOnly = true)
    fun getVendorCategories(vendorId: Long): List<String> {
        requireApprovedVendor(vendorId)
        val custom = menuCategoryRepository.findAllByVendorIdOrderByNameAsc(vendorId).map { it.name }
        return (DEFAULT_CATEGORIES + custom).distinct()
    }

    @Transactional
    fun createCategory(vendorId: Long, request: CreateCategoryRequest): MenuCategoryResponse {
        requireApprovedVendor(vendorId)
        val trimmedName = request.name.trim()
        if (trimmedName.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Category name is required")
        }
        if (menuCategoryRepository.existsByVendorIdAndNameIgnoreCase(vendorId, trimmedName)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Category already exists")
        }

        val itemsToUpdate = if (request.itemIds.isNotEmpty()) {
            val requestedItems = menuItemRepository.findAllById(request.itemIds)
            if (requestedItems.any { it.vendorId != vendorId }) {
                throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
            }
            requestedItems.filter { !it.isDeleted }
        } else {
            emptyList()
        }

        val saved = menuCategoryRepository.save(
            MenuCategory(
                vendorId = vendorId,
                name = trimmedName
            )
        )

        if (itemsToUpdate.isNotEmpty()) {
            val now = Instant.now()
            itemsToUpdate.forEach { item ->
                item.category = saved.name
                item.updatedAt = now
            }
            menuItemRepository.saveAll(itemsToUpdate)
        }

        return MenuCategoryResponse(id = saved.id, name = saved.name)
    }

    fun verifyItemOwnership(vendorId: Long, itemId: Long) {
        val item = menuItemRepository.findById(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        if (item.isDeleted) {
            throw ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found")
        }

        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }
    }

    @Transactional
    fun uploadMenuItemImage(
        vendorId: Long,
        itemId: Long,
        validatedImage: ValidatedImage
    ): UploadedImageUrls {
        val item = menuItemRepository.findByIdAndDeletedAtIsNull(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }

        val oldImageKey = item.imageKey
        val oldThumbnailKey = item.thumbnailKey

        val processed = imageProcessingService.processDishImage(validatedImage.bytes)
        val keys = imageStorageService.upload(vendorId, processed)

        item.imageKey = keys.imageKey
        item.thumbnailKey = keys.thumbnailKey
        item.updatedAt = Instant.now()
        menuItemRepository.save(item)

        deleteImagesAfterCommit(oldImageKey, oldThumbnailKey)

        val imageUrl = imageStorageService.resolveUrl(keys.imageKey)
            ?: throw ImageStorageException("Failed to resolve display image URL")
        val thumbnailUrl = imageStorageService.resolveUrl(keys.thumbnailKey)
            ?: throw ImageStorageException("Failed to resolve thumbnail image URL")

        return UploadedImageUrls(imageUrl = imageUrl, thumbnailUrl = thumbnailUrl)
    }

    private fun toResponse(item: MenuItem): MenuItemResponse {
        return MenuItemResponse.from(
            item = item,
            imageUrl = imageStorageService.resolveUrl(item.imageKey),
            thumbnailUrl = imageStorageService.resolveUrl(item.thumbnailKey)
        )
    }

    private fun deleteImagesAfterCommit(vararg keys: String?) {
        val nonBlankKeys = keys.filterNotNull().filter { it.isNotBlank() }.toTypedArray()
        if (nonBlankKeys.isEmpty()) return

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                object : TransactionSynchronization {
                    override fun afterCommit() {
                        imageStorageService.deleteImagesSafely(*nonBlankKeys)
                    }
                }
            )
        } else {
            imageStorageService.deleteImagesSafely(*nonBlankKeys)
        }
    }
}