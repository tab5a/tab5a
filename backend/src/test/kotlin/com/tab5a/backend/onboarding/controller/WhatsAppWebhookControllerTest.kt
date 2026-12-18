package com.tab5a.backend.onboarding.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.tab5a.backend.config.WhatsAppProperties
import com.tab5a.backend.onboarding.service.WhatsAppPhoneVerificationService
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class WhatsAppWebhookControllerTest {

    private val objectMapper = ObjectMapper()
    private val verificationService = mockk<WhatsAppPhoneVerificationService>()

    private fun sign(body: ByteArray, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        return "sha256=" + mac.doFinal(body).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun `GET verifyWebhook echoes challenge when mode and verify_token match`() {
        val controller = WhatsAppWebhookController(
            WhatsAppProperties(verifyToken = "my-verify-token"),
            verificationService,
            objectMapper
        )

        val ok = controller.verifyWebhook("subscribe", "my-verify-token", "challenge-123")
        assertEquals(HttpStatus.OK, ok.statusCode)
        assertEquals("challenge-123", ok.body)

        val bad = controller.verifyWebhook("subscribe", "wrong-token", "challenge-123")
        assertEquals(HttpStatus.FORBIDDEN, bad.statusCode)
    }

    @Test
    fun `POST receiveWebhook fails closed when appSecret is blank`() {
        val controller = WhatsAppWebhookController(WhatsAppProperties(), verificationService, objectMapper)
        val res = controller.receiveWebhook("sha256=" + "a".repeat(64), "{}".toByteArray())
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, res.statusCode)
        verify(exactly = 0) { verificationService.handleIncomingMessage(any(), any()) }
    }

    @Test
    fun `POST receiveWebhook rejects invalid HMAC and processes valid signed text message`() {
        val secret = "test-meta-secret"
        val controller = WhatsAppWebhookController(
            WhatsAppProperties(appSecret = secret, businessPhone = "201200000000"),
            verificationService,
            objectMapper
        )
        val payload = """
            {
              "entry": [{
                "changes": [{
                  "value": {
                    "messages": [{
                      "from": "201012345678",
                      "type": "text",
                      "text": { "body": "VERIFY VER-849201" }
                    }]
                  }
                }]
              }]
            }
        """.trimIndent().toByteArray(StandardCharsets.UTF_8)

        val rejected = controller.receiveWebhook("sha256=" + "0".repeat(64), payload)
        assertEquals(HttpStatus.FORBIDDEN, rejected.statusCode)
        verify(exactly = 0) { verificationService.handleIncomingMessage(any(), any()) }

        every { verificationService.handleIncomingMessage("201012345678", "VERIFY VER-849201") } returns true
        val accepted = controller.receiveWebhook(sign(payload, secret), payload)
        assertEquals(HttpStatus.OK, accepted.statusCode)
        verify(exactly = 1) { verificationService.handleIncomingMessage("201012345678", "VERIFY VER-849201") }
    }
}
