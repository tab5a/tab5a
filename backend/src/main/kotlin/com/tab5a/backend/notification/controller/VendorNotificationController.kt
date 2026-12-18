package com.tab5a.backend.notification.controller

import com.tab5a.backend.notification.dto.VendorNotificationPageResponse
import com.tab5a.backend.notification.service.VendorNotificationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/vendor/notifications")
@PreAuthorize("hasRole('VENDOR')")
class VendorNotificationController(
    private val vendorNotificationService: VendorNotificationService
) {
    @GetMapping
    fun listNotifications(
        @CurrentUser currentUser: AuthenticatedUser? = null,
        @PageableDefault(size = 20, sort = ["createdAt", "id"], direction = Sort.Direction.DESC)
        pageable: Pageable
    ): ResponseEntity<VendorNotificationPageResponse> {
        val vendorId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        return ResponseEntity.ok(vendorNotificationService.listForVendor(vendorId, pageable))
    }
}
