package com.tab5a.backend.security

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import org.springframework.security.core.annotation.AuthenticationPrincipal

data class AuthenticatedUser(
    val uid: String,
    val email: String?,
    val userId: Long? = null,
    val role: Role? = null,
    val user: User? = null,
    val emailVerified: Boolean = false,
    val name: String? = null
)

@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
@AuthenticationPrincipal
annotation class CurrentUser