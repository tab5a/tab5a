package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.service.AdminUserService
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
@RequestMapping("/api/admin")
class AdminIdentityController(private val adminUserService: AdminUserService) {

    @GetMapping("/me")
    @PreAuthorize("hasRole('ADMIN')")
    fun getCurrentAdmin(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<UserResponse> {
        val adminId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        return ResponseEntity.ok(adminUserService.getAdmin(adminId))
    }
}
