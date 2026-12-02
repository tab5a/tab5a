package com.tab5a.backend.onboarding.service.notification

import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test
import java.time.Instant

// unit tests for VendorDecisionNotificationListener (VEND-06 / TAB-167)
class VendorDecisionNotificationListenerTest {

    private val notificationService: VendorDecisionNotificationService = mockk(relaxed = true)
    private val listener = VendorDecisionNotificationListener(notificationService)

    private val sampleEvent = VendorApplicationDecidedEvent(
        applicationId = 42L,
        userId = 10L,
        kitchenName = "Mama's Kitchen",
        decision = VendorApplicationStatus.REJECTED,
        rejectionReason = "Incomplete details",
        decidedAt = Instant.parse("2026-12-02T15:00:00Z")
    )

    @Test
    fun `onApplicationDecided dispatches event to notificationService`() {
        listener.onApplicationDecided(sampleEvent)

        verify(exactly = 1) { notificationService.notifyDecision(sampleEvent) }
    }

    @Test
    fun `onApplicationDecided isolates notification delivery exceptions`() {
        every { notificationService.notifyDecision(sampleEvent) } throws RuntimeException("FCM unavailable")

        assertDoesNotThrow {
            listener.onApplicationDecided(sampleEvent)
        }

        verify(exactly = 1) { notificationService.notifyDecision(sampleEvent) }
    }
}
