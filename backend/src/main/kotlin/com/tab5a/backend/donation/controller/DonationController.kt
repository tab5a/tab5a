package com.tab5a.backend.donation.controller

import com.tab5a.backend.donation.dto.CharityPartnerResponse
import com.tab5a.backend.donation.dto.DonationBatchResponse
import com.tab5a.backend.donation.dto.DonationImpactResponse
import com.tab5a.backend.donation.dto.DonationPageResponse
import com.tab5a.backend.donation.dto.SaveDonationRequest
import com.tab5a.backend.donation.service.DonationService
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.menu.dto.ImageValidationResponse
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/vendor")
@PreAuthorize("hasRole('VENDOR')")
class DonationController(
    private val donationService: DonationService,
    private val imageValidationService: ImageValidationService
) {
    @GetMapping("/donations")
    fun listDonations(
        @RequestParam(defaultValue = "ACTIVE") statusGroup: String,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationPageResponse> =
        ResponseEntity.ok(donationService.listDonations(requireUserId(currentUser), statusGroup, page, size))

    @GetMapping("/donations/impact")
    fun getImpact(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationImpactResponse> =
        ResponseEntity.ok(donationService.getImpact(requireUserId(currentUser)))

    @GetMapping("/charity-partners")
    fun listCharityPartners(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<List<CharityPartnerResponse>> =
        ResponseEntity.ok(donationService.listCharityPartners(requireUserId(currentUser)))

    @PostMapping("/donations")
    fun createDonation(
        @Valid @RequestBody request: SaveDonationRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationBatchResponse> =
        ResponseEntity.status(HttpStatus.CREATED)
            .body(donationService.createDonation(requireUserId(currentUser), request))

    @PutMapping("/donations/{id}")
    fun updateDonation(
        @PathVariable id: Long,
        @Valid @RequestBody request: SaveDonationRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationBatchResponse> =
        ResponseEntity.ok(donationService.updateDonation(requireUserId(currentUser), id, request))

    @PostMapping("/donations/{id}/photo", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun uploadPhoto(
        @PathVariable id: Long,
        @RequestParam("file") file: MultipartFile,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<ImageValidationResponse> {
        val vendorId = requireUserId(currentUser)
        val validated = imageValidationService.validate(file)
        val urls = donationService.uploadPhoto(vendorId, id, validated)
        return ResponseEntity.ok(
            ImageValidationResponse(
                message = "Donation photo uploaded successfully",
                imageUrl = urls.imageUrl,
                thumbnailUrl = urls.thumbnailUrl
            )
        )
    }

    @PostMapping("/donations/{id}/handover")
    fun markHandedOver(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationBatchResponse> =
        ResponseEntity.ok(donationService.markHandedOver(requireUserId(currentUser), id))

    @PostMapping("/donations/{id}/cancel")
    fun cancelDonation(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DonationBatchResponse> =
        ResponseEntity.ok(donationService.cancelDonation(requireUserId(currentUser), id))

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
