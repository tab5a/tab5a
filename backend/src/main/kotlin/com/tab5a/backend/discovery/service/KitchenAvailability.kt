package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.BUSY
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.CLOSED
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.OPEN
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Why a kitchen isn't open, so the app can say "outside your hours" rather than just "closed". */
enum class ClosedReason {
    CLOSED_BY_VENDOR,
    OUTSIDE_HOURS
}

data class AvailabilityResult(
    val status: KitchenAvailabilityStatus,
    val closedReason: ClosedReason? = null,
    /** When CLOSED because of the hours: the next opening time (Cairo time). */
    val opensAt: LocalTime? = null,
    /** When BUSY: when the busy spell ends. */
    val busyUntil: Instant? = null
)

/**
 * ORD-01 (TAB-297): works out whether a kitchen takes new orders right now.
 *
 * The stored columns only change when the vendor taps something; this function applies the time:
 * 1. the vendor chose CLOSED → CLOSED
 * 2. opening hours are set and now (Cairo time) is outside them → CLOSED
 * 3. the vendor chose BUSY and busyUntil is still ahead → BUSY
 * 4. otherwise → OPEN (a BUSY whose time has passed counts as OPEN)
 */
object KitchenAvailability {

    val ZONE: ZoneId = ZoneId.of("Africa/Cairo")

    fun evaluate(kitchen: Kitchen, now: Instant): AvailabilityResult {
        if (kitchen.availabilityStatus == CLOSED) {
            return AvailabilityResult(CLOSED, ClosedReason.CLOSED_BY_VENDOR)
        }
        val opensAt = kitchen.opensAt
        val closesAt = kitchen.closesAt
        if (opensAt != null && closesAt != null && !isWithinHours(opensAt, closesAt, now.atZone(ZONE).toLocalTime())) {
            return AvailabilityResult(CLOSED, ClosedReason.OUTSIDE_HOURS, opensAt = opensAt)
        }
        val busyUntil = activeBusyUntil(kitchen, now)
        if (busyUntil != null) {
            return AvailabilityResult(BUSY, busyUntil = busyUntil)
        }
        return AvailabilityResult(OPEN)
    }

    /** The vendor's choice as it stands now: a BUSY whose time has passed reads as OPEN. */
    fun chosenStatus(kitchen: Kitchen, now: Instant): KitchenAvailabilityStatus =
        if (kitchen.availabilityStatus == BUSY && activeBusyUntil(kitchen, now) == null) OPEN else kitchen.availabilityStatus

    private fun activeBusyUntil(kitchen: Kitchen, now: Instant): Instant? =
        kitchen.busyUntil?.takeIf { kitchen.availabilityStatus == BUSY && it.isAfter(now) }

    /**
     * Open from [opensAt] (inclusive) to [closesAt] (exclusive). When [closesAt] is earlier than [opensAt]
     * the hours run past midnight (e.g. 18:00 to 02:00). Equal times mean open all day.
     */
    fun isWithinHours(opensAt: LocalTime, closesAt: LocalTime, time: LocalTime): Boolean = when {
        opensAt == closesAt -> true
        opensAt < closesAt -> !time.isBefore(opensAt) && time.isBefore(closesAt)
        else -> !time.isBefore(opensAt) || time.isBefore(closesAt)
    }
}
