package com.tab5a.backend.identity.service

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserRecord
import com.tab5a.backend.identity.dto.DeleteAccountResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class UserService(
    private val userRepository: UserRepository,
    private val firebaseAuth: FirebaseAuth
) {

    companion object {
        const val RESTORE_WINDOW_DAYS = 30L
    }

    @Transactional
    fun deleteMyAccount(userId: Long): DeleteAccountResponse {
        val user = userRepository.findById(userId).orElseThrow {
            ResponseStatusException(HttpStatus.NOT_FOUND, "User not found")
        }

        if (user.isDeleted) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Account is already deleted")
        }

        if (user.role == Role.ADMIN && userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) <= 1) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot delete the last remaining admin")
        }

        val now = Instant.now()
        user.deletedAt = now
        userRepository.save(user)


        val updateRequest = UserRecord.UpdateRequest(user.firebaseUid).setDisabled(true)
        firebaseAuth.updateUser(updateRequest)
        firebaseAuth.revokeRefreshTokens(user.firebaseUid)

        return DeleteAccountResponse(
            message = "Account scheduled for deletion. You can restore it within $RESTORE_WINDOW_DAYS days.",
            deletedAt = now,
            restoreUntil = now.plus(RESTORE_WINDOW_DAYS, ChronoUnit.DAYS)
        )
    }
}