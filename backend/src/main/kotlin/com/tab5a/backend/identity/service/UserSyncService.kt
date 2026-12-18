package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import org.slf4j.LoggerFactory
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

    private val log = LoggerFactory.getLogger(UserSyncService::class.java)

    // idempotent: an existing user is returned unchanged, a new one is created as CUSTOMER.
    // if a verified Firebase account (e.g. Google Sign-In or verified email) matches an active
    // row with a stale firebaseUid (e.g. recreated Firebase account), relink the UID while
    // preserving the existing user's id and role.
    fun sync(principal: AuthenticatedUser, requestedName: String?): SyncResult {
        val emailVerified = principal.emailVerified

        val existing = userRepository.findByFirebaseUid(principal.uid).orElse(null)
        if (existing != null) {
            return SyncResult(existing, created = false, emailVerified = emailVerified)
        }

        val email = principal.email?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Firebase account has no email")

        val existingByEmail = userRepository.findByEmailIgnoreCase(email).orElse(null)
        if (existingByEmail != null) {
            if (emailVerified && !existingByEmail.isBanned && !existingByEmail.isDeleted) {
                log.info(
                    "UserSyncService: relinking verified user id={} ({}) from stale firebaseUid to {}",
                    existingByEmail.id,
                    email,
                    principal.uid
                )
                existingByEmail.firebaseUid = principal.uid
                return SyncResult(userRepository.save(existingByEmail), created = false, emailVerified = true)
            }
            // the email is owned by another (or restricted) account and cannot be claimed unverified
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
        listOf(requested, tokenName).firstNotNullOfOrNull { it?.trim()?.takeIf { n -> n.isNotEmpty() } }
            ?.take(MAX_NAME_LENGTH)
            ?: DEFAULT_NAME
}
