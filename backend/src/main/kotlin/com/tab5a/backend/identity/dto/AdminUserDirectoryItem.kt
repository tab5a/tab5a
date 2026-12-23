package com.tab5a.backend.identity.dto

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import java.time.Instant

data class AdminUserDirectoryItem(
    val id: Long,
    val name: String,
    val email: String,
    val role: Role,
    val isBanned: Boolean,
    val isDeleted: Boolean,
    val createdAt: Instant
) {
    companion object {
        fun from(user: User) = AdminUserDirectoryItem(
            id = user.id,
            name = user.name,
            email = user.email,
            role = user.role,
            isBanned = user.isBanned,
            isDeleted = user.isDeleted,
            createdAt = user.createdAt
        )
    }
}
