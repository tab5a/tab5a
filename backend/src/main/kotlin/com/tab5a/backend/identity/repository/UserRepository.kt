package com.tab5a.backend.identity.repository

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface UserRepository : JpaRepository<User, Long> {
    fun findByFirebaseUid(firebaseUid: String): Optional<User>
    fun existsByEmail(email: String): Boolean
    fun countByRoleAndIsBannedFalseAndDeletedAtIsNull(role: Role): Long
    fun existsByRole(role: Role): Boolean  // AUTH-08: check if any admin already exists
}