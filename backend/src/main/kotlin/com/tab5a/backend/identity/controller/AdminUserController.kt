package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.UpdateUserStatusRequest
import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.service.AdminUserService
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*

// controller: admin user management endpoints
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController(private val adminUserService: AdminUserService) {

    // auth-11: toggle user ban status (admin only)
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    fun updateUserStatus(
        @PathVariable id: Long,
        @RequestBody request: UpdateUserStatusRequest
    ): ResponseEntity<UserResponse> {
        val response = adminUserService.setUserBanStatus(id, request.isBanned)
        return ResponseEntity.ok(response)
    }
}
