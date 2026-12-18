package com.tab5a.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "app.whatsapp")
data class WhatsAppProperties(
    val businessPhone: String = "",
    val verifyToken: String = "",
    val appSecret: String = "",
    val accessToken: String = "",
    val phoneNumberId: String = "",
    val graphBaseUrl: String = "https://graph.facebook.com/v21.0"
) {
    /** True when optional free confirmation replies can be sent inside Meta's 24-hour service window. */
    val canSendReply: Boolean
        get() = accessToken.isNotBlank() && phoneNumberId.isNotBlank()

    /** Business WhatsApp number stripped to digits for wa.me deep links (e.g. "201012345678"). */
    val businessPhoneDigits: String
        get() = businessPhone.filter(Char::isDigit)
}
