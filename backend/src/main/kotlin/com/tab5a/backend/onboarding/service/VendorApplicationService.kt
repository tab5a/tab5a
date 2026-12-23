package com.tab5a.backend.onboarding.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.onboarding.dto.SubmitVendorApplicationRequest
import com.tab5a.backend.onboarding.dto.VendorApplicationResponse
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

@Service
class VendorApplicationService(
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val userRepository: UserRepository,
    private val vendorKycService: VendorKycService,
    private val whatsAppPhoneVerificationService: WhatsAppPhoneVerificationService
) {

    // vend-01 (TAB-53 / TAB-161): submit a new vendor onboarding application
    @Transactional
    fun submitApplication(
        userId: Long,
        request: SubmitVendorApplicationRequest
    ): VendorApplicationResponse {
        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found") }

        if (user.isBanned || user.isDeleted) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not eligible to apply")
        }

        if (user.role != Role.CUSTOMER) {
            throw ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only customers can submit a vendor application"
            )
        }

        if (!request.acceptedTerms) {
            throw ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "You must accept the Partner Terms & Food Quality Standards"
            )
        }

        if (vendorApplicationRepository.existsByUserIdAndStatus(userId, VendorApplicationStatus.PENDING)) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "You already have a pending vendor application"
            )
        }

        val normalizedPhone = request.phoneNumber.trim()
        val kycBundle = vendorKycService.resolveAndValidateDrafts(
            userId = userId,
            frontId = request.nationalIdFrontId,
            backId = request.nationalIdBackId,
            selfieId = request.selfieId
        )
        val phoneVerifiedAt = whatsAppPhoneVerificationService.verifyAndConsume(
            userId = userId,
            challengeId = request.phoneVerificationId,
            expectedPhone = normalizedPhone
        )

        val application = VendorApplication(
            userId = userId,
            kitchenName = request.kitchenName.trim(),
            phoneNumber = normalizedPhone,
            neighborhoodArea = request.neighborhoodArea.trim(),
            exactAddress = request.exactAddress.trim(),
            primaryCategory = request.primaryCategory,
            kitchenBio = request.kitchenBio?.trim()?.ifEmpty { null },
            acceptedTerms = true,
            status = VendorApplicationStatus.PENDING,
            phoneVerifiedAt = phoneVerifiedAt,
            nationalIdFrontKey = kycBundle.front.objectKey,
            nationalIdBackKey = kycBundle.back.objectKey,
            selfieKey = kycBundle.selfie.objectKey
        )

        val saved = vendorApplicationRepository.save(application)
        vendorKycService.attachDraftsToApplication(kycBundle, saved.id)
        return VendorApplicationResponse.from(saved)
    }

    // vend-03 (TAB-55 / TAB-163): fetch the authenticated user's most recent application
    @Transactional(readOnly = true)
    fun getMyLatestApplication(userId: Long): VendorApplicationResponse {
        val latest = vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(userId)
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "No vendor application found")

        return VendorApplicationResponse.from(latest)
    }

    // vend-03 (TAB-55 / TAB-163): withdraw a PENDING application owned by the authenticated user
    @Transactional
    fun withdrawApplication(userId: Long, applicationId: Long): VendorApplicationResponse {
        val application = vendorApplicationRepository.findById(applicationId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor application not found") }

        if (application.userId != userId) {
            throw ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You do not have permission to withdraw this application"
            )
        }

        if (application.status != VendorApplicationStatus.PENDING) {
            throw ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only pending applications can be withdrawn (current status: ${application.status})"
            )
        }

        application.status = VendorApplicationStatus.WITHDRAWN
        application.updatedAt = Instant.now()

        val saved = vendorApplicationRepository.save(application)
        return VendorApplicationResponse.from(saved)
    }
}