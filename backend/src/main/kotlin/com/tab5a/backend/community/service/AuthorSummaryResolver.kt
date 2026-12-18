package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.AuthorSummaryDto
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.springframework.stereotype.Service

@Service
class AuthorSummaryResolver(
    private val userRepository: UserRepository,
    private val kitchenRepository: KitchenRepository,
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val imageStorageService: ImageStorageService
) {

    fun resolveOwnedKitchen(user: User): OwnedKitchenSummaryDto? {
        return resolveOwnedKitchens(listOf(user))[user.id]
    }

    fun resolveOne(user: User): AuthorSummaryDto {
        val kitchen = resolveOwnedKitchen(user)
        return toAuthorSummary(user, kitchen)
    }

    fun resolveAll(userIds: Collection<Long>): Map<Long, AuthorSummaryDto> {
        val distinctIds = userIds.distinct()
        if (distinctIds.isEmpty()) return emptyMap()

        val users = userRepository.findAllById(distinctIds).toList()
        if (users.isEmpty()) return emptyMap()

        val kitchensByOwner = resolveOwnedKitchens(users)
        return users.associate { user -> user.id to toAuthorSummary(user, kitchensByOwner[user.id]) }
    }

    private fun resolveOwnedKitchens(users: List<User>): Map<Long, OwnedKitchenSummaryDto> {
        val userIds = users.map { it.id }.distinct()
        if (userIds.isEmpty()) return emptyMap()

        val allKitchens = kitchenRepository.findAllByOwnerUserIdIn(userIds)
        val ownersWithKitchenRow = allKitchens.mapTo(HashSet()) { it.ownerUserId }

        val activeKitchensByOwner = allKitchens
            .filter { it.isActive }
            .associate { kitchen ->
                kitchen.ownerUserId to OwnedKitchenSummaryDto(
                    id = kitchen.id,
                    name = kitchen.name,
                    neighborhoodArea = kitchen.neighborhoodArea.takeIf { it.isNotBlank() },
                    imageUrl = imageStorageService.resolveUrl(kitchen.imageUrl),
                    isActive = true
                )
            }

        val vendorIdsNeedingFallback = users
            .asSequence()
            .filter { it.role == Role.VENDOR && it.id !in ownersWithKitchenRow }
            .map { it.id }
            .distinct()
            .toList()

        if (vendorIdsNeedingFallback.isEmpty()) {
            return activeKitchensByOwner
        }

        val fallbackByOwner = LinkedHashMap<Long, OwnedKitchenSummaryDto>(activeKitchensByOwner)
        val approvedApps = vendorApplicationRepository.findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(
            vendorIdsNeedingFallback,
            VendorApplicationStatus.APPROVED
        )
        for (app in approvedApps) {
            if (app.userId !in fallbackByOwner) {
                fallbackByOwner[app.userId] = OwnedKitchenSummaryDto(
                    id = null,
                    name = app.kitchenName,
                    neighborhoodArea = app.neighborhoodArea.takeIf { it.isNotBlank() },
                    imageUrl = null,
                    isActive = false
                )
            }
        }
        return fallbackByOwner
    }

    private fun toAuthorSummary(user: User, ownedKitchen: OwnedKitchenSummaryDto?): AuthorSummaryDto =
        AuthorSummaryDto(
            id = user.id,
            name = user.name,
            handle = user.handle?.trim()?.takeIf { it.isNotEmpty() },
            role = user.role,
            profileImageUrl = imageStorageService.resolveUrl(user.profileImageKey),
            isVerified = user.isVerified,
            isPrivate = user.isPrivate,
            ownedKitchen = ownedKitchen
        )
}
