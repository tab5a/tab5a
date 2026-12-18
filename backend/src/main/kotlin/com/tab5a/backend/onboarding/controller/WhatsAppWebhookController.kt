package com.tab5a.backend.onboarding.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.tab5a.backend.config.WhatsAppProperties
import com.tab5a.backend.onboarding.service.WhatsAppPhoneVerificationService
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Meta WhatsApp Cloud API webhook endpoint for Reverse OTP verification.
 * Mirrors [com.tab5a.backend.checkout.controller.PaymobWebhookController] under `/api/webhooks/`.
 */
@RestController
@RequestMapping("/api/webhooks/whatsapp")
class WhatsAppWebhookController(
    private val whatsAppProperties: WhatsAppProperties,
    private val phoneVerificationService: WhatsAppPhoneVerificationService,
    private val objectMapper: ObjectMapper
) {
    private val log = LoggerFactory.getLogger(WhatsAppWebhookController::class.java)

    /** Meta Developer Console webhook verification handshake. */
    @GetMapping(produces = [MediaType.TEXT_PLAIN_VALUE])
    fun verifyWebhook(
        @RequestParam(name = "hub.mode", required = false) mode: String?,
        @RequestParam(name = "hub.verify_token", required = false) verifyToken: String?,
        @RequestParam(name = "hub.challenge", required = false) challenge: String?
    ): ResponseEntity<String> {
        val expectedToken = whatsAppProperties.verifyToken
        if (expectedToken.isBlank() || mode != "subscribe" || verifyToken.isNullOrBlank() || challenge.isNullOrBlank()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification failed")
        }
        val matches = MessageDigest.isEqual(
            expectedToken.toByteArray(StandardCharsets.UTF_8),
            verifyToken.toByteArray(StandardCharsets.UTF_8)
        )
        return if (matches) {
            ResponseEntity.ok(challenge)
        } else {
            ResponseEntity.status(HttpStatus.FORBIDDEN).body("Invalid verify token")
        }
    }

    /** Receives inbound WhatsApp messages signed with Meta's `X-Hub-Signature-256`. */
    @PostMapping(consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun receiveWebhook(
        @RequestHeader(name = "X-Hub-Signature-256", required = false) signatureHeader: String?,
        @RequestBody rawBody: ByteArray
    ): ResponseEntity<String> {
        val appSecret = whatsAppProperties.appSecret
        if (appSecret.isBlank()) {
            // Fail closed: never accept unauthenticated webhook posts when app secret isn't configured.
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("WhatsApp webhook not configured")
        }

        if (!isValidSignature(rawBody, signatureHeader, appSecret)) {
            log.warn("Rejected WhatsApp webhook with missing or invalid X-Hub-Signature-256")
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Invalid signature")
        }

        try {
            val root = objectMapper.readTree(rawBody)
            val entries = root.path("entry")
            if (entries.isArray) {
                for (entry in entries) {
                    val changes = entry.path("changes")
                    if (!changes.isArray) continue
                    for (change in changes) {
                        val messages = change.path("value").path("messages")
                        if (!messages.isArray) continue
                        for (message in messages) {
                            if (message.path("type").asText() != "text") continue
                            val from = message.path("from").asText("").trim()
                            val body = message.path("text").path("body").asText("").trim()
                            if (from.isNotEmpty() && body.isNotEmpty()) {
                                phoneVerificationService.handleIncomingMessage(from, body)
                            }
                        }
                    }
                }
            }
        } catch (ex: Exception) {
            log.warn("Failed to parse WhatsApp webhook payload: {}", ex.message)
        }

        // Always acknowledge with 200 OK after signature verification so Meta does not retry endlessly.
        return ResponseEntity.ok("EVENT_RECEIVED")
    }

    internal fun isValidSignature(rawBody: ByteArray, signatureHeader: String?, appSecret: String): Boolean {
        if (signatureHeader.isNullOrBlank() || !signatureHeader.startsWith("sha256=", ignoreCase = true)) {
            return false
        }
        val providedHex = signatureHeader.substring("sha256=".length).trim().lowercase()
        if (providedHex.length != 64) return false

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(appSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val expectedHex = mac.doFinal(rawBody).joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(
            expectedHex.toByteArray(StandardCharsets.UTF_8),
            providedHex.toByteArray(StandardCharsets.UTF_8)
        )
    }
}
