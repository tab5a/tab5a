package com.tab5a.backend.identity.dto

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User

// sanitized user response (no sensitive fields)
data class UserResponse(
    val id: Long,
    val firebaseUid: String,
    val email: String,
    val role: Role,
    val isBanned: Boolean
) {
    companion object {
        fun from(user: User): UserResponse = UserResponse(
            id = user.id,
            firebaseUid = user.firebaseUid,
            email = user.email,
            role = user.role,
            isBanned = user.isBanned
        )
    }
}
