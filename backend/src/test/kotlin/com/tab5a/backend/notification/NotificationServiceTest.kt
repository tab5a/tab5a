package com.tab5a.backend.notification

import com.tab5a.backend.notification.model.DeviceToken
import com.tab5a.backend.notification.repository.DeviceTokenRepository
import com.tab5a.backend.notification.service.NotificationService
import com.tab5a.backend.notification.service.PushMessage
import com.tab5a.backend.notification.service.PushSender
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

// ORD-06 (TAB-327): sending to every device and forgetting dead tokens
class NotificationServiceTest {

    private lateinit var repository: DeviceTokenRepository
    private lateinit var sender: PushSender
    private lateinit var service: NotificationService
    private val message = PushMessage("New order #7", "2 items · 405 EGP", "vendor_orders", mapOf("orderId" to "7"))

    @BeforeEach
    fun setUp() {
        repository = mockk()
        sender = mockk()
        service = NotificationService(repository, sender)
    }

    @Test
    fun `every device of the user gets it and dead tokens are deleted`() {
        every { repository.findAllByUserId(7L) } returns listOf(
            DeviceToken(userId = 7L, token = "phone"), DeviceToken(userId = 7L, token = "old-tablet")
        )
        every { sender.send(listOf("phone", "old-tablet"), message) } returns listOf("old-tablet")
        every { repository.deleteByTokenIn(listOf("old-tablet")) } returns 1

        service.send(7L, message)

        verify(exactly = 1) { repository.deleteByTokenIn(listOf("old-tablet")) }
    }

    @Test
    fun `a user without devices is skipped`() {
        every { repository.findAllByUserId(7L) } returns emptyList()

        service.send(7L, message)

        verify(exactly = 0) { sender.send(any(), any()) }
    }

    @Test
    fun `a failing push doesn't throw`() {
        every { repository.findAllByUserId(7L) } returns listOf(DeviceToken(userId = 7L, token = "phone"))
        every { sender.send(any(), any()) } throws IllegalStateException("FCM down")

        service.send(7L, message)

        verify(exactly = 0) { repository.deleteByTokenIn(any()) }
    }
}
