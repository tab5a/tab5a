package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

// auth-06: creates the user record the first time a Firebase user logs in.
// the token is already verified by FirebaseTokenFilter, so the service works from its principal.
@Service
class UserSyncService(private val userRepository: UserRepository) {

    data class SyncResult(val user: User, val created: Boolean, val emailVerified: Boolean)

    companion object {
        const val MAX_NAME_LENGTH = 100
        const val DEFAULT_NAME = "Customer"
    }

    // idempotent: an existing user is returned unchanged, a new one is created as CUSTOMER
    fun sync(principal: AuthenticatedUser, requestedName: String?): SyncResult {
        val emailVerified = principal.emailVerified

        val existing = userRepository.findByFirebaseUid(principal.uid).orElse(null)
        if (existing != null) {
            return SyncResult(existing, created = false, emailVerified = emailVerified)
        }

        val email = principal.email?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Firebase account has no email")

        // the email is unique: another account already owns it
        if (userRepository.existsByEmail(email)) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered")
        }

        val newUser = User(
            firebaseUid = principal.uid,
            email = email,
            role = Role.CUSTOMER,
            name = resolveName(requestedName, principal.name)
        )

        return try {
            SyncResult(userRepository.save(newUser), created = true, emailVerified = emailVerified)
        } catch (ex: DataIntegrityViolationException) {
            // two requests raced (e.g. a retry): the other one won, so return its record
            val winner = userRepository.findByFirebaseUid(principal.uid).orElse(null)
                ?: throw ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered")
            SyncResult(winner, created = false, emailVerified = emailVerified)
        }
    }

    // name from the sign-up form first, then the Google profile, then a neutral default
    private fun resolveName(requested: String?, tokenName: String?): String =
        listOf(requested, tokenName)
            .mapNotNull { it?.trim()?.takeIf { n -> n.isNotEmpty() } }
            .firstOrNull()
            ?.take(MAX_NAME_LENGTH)
            ?: DEFAULT_NAME
}
