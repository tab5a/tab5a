package com.tab5a.backend.onboarding.repository

import com.tab5a.backend.onboarding.model.PhoneVerificationChallenge
import com.tab5a.backend.onboarding.model.PhoneVerificationStatus
import org.springframework.data.jpa.repository.JpaRepository

interface PhoneVerificationChallengeRepository : JpaRepository<PhoneVerificationChallenge, String> {
    fun findFirstByCodeHashAndStatusOrderByCreatedAtDesc(
        codeHash: String,
        status: PhoneVerificationStatus
    ): PhoneVerificationChallenge?

    fun findAllByUserIdAndPhoneNumberAndStatus(
        userId: Long,
        phoneNumber: String,
        status: PhoneVerificationStatus
    ): List<PhoneVerificationChallenge>

    fun findFirstByUserIdAndPhoneNumberOrderByCreatedAtDesc(
        userId: Long,
        phoneNumber: String
    ): PhoneVerificationChallenge?
}
