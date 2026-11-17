package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.stereotype.Service

// service stub: logic will be implemented in next commit (tdd)
@Service
class AdminUserService(private val userRepository: UserRepository) {

    fun setUserBanStatus(userId: Long, isBanned: Boolean): UserResponse {
        // todo: implement ban/unban logic in next commit
        throw NotImplementedError("TODO: implement in next commit")
    }
}
