package com.tab5a.backend.onboarding.service

/**
 * Abstraction for WhatsApp Reverse OTP delivery and optional confirmation replies.
 *
 * Implementations are strictly isolated by Spring profile so the mock gateway can never
 * be shipped into production:
 * - `@Profile("prod | whatsapp-live")` -> [MetaWhatsAppVerificationGateway]
 * - `@Profile("!prod & !whatsapp-live")` -> [MockWhatsAppVerificationGateway]
 */
interface WhatsAppVerificationGateway {
    val isSimulated: Boolean

    fun buildVerificationLink(challengeId: String, userId: Long, code: String): String?

    fun sendTextReply(recipientDigits: String, message: String)
}
