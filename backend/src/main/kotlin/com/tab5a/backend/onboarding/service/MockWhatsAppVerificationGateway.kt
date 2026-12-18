package com.tab5a.backend.onboarding.service

import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service

/**
 * Non-production simulated implementation of [WhatsAppVerificationGateway].
 * Only registered in local/dev/test profiles — NEVER loaded in `prod` or `whatsapp-live`.
 */
@Service
@Profile("!prod & !whatsapp-live")
class MockWhatsAppVerificationGateway : WhatsAppVerificationGateway {

    private val log = LoggerFactory.getLogger(MockWhatsAppVerificationGateway::class.java)

    override val isSimulated: Boolean = true

    override fun buildVerificationLink(challengeId: String, userId: Long, code: String): String? {
        log.info("[MOCK WHATSAPP] Challenge {} generated for user {}: VERIFY {}", challengeId, userId, code)
        return null
    }

    override fun sendTextReply(recipientDigits: String, message: String) {
        log.info("[MOCK WHATSAPP] Suppressed outbound reply to {}: {}", recipientDigits, message)
    }
}
