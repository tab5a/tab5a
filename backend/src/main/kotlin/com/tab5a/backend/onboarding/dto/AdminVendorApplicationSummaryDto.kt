package com.tab5a.backend.onboarding.dto

import com.tab5a.backend.identity.model.User
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import java.time.Instant

// vend-04 (TAB-56 / TAB-165): lightweight queue card projection for admin review list
data class AdminVendorApplicationSummaryDto(
    val applicationId: Long,
    val userId: Long,
    val applicantName: String,
    val applicantEmail: String,
    val kitchenName: String,
    val neighborhoodArea: String,
    val primaryCategory: CulinaryCategory,
    val status: VendorApplicationStatus,
    val submittedAt: Instant,
    val reviewedByAdminId: Long? = null,
    val reviewedByAdminName: String? = null,
    val reviewedAt: Instant? = null
) {
    companion object {
        fun from(
            application: VendorApplication,
            applicant: User?,
            reviewer: User? = null
        ): AdminVendorApplicationSummaryDto =
            AdminVendorApplicationSummaryDto(
                applicationId = application.id,
                userId = application.userId,
                applicantName = applicant?.name?.ifBlank { applicant.email } ?: "Unknown Applicant",
                applicantEmail = applicant?.email ?: "",
                kitchenName = application.kitchenName,
                neighborhoodArea = application.neighborhoodArea,
                primaryCategory = application.primaryCategory,
                status = application.status,
                submittedAt = application.createdAt,
                reviewedByAdminId = application.reviewedByAdminId,
                reviewedByAdminName = reviewer?.name?.ifBlank { reviewer.email },
                reviewedAt = application.reviewedAt
            )
    }
}
