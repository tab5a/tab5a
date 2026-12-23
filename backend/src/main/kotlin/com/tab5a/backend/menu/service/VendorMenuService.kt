package com.tab5a.backend.menu.service

import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageStorageException
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.image.service.ValidatedImage
import com.tab5a.backend.menu.dto.CreateCategoryRequest
import com.tab5a.backend.menu.dto.CreateMenuItemRequest
import com.tab5a.backend.menu.dto.MenuCategoryResponse
import com.tab5a.backend.menu.dto.MenuItemResponse
import com.tab5a.backend.menu.dto.ReplaceMenuItemOptionsRequest
import com.tab5a.backend.menu.dto.UpdateAvailabilityRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemOfferRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemPriceRequest
import com.tab5a.backend.menu.dto.UpdateMenuItemRequest
import com.tab5a.backend.menu.dto.UploadedImageUrls
import com.tab5a.backend.menu.dto.VendorOptionDto
import com.tab5a.backend.menu.dto.VendorOptionGroupDto
import com.tab5a.backend.menu.model.DailyBatchSnapshot
import com.tab5a.backend.menu.model.MenuCategory
import com.tab5a.backend.menu.model.MenuItem
import com.tab5a.backend.menu.model.MenuItemOption
import com.tab5a.backend.menu.model.MenuItemOptionGroup
import com.tab5a.backend.menu.repository.MenuCategoryRepository
import com.tab5a.backend.menu.repository.MenuItemOptionGroupRepository
import com.tab5a.backend.menu.repository.MenuItemOptionRepository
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
    private val menuItemOptionGroupRepository: MenuItemOptionGroupRepository,
    private val menuItemOptionRepository: MenuItemOptionRepository,
    private val imageStorageService: ImageStorageService,
    private val imageProcessingService: ImageProcessingService,
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val dailyBatchService: DailyBatchService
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

    @Transactional
    fun getVendorMenu(vendorId: Long): List<MenuItemResponse> {
        requireApprovedVendor(vendorId)
        val items = menuItemRepository.findAllByVendorIdAndDeletedAtIsNullOrderByCreatedAtDesc(vendorId)
        val batches = dailyBatchService.getCurrentStates(items)
        return items.map { toResponse(it, batches[it.id]) }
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
        validateCostPrice(request.costPrice)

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
            costPrice = request.costPrice,
            offerPrice = request.offerPrice,
            offerEndsAt = request.offerEndsAt,
            category = trimmedCategory,
            maxQuantityPerOrder = request.maxQuantityPerOrder,
            dailyBatchLimit = request.dailyBatchLimit,
            isSoldOut = !request.isAvailable,
            isAvailable = request.isAvailable,
            allergens = request.allergens.toMutableSet()
        )

        val saved = menuItemRepository.save(item)
        return toResponse(saved, dailyBatchService.getCurrentStates(listOf(saved))[saved.id])
    }

    @Transactional
    fun updateMenuItem(vendorId: Long, itemId: Long, request: UpdateMenuItemRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findActiveByIdForUpdate(itemId)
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
        validateCostPrice(request.costPrice)

        val trimmedCategory = request.category.trim()
        if (trimmedCategory.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is required")
        }
        validateOffer(request.price, request.offerPrice, request.offerEndsAt)

        val now = Instant.now()
        val wasManuallyOrderable = item.isAvailable && !item.isSoldOut
        dailyBatchService.updateCurrentLimit(item, request.dailyBatchLimit, now)

        item.name = trimmedName
        item.description = request.description.trim()
        item.price = request.price
        item.costPrice = request.costPrice
        item.offerPrice = request.offerPrice
        item.offerEndsAt = request.offerEndsAt
        item.category = trimmedCategory
        item.maxQuantityPerOrder = request.maxQuantityPerOrder
        item.dailyBatchLimit = request.dailyBatchLimit
        item.isAvailable = request.isAvailable
        item.isSoldOut = !request.isAvailable
        item.allergens = request.allergens.toMutableSet()
        item.updatedAt = now

        val saved = menuItemRepository.save(item)
        if (!wasManuallyOrderable && saved.isAvailable && !saved.isSoldOut) {
            dailyBatchService.noteItemBecameAvailable(saved, now)
        }
        return toResponse(saved, dailyBatchService.getCurrentStates(listOf(saved), now)[saved.id])
    }

    private fun validateCostPrice(costPrice: BigDecimal?) {
        if (costPrice != null && costPrice < BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Cost price must be zero or greater")
        }
    }

    @Transactional
    fun updatePrice(vendorId: Long, itemId: Long, request: UpdateMenuItemPriceRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findActiveByIdForUpdate(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }
        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }
        if (request.version != null && request.version != item.version) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Menu item was modified elsewhere, please reload")
        }
        if (request.price <= BigDecimal.ZERO) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than zero")
        }
        val activeOffer = item.offerPrice
        if (activeOffer != null && activeOffer >= request.price) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Regular price must stay higher than the active offer price"
            )
        }
        item.price = request.price
        val now = Instant.now()
        item.updatedAt = now
        val saved = menuItemRepository.save(item)
        return toResponse(saved, dailyBatchService.getCurrentStates(listOf(saved), now)[saved.id])
    }

    @Transactional
    fun updateOffer(vendorId: Long, itemId: Long, request: UpdateMenuItemOfferRequest): MenuItemResponse {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findActiveByIdForUpdate(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }
        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }
        if (request.version != null && request.version != item.version) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Menu item was modified elsewhere, please reload")
        }
        validateOffer(item.price, request.offerPrice, request.offerEndsAt)
        item.offerPrice = request.offerPrice
        item.offerEndsAt = request.offerEndsAt
        val now = Instant.now()
        item.updatedAt = now
        val saved = menuItemRepository.save(item)
        return toResponse(saved, dailyBatchService.getCurrentStates(listOf(saved), now)[saved.id])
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
        val item = menuItemRepository.findActiveByIdForUpdate(itemId)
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

        val wasManuallyOrderable = item.isAvailable && !item.isSoldOut
        item.isAvailable = request.isAvailable
        item.isSoldOut = !request.isAvailable
        val now = Instant.now()
        item.updatedAt = now

        val saved = menuItemRepository.save(item)
        if (!wasManuallyOrderable && saved.isAvailable && !saved.isSoldOut) {
            dailyBatchService.noteItemBecameAvailable(saved, now)
        }
        return toResponse(saved, dailyBatchService.getCurrentStates(listOf(saved), now)[saved.id])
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

        val processed = imageProcessingService.processImage(validatedImage.bytes)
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

    // menu-12: read ordered option groups and choices for an owned menu item
    @Transactional(readOnly = true)
    fun getMenuItemOptions(vendorId: Long, itemId: Long): List<VendorOptionGroupDto> {
        requireOwnedItem(vendorId, itemId)
        val groups = menuItemOptionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(itemId))
        if (groups.isEmpty()) return emptyList()

        val optionsByGroup = menuItemOptionRepository
            .findAllByGroupIdInOrderBySortOrderAscIdAsc(groups.map { it.id })
            .groupBy { it.groupId }

        return groups.map { group ->
            VendorOptionGroupDto(
                id = group.id,
                name = group.name,
                isRequired = group.isRequired,
                minSelect = group.minSelect,
                maxSelect = group.maxSelect,
                options = optionsByGroup[group.id].orEmpty().map { option ->
                    VendorOptionDto(
                        id = option.id,
                        name = option.name,
                        extraPrice = option.extraPrice
                    )
                }
            )
        }
    }

    // menu-12: validate and replace all option groups and options for a menu item in display order
    @Transactional
    fun replaceMenuItemOptions(
        vendorId: Long,
        itemId: Long,
        request: ReplaceMenuItemOptionsRequest
    ): List<VendorOptionGroupDto> {
        requireOwnedItem(vendorId, itemId)
        validateOptionGroups(request.groups)

        val existingGroups = menuItemOptionGroupRepository.findAllByMenuItemIdInOrderBySortOrderAscIdAsc(listOf(itemId))
        if (existingGroups.isNotEmpty()) {
            menuItemOptionRepository.deleteAllByGroupIdIn(existingGroups.map { it.id })
            menuItemOptionGroupRepository.deleteAllByMenuItemId(itemId)
        }

        return request.groups.mapIndexed { groupIndex, groupDto ->
            val savedGroup = menuItemOptionGroupRepository.save(
                MenuItemOptionGroup(
                    menuItemId = itemId,
                    name = groupDto.name.trim(),
                    isRequired = groupDto.isRequired,
                    minSelect = groupDto.minSelect,
                    maxSelect = groupDto.maxSelect,
                    sortOrder = groupIndex
                )
            )
            val savedOptions = menuItemOptionRepository.saveAll(
                groupDto.options.mapIndexed { optionIndex, optionDto ->
                    MenuItemOption(
                        groupId = savedGroup.id,
                        name = optionDto.name.trim(),
                        extraPrice = optionDto.extraPrice,
                        sortOrder = optionIndex
                    )
                }
            )
            VendorOptionGroupDto(
                id = savedGroup.id,
                name = savedGroup.name,
                isRequired = savedGroup.isRequired,
                minSelect = savedGroup.minSelect,
                maxSelect = savedGroup.maxSelect,
                options = savedOptions.map { option ->
                    VendorOptionDto(
                        id = option.id,
                        name = option.name,
                        extraPrice = option.extraPrice
                    )
                }
            )
        }
    }

    private fun requireOwnedItem(vendorId: Long, itemId: Long): MenuItem {
        requireApprovedVendor(vendorId)
        val item = menuItemRepository.findByIdAndDeletedAtIsNull(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }
        if (item.vendorId != vendorId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this menu item")
        }
        return item
    }

    private fun validateOptionGroups(groups: List<VendorOptionGroupDto>) {
        groups.forEach { group ->
            val groupName = group.name.trim()
            if (groupName.isEmpty() || groupName.length > 60) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Option group name must be 1 to 60 characters")
            }
            if (group.options.isEmpty()) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Each option group must have at least one option")
            }
            if (group.minSelect < 0 || group.maxSelect < 1 || group.minSelect > group.maxSelect) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid min/max selection range")
            }
            if (group.isRequired && group.minSelect < 1) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Required option group must have minSelect of at least 1")
            }
            if (group.maxSelect > group.options.size) {
                throw ResponseStatusException(HttpStatus.BAD_REQUEST, "maxSelect cannot exceed the number of options")
            }
            group.options.forEach { option ->
                val optionName = option.name.trim()
                if (optionName.isEmpty() || optionName.length > 60) {
                    throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Option name must be 1 to 60 characters")
                }
                if (option.extraPrice < BigDecimal.ZERO) {
                    throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Option extra price cannot be negative")
                }
            }
        }
    }

    private fun toResponse(item: MenuItem, dailyBatch: DailyBatchSnapshot? = null): MenuItemResponse {
        return MenuItemResponse.from(
            item = item,
            imageUrl = imageStorageService.resolveUrl(item.imageKey),
            thumbnailUrl = imageStorageService.resolveUrl(item.thumbnailKey),
            dailyBatch = dailyBatch ?: dailyBatchService.getCurrentStates(listOf(item))[item.id]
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
