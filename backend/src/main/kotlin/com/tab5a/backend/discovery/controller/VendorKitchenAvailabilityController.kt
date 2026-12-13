package com.tab5a.backend.discovery.controller

import com.tab5a.backend.discovery.dto.UpdateKitchenAvailabilityRequest
import com.tab5a.backend.discovery.dto.VendorKitchenAvailabilityResponse
import com.tab5a.backend.discovery.service.VendorKitchenAvailabilityService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

/** ORD-01 (TAB-297): the vendor's Open / Busy / Closed switch. */
@RestController
@RequestMapping("/api/vendor/kitchen/availability")
@PreAuthorize("hasRole('VENDOR')")
class VendorKitchenAvailabilityController(
    private val availabilityService: VendorKitchenAvailabilityService
) {

    @GetMapping
    fun getAvailability(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorKitchenAvailabilityResponse> =
        ResponseEntity.ok(availabilityService.getAvailability(requireUserId(currentUser)))

    @PatchMapping
    fun updateAvailability(
        @RequestBody request: UpdateKitchenAvailabilityRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorKitchenAvailabilityResponse> =
        ResponseEntity.ok(availabilityService.updateAvailability(requireUserId(currentUser), request))

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
