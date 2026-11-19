package com.tab5a.backend.identity.controller

import com.tab5a.backend.identity.dto.AuthSyncRequest
import com.tab5a.backend.identity.dto.AuthSyncResponse
import com.tab5a.backend.identity.service.UserSyncService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.CurrentUser
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

// controller: auth-06 first-login user creation
@RestController
@RequestMapping("/api/auth")
class AuthController(private val userSyncService: UserSyncService) {

    // 201 when the user record was just created, 200 when it already existed
    @PostMapping("/sync")
    fun sync(
        @CurrentUser principal: AuthenticatedUser,
        @Valid @RequestBody(required = false) request: AuthSyncRequest?
    ): ResponseEntity<AuthSyncResponse> {
        val result = userSyncService.sync(principal, request?.name)
        val status = if (result.created) HttpStatus.CREATED else HttpStatus.OK
        return ResponseEntity.status(status).body(AuthSyncResponse.from(result.user, result.emailVerified))
    }
}
