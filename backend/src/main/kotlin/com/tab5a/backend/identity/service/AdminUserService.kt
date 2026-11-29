package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

// service implementation for admin user management (auth-10 & auth-11)
@Service
class AdminUserService(private val userRepository: UserRepository) {

    @Transactional(readOnly = true)
    fun getAdmin(adminId: Long): UserResponse {
        val admin = userRepository.findById(adminId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Admin not found with id: $adminId") }

        if (admin.role != Role.ADMIN) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "User is not an admin")
        }

        if (admin.isBanned || admin.isDeleted) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Banned or deleted admins cannot retrieve their identity")
        }

        return UserResponse.from(admin)
    }

    @Transactional
    @JvmOverloads
    fun setUserBanStatus(userId: Long, isBanned: Boolean, actingAdminId: Long? = null): UserResponse {
        // prevent admin self-banning (AUTH-11 review feedback)
        if (isBanned && actingAdminId != null && actingAdminId == userId) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Admins cannot ban their own account")
        }

        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: $userId") }

        user.isBanned = isBanned
        val updatedUser = userRepository.save(user)
        return UserResponse.from(updatedUser)
    }

    // auth-10: demote an admin back to customer
    @Transactional
    @JvmOverloads
    fun demoteAdmin(userId: Long, actingAdminId: Long): UserResponse {
        if (actingAdminId != null && actingAdminId == userId) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Admins cannot demote their own account")
        }

        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: $userId") }

        if (user.role != Role.ADMIN) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "User is not an admin")
        }

        if (userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) <= 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot demote the last remaining admin")
        }

        user.role = Role.CUSTOMER
        val updatedUser = userRepository.save(user)
        return UserResponse.from(updatedUser)
    }
}
