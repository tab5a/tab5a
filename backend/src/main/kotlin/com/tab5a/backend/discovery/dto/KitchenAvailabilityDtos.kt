package com.tab5a.backend.discovery.dto

import com.fasterxml.jackson.annotation.JsonFormat
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.service.AvailabilityResult
import com.tab5a.backend.discovery.service.ClosedReason
import java.time.Instant
import java.time.LocalTime

/** Customer-facing availability on kitchen cards and the kitchen page (ORD-01). */
data class KitchenAvailabilityResponse(
    val status: KitchenAvailabilityStatus,
    val closedReason: ClosedReason?,
    /** Cairo time, "HH:mm". Set when closed because of the opening hours. */
    @field:JsonFormat(pattern = "HH:mm")
    val opensAt: LocalTime?,
    val busyUntil: Instant?
) {
    companion object {
        fun from(result: AvailabilityResult) = KitchenAvailabilityResponse(
            status = result.status,
            closedReason = result.closedReason,
            opensAt = result.opensAt,
            busyUntil = result.busyUntil
        )
    }
}

/** The vendor's own view: what they chose and what customers actually see. */
data class VendorKitchenAvailabilityResponse(
    val chosenStatus: KitchenAvailabilityStatus,
    val effectiveStatus: KitchenAvailabilityStatus,
    val closedReason: ClosedReason?,
    val busyUntil: Instant?,
    @field:JsonFormat(pattern = "HH:mm")
    val opensAt: LocalTime?,
    @field:JsonFormat(pattern = "HH:mm")
    val closesAt: LocalTime?
)

/** `busyMinutes` is required for BUSY (30 or 60) and ignored otherwise. */
data class UpdateKitchenAvailabilityRequest(
    val status: KitchenAvailabilityStatus? = null,
    val busyMinutes: Int? = null
)
