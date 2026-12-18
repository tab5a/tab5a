package com.tab5a.backend.onboarding.controller

import com.tab5a.backend.onboarding.dto.PhoneVerificationStatusResponse
import com.tab5a.backend.onboarding.service.WhatsAppPhoneVerificationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

/**
 * Dev-only simulation endpoint for completing a WhatsApp Reverse OTP challenge without a live
 * Meta webhook. Completely absent from Spring MVC in `prod` and `whatsapp-live` profiles.
 */
@RestController
@RequestMapping("/api/vendor-applications/phone-verification")
@Profile("!prod & !whatsapp-live")
class DevPhoneVerificationController(
    private val whatsAppPhoneVerificationService: WhatsAppPhoneVerificationService
) {

    @PostMapping("/{challengeId}/simulate")
    @PreAuthorize("hasRole('CUSTOMER')")
    fun simulatePhoneVerification(
        @PathVariable challengeId: String,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<PhoneVerificationStatusResponse> {
        val userId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return ResponseEntity.ok(whatsAppPhoneVerificationService.simulateVerify(userId, challengeId))
    }
}
