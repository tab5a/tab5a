package com.tab5a.backend.discovery.controller

import com.tab5a.backend.discovery.dto.UpdateKitchenHoursRequest
import com.tab5a.backend.discovery.dto.UpdateVendorKitchenSettingsRequest
import com.tab5a.backend.discovery.dto.VendorKitchenSettingsResponse
import com.tab5a.backend.discovery.service.VendorKitchenSettingsService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

// kit-06: vendor kitchen settings endpoints
@RestController
@RequestMapping("/api/vendor/kitchen")
@PreAuthorize("hasRole('VENDOR')")
class VendorKitchenSettingsController(
    private val settingsService: VendorKitchenSettingsService
) {

    @GetMapping
    fun getSettings(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorKitchenSettingsResponse> =
        ResponseEntity.ok(settingsService.getSettings(requireUserId(currentUser)))

    @PutMapping
    fun updateSettings(
        @RequestBody request: UpdateVendorKitchenSettingsRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorKitchenSettingsResponse> =
        ResponseEntity.ok(settingsService.updateSettings(requireUserId(currentUser), request))

    @PatchMapping("/hours")
    fun updateHours(
        @RequestBody request: UpdateKitchenHoursRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<VendorKitchenSettingsResponse> =
        ResponseEntity.ok(settingsService.updateHours(requireUserId(currentUser), request))

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
