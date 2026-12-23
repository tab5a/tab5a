package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.dto.AdminUserDirectoryItem
import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

// service implementation for admin user management (auth-10 & auth-11)
@Service
class AdminUserService(private val userRepository: UserRepository, private val auditLogService: AuditLogService) {

    @Transactional(readOnly = true)
    fun listUsers(search: String?, isBanned: Boolean?, pageable: Pageable): Page<AdminUserDirectoryItem> {
        val normalizedSearch = search?.trim()?.takeIf { it.isNotEmpty() }
        return userRepository.searchAdminDirectory(normalizedSearch, isBanned, pageable)
            .map(AdminUserDirectoryItem::from)
    }

    @Transactional
    fun setUserBanStatus(userId: Long, isBanned: Boolean, actingAdminId: Long): UserResponse {
        // prevent admin self-banning (AUTH-11 review feedback)
        if (isBanned  && actingAdminId == userId) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Admins cannot ban their own account")
        }

        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: $userId") }

        if (
            isBanned && !user.isBanned && !user.isDeleted && user.role == Role.ADMIN &&
            userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) <= 1
        ) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot ban the last remaining admin")
        }

        user.isBanned = isBanned
        val updatedUser = userRepository.save(user)
        val action = if (isBanned) AuditAction.USER_DISABLED else AuditAction.USER_ENABLED
        auditLogService.record(
            actorId = actingAdminId,
            action = action,
            targetUserId = userId
        )
        return UserResponse.from(updatedUser)
    }

    // auth-10: demote an admin back to customer
    @Transactional
    fun demoteAdmin(userId: Long, actingAdminId: Long): UserResponse {
        if (actingAdminId == userId) {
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
        auditLogService.record(
            actorId = actingAdminId,
            action = AuditAction.USER_DEMOTED,
            targetUserId = userId
        )
        return UserResponse.from(updatedUser)
    }

    // auth-9: Promote an admin back to customer
    @Transactional
    fun promoteToAdmin(userId: Long, actingAdminId: Long): UserResponse {
        if (actingAdminId == userId) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Admins cannot promote their own account")
        }

        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: $userId") }

        if (user.isBanned || user.isDeleted) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot promote a banned or deleted user")
        }
        if (user.role != Role.CUSTOMER) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Only customers can be promoted to admin")
        }

        user.role = Role.ADMIN
        val updatedUser = userRepository.save(user)
        auditLogService.record(
            actorId = actingAdminId,
            action = AuditAction.USER_PROMOTED,
            targetUserId = userId
        )
        return UserResponse.from(updatedUser)
    }
}
