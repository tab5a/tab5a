package com.tab5a.backend.onboarding.dto

import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import java.time.Instant

// vend-01 & vend-03: applicant-facing response (intentionally omits private exactAddress)
data class VendorApplicationResponse(
    val applicationId: Long,
    val kitchenName: String,
    val phoneNumber: String,
    val neighborhoodArea: String,
    val primaryCategory: CulinaryCategory,
    val kitchenBio: String?,
    val status: VendorApplicationStatus,
    val submittedAt: Instant,
    val reviewedAt: Instant?,
    val rejectionReason: String?,
    val phoneVerifiedAt: Instant? = null,
    val hasNationalIdFront: Boolean = false,
    val hasNationalIdBack: Boolean = false,
    val hasSelfie: Boolean = false
) {
    companion object {
        fun from(application: VendorApplication): VendorApplicationResponse =
            VendorApplicationResponse(
                applicationId = application.id,
                kitchenName = application.kitchenName,
                phoneNumber = application.phoneNumber,
                neighborhoodArea = application.neighborhoodArea,
                primaryCategory = application.primaryCategory,
                kitchenBio = application.kitchenBio,
                status = application.status,
                submittedAt = application.createdAt,
                reviewedAt = application.reviewedAt,
                rejectionReason = application.rejectionReason,
                phoneVerifiedAt = application.phoneVerifiedAt,
                hasNationalIdFront = !application.nationalIdFrontKey.isNullOrBlank(),
                hasNationalIdBack = !application.nationalIdBackKey.isNullOrBlank(),
                hasSelfie = !application.selfieKey.isNullOrBlank()
            )
    }
}