package com.tab5a.backend.menu.controller

import com.tab5a.backend.menu.dto.AdminMenuItemPageResponse
import com.tab5a.backend.menu.dto.AdminRemoveMenuItemRequest
import com.tab5a.backend.menu.service.AdminMenuModerationService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/admin/menu-items")
@PreAuthorize("hasRole('ADMIN')")
class AdminMenuModerationController(
    private val adminMenuModerationService: AdminMenuModerationService
) {
    @GetMapping
    fun listMenuItems(
        @RequestParam(required = false) search: String? = null,
        @PageableDefault(size = 20, sort = ["createdAt", "id"], direction = Sort.Direction.DESC)
        pageable: Pageable
    ): ResponseEntity<AdminMenuItemPageResponse> = ResponseEntity.ok(
        adminMenuModerationService.listActiveMenuItems(search, pageable)
    )

    @DeleteMapping("/{id}")
    fun removeMenuItem(
        @PathVariable id: Long,
        @Valid @RequestBody request: AdminRemoveMenuItemRequest,
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<Void> {
        val adminId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")
        adminMenuModerationService.removeMenuItem(id, adminId, request)
        return ResponseEntity.noContent().build()
    }
}
