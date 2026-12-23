package com.tab5a.backend.notification

import com.tab5a.backend.common.OrderApiException
import com.tab5a.backend.notification.model.DeviceToken
import com.tab5a.backend.notification.repository.DeviceTokenRepository
import com.tab5a.backend.notification.service.DeviceTokenService
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

// ORD-06 (TAB-326): saving and removing device tokens
class DeviceTokenServiceTest {

    private val now = Instant.parse("2026-12-18T10:00:00Z")
    private lateinit var repository: DeviceTokenRepository
    private lateinit var service: DeviceTokenService
    private val saved = slot<DeviceToken>()

    @BeforeEach
    fun setUp() {
        repository = mockk()
        every { repository.save(capture(saved)) } answers { firstArg() }
        service = DeviceTokenService(repository, Clock.fixed(now, ZoneOffset.UTC))
    }

    @Test
    fun `a new token is saved for the user`() {
        every { repository.findByToken("abc") } returns null

        service.register(7L, "  abc  ")

        assertEquals(7L, saved.captured.userId)
        assertEquals("abc", saved.captured.token)
        assertEquals(now, saved.captured.updatedAt)
    }

    @Test
    fun `a token another account used on this phone moves to the new user`() {
        val existing = DeviceToken(id = 3L, userId = 5L, token = "abc", updatedAt = now.minusSeconds(3600))
        every { repository.findByToken("abc") } returns existing

        service.register(7L, "abc")

        assertEquals(7L, existing.userId)
        assertEquals(now, existing.updatedAt)
    }

    @Test
    fun `a missing or huge token is rejected`() {
        listOf(null, "  ", "x".repeat(513)).forEach { token ->
            assertEquals("INVALID_DEVICE_TOKEN", assertThrows<OrderApiException> { service.register(7L, token) }.code)
        }
    }

    @Test
    fun `unregister only removes the user's own token`() {
        every { repository.deleteByTokenAndUserId("abc", 7L) } returns 1

        service.unregister(7L, "abc")

        verify(exactly = 1) { repository.deleteByTokenAndUserId("abc", 7L) }
    }
}
