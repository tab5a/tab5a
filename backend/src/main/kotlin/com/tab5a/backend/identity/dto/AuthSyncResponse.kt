package com.tab5a.backend.identity.dto

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User

// response of POST /api/auth/sync (matches the mobile AuthSyncResponse)
data class AuthSyncResponse(
    val userId: Long,
    val firebaseUid: String,
    val name: String,
    val email: String,
    val role: Role,
    val emailVerified: Boolean
) {
    companion object {
        fun from(user: User, emailVerified: Boolean): AuthSyncResponse = AuthSyncResponse(
            userId = user.id,
            firebaseUid = user.firebaseUid,
            name = user.name,
            email = user.email,
            role = user.role,
            emailVerified = emailVerified
        )
    }
}
