package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.UpdateUserStatusRequest
import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.service.AdminUserService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException

// controller: admin user management endpoints
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController(private val adminUserService: AdminUserService) {

    // auth-11: toggle user ban status (admin only)
    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    fun updateUserStatus(
        @PathVariable id: Long,
        @RequestBody request: UpdateUserStatusRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<UserResponse> {
        val actingAdminId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val response = adminUserService.setUserBanStatus(id, request.isBanned, actingAdminId)
        return ResponseEntity.ok(response)
    }

    // auth-10: demote an admin to customer (admin only)
    @PatchMapping("/{id}/demote")
    @PreAuthorize("hasRole('ADMIN')")
    fun demoteAdmin(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<UserResponse> {
        val actingAdminId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val response = adminUserService.demoteAdmin(id, actingAdminId)
        return ResponseEntity.ok(response)
    }

    // auth-9: promote an customer to admin(admin only)
    @PatchMapping("/{id}/promote")
    @PreAuthorize("hasRole('ADMIN')")
    open fun promoteToAdmin(
        @PathVariable id: Long,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<UserResponse>{
        val actingAdminId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val response = adminUserService.promoteToAdmin(id, actingAdminId)
        return ResponseEntity.ok(response)
    }

}