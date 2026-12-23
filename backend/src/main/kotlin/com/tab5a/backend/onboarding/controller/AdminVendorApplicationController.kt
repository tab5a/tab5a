package com.tab5a.backend.onboarding.controller

import com.tab5a.backend.onboarding.dto.AdminVendorApplicationDetailDto
import com.tab5a.backend.onboarding.dto.AdminVendorApplicationPageResponse
import com.tab5a.backend.onboarding.dto.VendorApplicationDecisionRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.service.AdminVendorApplicationService
import com.tab5a.backend.onboarding.service.VendorKycService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.http.CacheControl
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

// controller: admin vendor onboarding review queue & decision endpoints (VEND-04, ADM-04, ADM-05)
@RestController
@RequestMapping("/api/admin/vendor-applications")
@PreAuthorize("hasRole('ADMIN')")
class AdminVendorApplicationController(
    private val adminVendorApplicationService: AdminVendorApplicationService,
    private val vendorKycService: VendorKycService
) {

    // vend-04 (TAB-56): paginated & filterable review queue with status tab counts
    @GetMapping
    fun listApplications(
        @RequestParam(required = false) status: VendorApplicationStatus? = null,
        @RequestParam(required = false) neighborhood: String? = null,
        @RequestParam(required = false) category: CulinaryCategory? = null,
        @RequestParam(required = false) search: String? = null,
        @PageableDefault(size = 20, sort = ["createdAt"], direction = Sort.Direction.DESC) pageable: Pageable
    ): ResponseEntity<AdminVendorApplicationPageResponse> {
        val page = adminVendorApplicationService.listApplications(
            status = status,
            neighborhood = neighborhood,
            category = category,
            search = search,
            pageable = pageable
        )
        return ResponseEntity.ok(page)
    }

    // vend-04 (TAB-56): full application details including private exactAddress
    @GetMapping("/{id}")
    fun getApplicationDetail(
        @PathVariable id: Long
    ): ResponseEntity<AdminVendorApplicationDetailDto> {
        val detail = adminVendorApplicationService.getApplicationDetail(id)
        return ResponseEntity.ok(detail)
    }

    // Stream a private KYC document from MinIO/S3 (admin-only, never cached on disk/proxies)
    @GetMapping("/{id}/documents/{type}")
    fun getApplicationDocument(
        @PathVariable id: Long,
        @PathVariable type: KycDocumentType,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<ByteArray> {
        val actingAdminId = requireAdminId(currentUser)
        val content = vendorKycService.getApplicationDocumentForAdmin(id, type, actingAdminId)
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore().cachePrivate())
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType(content.contentType))
            .body(content.bytes)
    }

    // adm-05 (TAB-60) & adm-04 (TAB-61): approve or reject (with mandatory reason) a PENDING application
    @PutMapping("/{id}/decision")
    fun decideApplication(
        @PathVariable id: Long,
        @Valid @RequestBody request: VendorApplicationDecisionRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<AdminVendorApplicationDetailDto> {
        val actingAdminId = requireAdminId(currentUser)
        val updated = adminVendorApplicationService.decideApplication(id, request, actingAdminId)
        return ResponseEntity.ok(updated)
    }

    private fun requireAdminId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}