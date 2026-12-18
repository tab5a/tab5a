package com.tab5a.backend.onboarding.dto

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import java.time.Instant

// vend-04 (TAB-56 / TAB-165): full admin-only application detail including private exactAddress
data class AdminVendorApplicationDetailDto(
    val applicationId: Long,
    val userId: Long,
    val applicantName: String,
    val applicantEmail: String,
    val applicantRole: Role?,
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val exactAddress: String,
    val primaryCategory: CulinaryCategory,
    val kitchenBio: String?,
    val acceptedTerms: Boolean,
    val status: VendorApplicationStatus,
    val submittedAt: Instant,
    val reviewedByAdminId: Long?,
    val reviewedByAdminName: String?,
    val reviewedAt: Instant?,
    val rejectionReason: String?,
    val phoneVerifiedAt: Instant? = null,
    val hasNationalIdFront: Boolean = false,
    val hasNationalIdBack: Boolean = false,
    val hasSelfie: Boolean = false
) {
    companion object {
        fun from(
            application: VendorApplication,
            applicant: User?,
            reviewer: User?
        ): AdminVendorApplicationDetailDto =
            AdminVendorApplicationDetailDto(
                applicationId = application.id,
                userId = application.userId,
                applicantName = applicant?.name?.ifBlank { applicant.email } ?: "Unknown Applicant",
                applicantEmail = applicant?.email ?: "",
                applicantRole = applicant?.role,
                kitchenName = application.kitchenName,
                phoneNumber = application.phoneNumber,
                neighborhoodArea = application.neighborhoodArea,
                exactAddress = application.exactAddress,
                primaryCategory = application.primaryCategory,
                kitchenBio = application.kitchenBio,
                acceptedTerms = application.acceptedTerms,
                status = application.status,
                submittedAt = application.createdAt,
                reviewedByAdminId = application.reviewedByAdminId,
                reviewedByAdminName = reviewer?.name?.ifBlank { reviewer.email },
                reviewedAt = application.reviewedAt,
                rejectionReason = application.rejectionReason,
                phoneVerifiedAt = application.phoneVerifiedAt,
                hasNationalIdFront = !application.nationalIdFrontKey.isNullOrBlank(),
                hasNationalIdBack = !application.nationalIdBackKey.isNullOrBlank(),
                hasSelfie = !application.selfieKey.isNullOrBlank()
            )
    }
}