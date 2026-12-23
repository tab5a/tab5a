package com.tab5a.mobile.data.repository

import com.tab5a.mobile.core.network.AdminVendorApplicationDetailDto
import com.tab5a.mobile.core.network.AdminVendorApplicationPageResponseDto
import com.tab5a.mobile.core.network.AdminVendorApplicationsApi
import com.tab5a.mobile.core.network.VendorApplicationDecisionRequestDto

open class AdminVendorApplicationsRepository(
    private val api: AdminVendorApplicationsApi
) {
    // vend-04: paginated and filtered admin review queue
    open suspend fun listApplications(
        status: String? = null,
        neighborhood: String? = null,
        category: String? = null,
        search: String? = null,
        page: Int = 0,
        size: Int = 20
    ): AdminVendorApplicationPageResponseDto {
        val response = api.listApplications(
            status = status,
            neighborhood = neighborhood?.takeIf { it.isNotBlank() },
            category = category?.takeIf { it.isNotBlank() },
            search = search?.takeIf { it.isNotBlank() },
            page = page,
            size = size
        )
        if (response.isSuccessful) {
            return response.body() ?: AdminVendorApplicationPageResponseDto()
        }
        val err = parseApiError(response, "Failed to load vendor applications")
        val friendly = if (err.statusCode == 403) {
            "Admin access is required to view vendor applications."
        } else {
            err.message
        }
        throw OnboardingApiException(err.statusCode, friendly, err.fieldErrors)
    }

    // vend-04: fetch full application detail including private exactAddress
    open suspend fun getApplicationDetail(applicationId: Long): AdminVendorApplicationDetailDto {
        val response = api.getApplicationDetail(applicationId)
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        val err = parseApiError(response, "Failed to load application details")
        val friendly = when (err.statusCode) {
            403 -> "Admin access is required to inspect application details."
            404 -> "Vendor application not found."
            else -> err.message
        }
        throw OnboardingApiException(err.statusCode, friendly, err.fieldErrors)
    }

    // adm-04 & adm-05: approve or reject a PENDING application
    open suspend fun decideApplication(
        applicationId: Long,
        decision: String,
        reason: String? = null
    ): AdminVendorApplicationDetailDto {
        val response = api.decideApplication(
            id = applicationId,
            request = VendorApplicationDecisionRequestDto(
                decision = decision,
                reason = reason?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        if (response.isSuccessful) {
            return response.body()
                ?: throw OnboardingApiException(response.code(), "Empty response from server")
        }
        val err = parseApiError(response, "Failed to submit decision")
        val friendly = when (err.statusCode) {
            403 -> "Admin access is required to review applications."
            404 -> "Vendor application not found."
            409 -> "This application has already been decided or cannot be updated."
            else -> err.message
        }
        throw OnboardingApiException(err.statusCode, friendly, err.fieldErrors)
    }
}