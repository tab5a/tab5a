package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.dto.AdminIdentityResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException

@Service
class AdminIdentityService(private val userRepository: UserRepository) {

    @Transactional(readOnly = true)
    fun getCurrentAdmin(userId: Long): AdminIdentityResponse {
        val user = userRepository.findById(userId).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "Admin account not found")
        }

        if (user.role != Role.ADMIN) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required")
        }

        return AdminIdentityResponse.from(user)
    }
}
