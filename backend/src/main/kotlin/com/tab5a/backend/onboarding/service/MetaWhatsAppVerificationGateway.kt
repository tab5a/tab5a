package com.tab5a.backend.onboarding.service

import com.tab5a.backend.config.WhatsAppProperties
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Production / live Meta WhatsApp Cloud API implementation of [WhatsAppVerificationGateway].
 * Fails fast on startup if required Meta webhook credentials are missing.
 */
@Service
@Profile("prod | whatsapp-live")
class MetaWhatsAppVerificationGateway(
    private val properties: WhatsAppProperties,
    private val cloudClient: WhatsAppCloudClient
) : WhatsAppVerificationGateway {

    init {
        require(properties.businessPhoneDigits.isNotEmpty()) {
            "WHATSAPP_BUSINESS_PHONE (app.whatsapp.business-phone) is required when 'prod' or 'whatsapp-live' profile is active"
        }
        require(properties.appSecret.isNotBlank()) {
            "WHATSAPP_APP_SECRET (app.whatsapp.app-secret) is required when 'prod' or 'whatsapp-live' profile is active"
        }
        require(properties.verifyToken.isNotBlank()) {
            "WHATSAPP_VERIFY_TOKEN (app.whatsapp.verify-token) is required when 'prod' or 'whatsapp-live' profile is active"
        }
    }

    override val isSimulated: Boolean = false

    override fun buildVerificationLink(challengeId: String, userId: Long, code: String): String {
        val encodedText = URLEncoder.encode("VERIFY $code", StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "https://wa.me/${properties.businessPhoneDigits}?text=$encodedText"
    }

    override fun sendTextReply(recipientDigits: String, message: String) {
        cloudClient.sendTextReply(recipientDigits, message)
    }
}
