package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.AdminIdentityResponse
import com.tab5a.backend.identity.service.AdminIdentityService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/admin")
class AdminIdentityController(private val adminIdentityService: AdminIdentityService) {

    @GetMapping("/me")
    @PreAuthorize("hasRole('ADMIN')")
    fun getCurrentAdmin(
        @CurrentUser currentUser: AuthenticatedUser?
    ): AdminIdentityResponse {
        val userId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return adminIdentityService.getCurrentAdmin(userId)
    }
}
