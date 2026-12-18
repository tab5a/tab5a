package com.tab5a.backend.community.service

import com.tab5a.backend.community.dto.CommunityKitchenSearchItem
import com.tab5a.backend.community.dto.CommunityKitchensPageResponse
import com.tab5a.backend.community.dto.CommunityUserSearchItem
import com.tab5a.backend.community.dto.CommunityUsersPageResponse
import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.image.service.ImageStorageService
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class CommunitySearchService(
    private val userRepository: UserRepository,
    private val kitchenRepository: KitchenRepository,
    private val authorSummaryResolver: AuthorSummaryResolver,
    private val userFollowRepository: UserFollowRepository,
    private val imageStorageService: ImageStorageService
) {

    @Transactional(readOnly = true)
    fun searchUsers(
        viewerUserId: Long?,
        query: String?,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): CommunityUsersPageResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val pattern = CommunityTextSanitizer.toLikePattern(query, MAX_QUERY_LENGTH)
            ?: return CommunityUsersPageResponse(emptyList(), safePage, safeSize, 0, 0, false)

        val usersPage = userRepository.searchCommunityUsers(pattern, PageRequest.of(safePage, safeSize))
        val users = usersPage.content
        if (users.isEmpty()) {
            return CommunityUsersPageResponse(emptyList(), usersPage.number, usersPage.size, 0, 0, false)
        }

        val summariesById = authorSummaryResolver.resolveAll(users.map { it.id })
        val followStatuses = resolveFollowStatuses(viewerUserId, users.map { it.id })

        val items = users.map { user ->
            val summary = summariesById[user.id]
            CommunityUserSearchItem(
                id = user.id,
                name = user.name,
                handle = user.handle?.trim()?.takeIf { it.isNotEmpty() },
                bio = user.bio?.trim()?.takeIf { it.isNotEmpty() },
                profileImageUrl = summary?.profileImageUrl ?: imageStorageService.resolveUrl(user.profileImageKey),
                isVerified = user.isVerified,
                isPrivate = user.isPrivate,
                ownedKitchen = summary?.ownedKitchen,
                followersCount = user.followersCount,
                isMe = viewerUserId != null && user.id == viewerUserId,
                followStatusByMe = followStatuses[user.id]
            )
        }

        return CommunityUsersPageResponse(
            content = items,
            page = usersPage.number,
            size = usersPage.size,
            totalElements = usersPage.totalElements,
            totalPages = usersPage.totalPages,
            hasNext = usersPage.hasNext()
        )
    }

    @Transactional(readOnly = true)
    fun searchKitchens(
        viewerUserId: Long?,
        query: String?,
        page: Int = 0,
        size: Int = DEFAULT_PAGE_SIZE
    ): CommunityKitchensPageResponse {
        val safePage = page.coerceAtLeast(0)
        val safeSize = size.coerceIn(1, MAX_PAGE_SIZE)
        val pattern = CommunityTextSanitizer.toLikePattern(query, MAX_QUERY_LENGTH)
            ?: return CommunityKitchensPageResponse(emptyList(), safePage, safeSize, 0, 0, false)

        val kitchensPage = kitchenRepository.searchCommunityKitchens(pattern, PageRequest.of(safePage, safeSize))
        val kitchens = kitchensPage.content
        if (kitchens.isEmpty()) {
            return CommunityKitchensPageResponse(emptyList(), kitchensPage.number, kitchensPage.size, 0, 0, false)
        }

        val ownerIds = kitchens.map { it.ownerUserId }.distinct()
        val ownersById = userRepository.findAllById(ownerIds).associateBy { it.id }
        val followStatuses = resolveFollowStatuses(viewerUserId, ownerIds)

        val items = kitchens.map { kitchen ->
            val owner = ownersById[kitchen.ownerUserId]
            CommunityKitchenSearchItem(
                id = kitchen.id,
                ownerUserId = kitchen.ownerUserId,
                name = kitchen.name,
                neighborhoodArea = kitchen.neighborhoodArea,
                primaryCategory = kitchen.primaryCategory,
                bio = kitchen.bio?.trim()?.takeIf { it.isNotEmpty() },
                imageUrl = imageStorageService.resolveUrl(kitchen.imageUrl),
                rating = kitchen.rating.toDouble(),
                ratingCount = kitchen.ratingCount,
                followerCount = kitchen.followerCount,
                isVerified = owner?.isVerified == true,
                isOwnKitchen = viewerUserId != null && kitchen.ownerUserId == viewerUserId,
                followStatusByMe = followStatuses[kitchen.ownerUserId]
            )
        }

        return CommunityKitchensPageResponse(
            content = items,
            page = kitchensPage.number,
            size = kitchensPage.size,
            totalElements = kitchensPage.totalElements,
            totalPages = kitchensPage.totalPages,
            hasNext = kitchensPage.hasNext()
        )
    }

    private fun resolveFollowStatuses(viewerUserId: Long?, targetIds: List<Long>): Map<Long, String> {
        if (viewerUserId == null) return emptyMap()
        val nonSelf = targetIds.filter { it != viewerUserId }.distinct()
        if (nonSelf.isEmpty()) return emptyMap()
        return userFollowRepository.findAllByFollowerIdAndFollowingIdIn(viewerUserId, nonSelf)
            .mapNotNull { follow ->
                follow.status
                    .takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                    ?.let { follow.followingId to it.name }
            }
            .toMap()
    }

    companion object {
        private const val DEFAULT_PAGE_SIZE = 15
        private const val MAX_PAGE_SIZE = 50
        private const val MAX_QUERY_LENGTH = 100
    }
}
