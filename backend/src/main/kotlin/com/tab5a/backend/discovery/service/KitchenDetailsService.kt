package com.tab5a.backend.discovery.service

import com.tab5a.backend.community.model.FollowStatus
import com.tab5a.backend.community.repository.UserFollowRepository
import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.dto.KitchenDetailsResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.image.service.ImageStorageService
import com.tab5a.backend.menu.repository.MenuItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock

@Service
class KitchenDetailsService(
    private val kitchenRepository: KitchenRepository,
    private val menuItemRepository: MenuItemRepository,
    private val deliveryQuoteCalculator: DeliveryQuoteCalculator,
    // availability depends on "now"; tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC(),
    private val imageStorageService: ImageStorageService? = null,
    private val userFollowRepository: UserFollowRepository? = null
) {

    @Transactional(readOnly = true)
    fun getKitchenDetails(
        kitchenId: Long,
        customerLat: Double?,
        customerLng: Double?,
        viewerUserId: Long? = null
    ): KitchenDetailsResponse {
        if (customerLat != null && customerLat !in -90.0..90.0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "lat must be between -90 and 90")
        }
        if (customerLng != null && customerLng !in -180.0..180.0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "lng must be between -180 and 180")
        }

        val kitchen = kitchenRepository.findByIdAndIsActiveTrue(kitchenId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found") }

        val followStatusByMe = if (viewerUserId != null && viewerUserId != kitchen.ownerUserId) {
            userFollowRepository?.findByFollowerIdAndFollowingId(viewerUserId, kitchen.ownerUserId)
                ?.status
                ?.takeIf { it == FollowStatus.ACCEPTED || it == FollowStatus.PENDING }
                ?.name
        } else {
            null
        }

        return KitchenDetailsResponse(
            id = kitchen.id,
            name = kitchen.name,
            phoneNumber = kitchen.phoneNumber,
            bio = kitchen.bio,
            imageUrl = imageStorageService?.resolveUrl(kitchen.imageUrl) ?: kitchen.imageUrl,
            neighborhoodArea = kitchen.neighborhoodArea,
            primaryCategory = kitchen.primaryCategory,
            rating = kitchen.rating.toDouble(),
            ratingCount = kitchen.ratingCount,
            followerCount = kitchen.followerCount,
            dishCount = menuItemRepository.countByVendorIdAndDeletedAtIsNull(kitchen.ownerUserId),
            delivery = deliveryQuoteCalculator.quote(kitchen, customerLat, customerLng),
            availability = KitchenAvailabilityResponse.from(KitchenAvailability.evaluate(kitchen, clock.instant())),
            ownerUserId = kitchen.ownerUserId,
            followStatusByMe = followStatusByMe
        )
    }
}
