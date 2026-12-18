package com.tab5a.backend.menu.service

import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.menu.dto.AdminMenuItemPageResponse
import com.tab5a.backend.menu.dto.AdminMenuItemResponse
import com.tab5a.backend.menu.dto.AdminRemoveMenuItemRequest
import com.tab5a.backend.menu.repository.MenuItemRepository
import com.tab5a.backend.notification.service.AdminMenuItemRemovedEvent
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

@Service
class AdminMenuModerationService(
    private val menuItemRepository: MenuItemRepository,
    private val kitchenRepository: KitchenRepository,
    private val userRepository: UserRepository,
    private val imageStorageService: ImageStorageService,
    private val auditLogService: AuditLogService,
    private val eventPublisher: ApplicationEventPublisher
) {
    @Transactional(readOnly = true)
    fun listActiveMenuItems(search: String?, pageable: Pageable): AdminMenuItemPageResponse {
        val normalizedSearch = search?.trim()?.takeIf(String::isNotEmpty)
        val page = menuItemRepository.findActiveItemsForAdmin(normalizedSearch, pageable)
        val vendorIds = page.content.map { it.vendorId }.distinct()
        val kitchensByOwner = if (vendorIds.isEmpty()) {
            emptyMap()
        } else {
            kitchenRepository.findAllByOwnerUserIdIn(vendorIds).associateBy { it.ownerUserId }
        }
        val vendorsById = if (vendorIds.isEmpty()) {
            emptyMap()
        } else {
            userRepository.findAllById(vendorIds).associateBy { it.id }
        }

        return AdminMenuItemPageResponse(
            content = page.content.map { item ->
                AdminMenuItemResponse.from(
                    item = item,
                    kitchen = kitchensByOwner[item.vendorId],
                    vendor = vendorsById[item.vendorId],
                    imageUrl = imageStorageService.resolveUrl(item.imageKey)
                )
            },
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
            hasNext = page.hasNext()
        )
    }

    @Transactional
    fun removeMenuItem(itemId: Long, adminId: Long, request: AdminRemoveMenuItemRequest) {
        val reason = request.reason.trim()
        if (reason.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "A non-blank removal reason is required")
        }

        val item = menuItemRepository.findActiveByIdForUpdate(itemId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Menu item not found") }

        val removedAt = Instant.now()
        item.deletedAt = removedAt
        item.updatedAt = removedAt
        menuItemRepository.save(item)

        auditLogService.record(
            actorId = adminId,
            action = AuditAction.ADMIN_REMOVE_MENU_ITEM,
            targetMenuItemId = item.id,
            reason = reason,
            createdAt = removedAt
        )

        eventPublisher.publishEvent(
            AdminMenuItemRemovedEvent(
                vendorId = item.vendorId,
                menuItemId = item.id,
                menuItemName = item.name,
                reason = reason,
                removedAt = removedAt
            )
        )
    }
}
