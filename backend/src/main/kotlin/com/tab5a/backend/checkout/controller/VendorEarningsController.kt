package com.tab5a.backend.checkout.controller

import com.tab5a.backend.checkout.dto.VendorEarningsSummaryResponse
import com.tab5a.backend.checkout.service.VendorEarningsService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/vendor/earnings")
@PreAuthorize("hasRole('VENDOR')")
class VendorEarningsController(
    private val vendorEarningsService: VendorEarningsService
) {

    @GetMapping("/summary")
    fun getSummary(
        @CurrentUser currentUser: AuthenticatedUser
    ): ResponseEntity<VendorEarningsSummaryResponse> {
        val vendorId = currentUser.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated vendor userId is missing")
        return ResponseEntity.ok(vendorEarningsService.getSummary(vendorId))
    }
}
