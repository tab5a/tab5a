package com.tab5a.backend.discovery.service

import com.tab5a.backend.discovery.model.Kitchen
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.BUSY
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.CLOSED
import com.tab5a.backend.discovery.model.KitchenAvailabilityStatus.OPEN
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalTime

class KitchenAvailabilityTest {

    // December: Cairo is UTC+2, so 10:00Z is 12:00 in Cairo
    private val noonCairo = Instant.parse("2026-12-13T10:00:00Z")

    private fun kitchen(
        status: KitchenAvailabilityStatus = OPEN,
        busyUntil: Instant? = null,
        opensAt: LocalTime? = null,
        closesAt: LocalTime? = null
    ) = Kitchen(
        id = 1L,
        ownerUserId = 101L,
        name = "Teta Nadia's Kitchen",
        phoneNumber = "+201001112233",
        neighborhoodArea = "Smouha",
        primaryCategory = "SAVORY_HOME_FEASTS",
        availabilityStatus = status,
        busyUntil = busyUntil,
        opensAt = opensAt,
        closesAt = closesAt
    )

    @Test
    fun `open with no hours and no busy is OPEN`() {
        val result = KitchenAvailability.evaluate(kitchen(), noonCairo)

        assertEquals(OPEN, result.status)
        assertNull(result.closedReason)
    }

    @Test
    fun `vendor closed is CLOSED even inside the hours`() {
        val result = KitchenAvailability.evaluate(
            kitchen(status = CLOSED, opensAt = LocalTime.of(9, 0), closesAt = LocalTime.of(23, 0)),
            noonCairo
        )

        assertEquals(CLOSED, result.status)
        assertEquals(ClosedReason.CLOSED_BY_VENDOR, result.closedReason)
        assertNull(result.opensAt)
    }

    @Test
    fun `outside the hours in Cairo time is CLOSED with the opening time`() {
        // 12:00 Cairo, hours 14:00 to 23:00
        val result = KitchenAvailability.evaluate(
            kitchen(opensAt = LocalTime.of(14, 0), closesAt = LocalTime.of(23, 0)),
            noonCairo
        )

        assertEquals(CLOSED, result.status)
        assertEquals(ClosedReason.OUTSIDE_HOURS, result.closedReason)
        assertEquals(LocalTime.of(14, 0), result.opensAt)
    }

    @Test
    fun `hours use Cairo time, not UTC`() {
        // 10:00 UTC = 12:00 Cairo. Hours 11:00 to 13:00 are open in Cairo but would be closed in UTC.
        val result = KitchenAvailability.evaluate(
            kitchen(opensAt = LocalTime.of(11, 0), closesAt = LocalTime.of(13, 0)),
            noonCairo
        )

        assertEquals(OPEN, result.status)
    }

    @Test
    fun `hours past midnight are open late at night and closed in the afternoon`() {
        val lateNight = kitchen(opensAt = LocalTime.of(18, 0), closesAt = LocalTime.of(2, 0))

        // 23:30Z = 01:30 Cairo next day
        assertEquals(OPEN, KitchenAvailability.evaluate(lateNight, Instant.parse("2026-12-13T23:30:00Z")).status)
        // 17:00Z = 19:00 Cairo
        assertEquals(OPEN, KitchenAvailability.evaluate(lateNight, Instant.parse("2026-12-13T17:00:00Z")).status)
        // 12:00 Cairo
        assertEquals(CLOSED, KitchenAvailability.evaluate(lateNight, noonCairo).status)
    }

    @Test
    fun `busy still running is BUSY with its end time`() {
        val until = noonCairo.plusSeconds(30 * 60)
        val result = KitchenAvailability.evaluate(kitchen(status = BUSY, busyUntil = until), noonCairo)

        assertEquals(BUSY, result.status)
        assertEquals(until, result.busyUntil)
    }

    @Test
    fun `busy whose time has passed is OPEN and reads as OPEN for the vendor`() {
        val expired = kitchen(status = BUSY, busyUntil = noonCairo.minusSeconds(60))

        assertEquals(OPEN, KitchenAvailability.evaluate(expired, noonCairo).status)
        assertEquals(OPEN, KitchenAvailability.chosenStatus(expired, noonCairo))
    }

    @Test
    fun `outside the hours wins over busy`() {
        val result = KitchenAvailability.evaluate(
            kitchen(
                status = BUSY,
                busyUntil = noonCairo.plusSeconds(1800),
                opensAt = LocalTime.of(18, 0),
                closesAt = LocalTime.of(23, 0)
            ),
            noonCairo
        )

        assertEquals(CLOSED, result.status)
        assertEquals(ClosedReason.OUTSIDE_HOURS, result.closedReason)
    }

    @Test
    fun `only one of the two times set means no fixed hours`() {
        val result = KitchenAvailability.evaluate(kitchen(opensAt = LocalTime.of(18, 0)), noonCairo)

        assertEquals(OPEN, result.status)
    }

    @Test
    fun `hours include the opening minute and exclude the closing minute`() {
        val opens = LocalTime.of(9, 0)
        val closes = LocalTime.of(17, 0)

        assertTrue(KitchenAvailability.isWithinHours(opens, closes, LocalTime.of(9, 0)))
        assertTrue(KitchenAvailability.isWithinHours(opens, closes, LocalTime.of(16, 59)))
        assertFalse(KitchenAvailability.isWithinHours(opens, closes, LocalTime.of(17, 0)))
        assertFalse(KitchenAvailability.isWithinHours(opens, closes, LocalTime.of(8, 59)))
    }

    @Test
    fun `equal opening and closing times mean open all day`() {
        assertTrue(KitchenAvailability.isWithinHours(LocalTime.of(9, 0), LocalTime.of(9, 0), LocalTime.of(3, 0)))
    }
}
