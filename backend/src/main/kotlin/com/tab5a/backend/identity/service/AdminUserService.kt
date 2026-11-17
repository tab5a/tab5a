package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

// service implementation for auth-11 (admin user ban / unban)
@Service
class AdminUserService(private val userRepository: UserRepository) {

    @Transactional
    fun setUserBanStatus(userId: Long, isBanned: Boolean): UserResponse {
        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found with id: $userId") }

        user.isBanned = isBanned
        val updatedUser = userRepository.save(user)
        return UserResponse.from(updatedUser)
    }
}
