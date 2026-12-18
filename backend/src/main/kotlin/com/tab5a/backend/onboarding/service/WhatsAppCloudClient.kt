package com.tab5a.backend.onboarding.service

import com.tab5a.backend.config.WhatsAppProperties
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient

/**
 * Lightweight Meta WhatsApp Cloud API client used only for optional free service-window
 * confirmation replies after an applicant initiates Reverse OTP verification.
 */
@Service
class WhatsAppCloudClient(
    private val whatsAppProperties: WhatsAppProperties
) {
    private val log = LoggerFactory.getLogger(WhatsAppCloudClient::class.java)

    private val restClient: RestClient by lazy {
        RestClient.builder()
            .baseUrl(whatsAppProperties.graphBaseUrl.trimEnd('/'))
            .build()
    }

    fun sendTextReply(recipientDigits: String, message: String) {
        if (!whatsAppProperties.canSendReply) return
        val cleanedRecipient = recipientDigits.filter(Char::isDigit)
        if (cleanedRecipient.isEmpty()) return

        val payload = mapOf(
            "messaging_product" to "whatsapp",
            "recipient_type" to "individual",
            "to" to cleanedRecipient,
            "type" to "text",
            "text" to mapOf("body" to message)
        )

        try {
            restClient.post()
                .uri("/{phoneNumberId}/messages", whatsAppProperties.phoneNumberId.trim())
                .header("Authorization", "Bearer ${whatsAppProperties.accessToken.trim()}")
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity()
        } catch (ex: Exception) {
            // Never fail the webhook response because of an optional confirmation reply.
            log.warn("Failed to send WhatsApp confirmation reply: {}", ex.message)
        }
    }
}
