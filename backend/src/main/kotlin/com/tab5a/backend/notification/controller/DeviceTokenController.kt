package com.tab5a.backend.notification.controller

import com.tab5a.backend.notification.service.DeviceTokenService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

data class DeviceTokenRequest(val token: String? = null)

/** This device's FCM token (ORD-06, TAB-326), for customers and vendors alike. */
@RestController
@RequestMapping("/api/users/me/device-token")
@PreAuthorize("isAuthenticated()")
class DeviceTokenController(
    private val deviceTokenService: DeviceTokenService
) {

    @PutMapping
    fun register(
        @RequestBody request: DeviceTokenRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        deviceTokenService.register(requireUserId(currentUser), request.token)
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping
    fun unregister(
        @RequestBody request: DeviceTokenRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        deviceTokenService.unregister(requireUserId(currentUser), request.token)
        return ResponseEntity.noContent().build()
    }

    private fun requireUserId(currentUser: AuthenticatedUser?): Long =
        currentUser?.userId ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
}
