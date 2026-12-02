package com.tab5a.backend.onboarding.controller

import com.tab5a.backend.onboarding.dto.SubmitVendorApplicationRequest
import com.tab5a.backend.onboarding.dto.VendorApplicationResponse
import com.tab5a.backend.onboarding.service.VendorApplicationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

// controller: applicant-facing vendor onboarding endpoints (VEND-01, VEND-03)
@RestController
@RequestMapping("/api/vendor-applications")
class VendorApplicationController(
    private val vendorApplicationService: VendorApplicationService
) {

    // vend-01 (TAB-53): submit a new vendor onboarding application (CUSTOMER only)
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    fun submitApplication(
        @Valid @RequestBody request: SubmitVendorApplicationRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorApplicationResponse> {
        val userId = requireUserId(currentUser)
        val created = vendorApplicationService.submitApplication(userId, request)
        return ResponseEntity.status(HttpStatus.CREATED).body(created)
    }

    // vend-03 (TAB-55): fetch the authenticated user's latest application status & rejection reason
    @GetMapping("/me")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    fun getMyLatestApplication(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorApplicationResponse> {
        val userId = requireUserId(currentUser)
        val application = vendorApplicationService.getMyLatestApplication(userId)
        return ResponseEntity.ok(application)
    }

    // vend-03 (TAB-55): withdraw a PENDING application owned by the authenticated user
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR')")
    fun withdrawApplication(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorApplicationResponse> {
        val userId = requireUserId(currentUser)
        val withdrawn = vendorApplicationService.withdrawApplication(userId, id)
        return ResponseEntity.ok(withdrawn)
    }

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}