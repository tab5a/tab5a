package com.tab5a.backend.identity.dto

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import java.time.Instant

/** Public identity details for the currently authenticated platform administrator. */
data class AdminIdentityResponse(
    val id: Long,
    val adminCode: String,
    val name: String,
    val email: String,
    val role: Role,
    val createdAt: Instant
) {
    companion object {
        fun from(user: User): AdminIdentityResponse {
            require(user.role == Role.ADMIN) { "Only administrators have an admin identity" }

            return AdminIdentityResponse(
                id = user.id,
                adminCode = "ADM-${user.id.toString().padStart(6, '0')}",
                name = user.name,
                email = user.email,
                role = user.role,
                createdAt = user.createdAt
            )
        }
    }
}
