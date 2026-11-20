package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.DeleteAccountResponse
import com.tab5a.backend.identity.service.UserService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
@RequestMapping("/api/users")
class UserController(
    private val userService: UserService
) {

    @DeleteMapping("/me")
    fun deleteMyAccount(
        @CurrentUser currentUser: AuthenticatedUser? = null
    ): ResponseEntity<DeleteAccountResponse> {
        val userId = currentUser?.userId
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not authenticated")

        val response = userService.deleteMyAccount(userId)
        return ResponseEntity.ok(response)
    }
}