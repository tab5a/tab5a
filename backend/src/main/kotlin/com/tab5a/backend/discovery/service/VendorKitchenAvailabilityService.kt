package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.dto.UpdateKitchenAvailabilityRequest
import com.tab5a.backend.discovery.dto.VendorKitchenAvailabilityResponse
import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.menu.service.DailyBatchService
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Clock
import java.time.Duration

/** ORD-01 (TAB-297): the signed-in vendor reads and sets their kitchen's Open / Busy / Closed. */
@Service
class VendorKitchenAvailabilityService(
    private val kitchenRepository: KitchenRepository,
    private val dailyBatchService: DailyBatchService,
    // tests pass a fixed clock
    private val clock: Clock = Clock.systemUTC()
) {

    @Transactional(readOnly = true)
    fun getAvailability(vendorUserId: Long): VendorKitchenAvailabilityResponse =
        toResponse(findOwnKitchen(vendorUserId))

    @Transactional
    fun updateAvailability(vendorUserId: Long, request: UpdateKitchenAvailabilityRequest): VendorKitchenAvailabilityResponse {
        val status = request.status
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "status is required (OPEN, BUSY or CLOSED)")
        val busyMinutes = request.busyMinutes
        if (status == KitchenAvailabilityStatus.BUSY && busyMinutes !in ALLOWED_BUSY_MINUTES) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "busyMinutes must be 30 or 60 when status is BUSY")
        }
        val kitchen = findOwnKitchen(vendorUserId)
        val now = clock.instant()

        kitchen.availabilityStatus = status
        kitchen.busyUntil = if (status == KitchenAvailabilityStatus.BUSY) {
            now.plus(Duration.ofMinutes(busyMinutes!!.toLong()))
        } else {
            null
        }
        kitchen.updatedAt = now
        val saved = kitchenRepository.save(kitchen)
        if (status == KitchenAvailabilityStatus.OPEN) {
            dailyBatchService.noteKitchenBecameAvailable(vendorUserId, now)
        }
        return toResponse(saved)
    }

    private fun findOwnKitchen(vendorUserId: Long): Kitchen =
        kitchenRepository.findByOwnerUserId(vendorUserId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "You don't have a kitchen yet")

    private fun toResponse(kitchen: Kitchen): VendorKitchenAvailabilityResponse {
        val now = clock.instant()
        val effective = KitchenAvailability.evaluate(kitchen, now)
        return VendorKitchenAvailabilityResponse(
            chosenStatus = KitchenAvailability.chosenStatus(kitchen, now),
            effectiveStatus = effective.status,
            closedReason = effective.closedReason,
            busyUntil = effective.busyUntil,
            opensAt = kitchen.opensAt,
            closesAt = kitchen.closesAt
        )
    }

    companion object {
        val ALLOWED_BUSY_MINUTES = setOf(30, 60)
    }
}
