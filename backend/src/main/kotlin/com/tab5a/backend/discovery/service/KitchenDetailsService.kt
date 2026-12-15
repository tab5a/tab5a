package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.KitchenAvailabilityResponse
import com.tab5a.backend.discovery.dto.KitchenDetailsResponse
import com.tab5a.backend.discovery.repository.KitchenRepository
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
    private val clock: Clock = Clock.systemUTC()
) {

    @Transactional(readOnly = true)
    fun getKitchenDetails(kitchenId: Long, customerLat: Double?, customerLng: Double?): KitchenDetailsResponse {
        if (customerLat != null && customerLat !in -90.0..90.0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "lat must be between -90 and 90")
        }
        if (customerLng != null && customerLng !in -180.0..180.0) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "lng must be between -180 and 180")
        }

        val kitchen = kitchenRepository.findByIdAndIsActiveTrue(kitchenId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Kitchen not found") }

        return KitchenDetailsResponse(
            id = kitchen.id,
            name = kitchen.name,
            phoneNumber = kitchen.phoneNumber,
            bio = kitchen.bio,
            imageUrl = kitchen.imageUrl,
            neighborhoodArea = kitchen.neighborhoodArea,
            primaryCategory = kitchen.primaryCategory,
            rating = kitchen.rating.toDouble(),
            ratingCount = kitchen.ratingCount,
            followerCount = kitchen.followerCount,
            dishCount = menuItemRepository.countByVendorIdAndDeletedAtIsNull(kitchen.ownerUserId),
            delivery = deliveryQuoteCalculator.quote(kitchen, customerLat, customerLng),
            availability = KitchenAvailabilityResponse.from(KitchenAvailability.evaluate(kitchen, clock.instant()))
        )
    }
}
