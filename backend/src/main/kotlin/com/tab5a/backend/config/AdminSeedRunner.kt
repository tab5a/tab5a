package com.tab5a.backend.config

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component

/**
 * AUTH-08: Seeds the first admin user on startup.
 *
 * Reads INITIAL_ADMIN_EMAIL from the environment. If the email is set and
 * no active, non-deleted admin exists in MySQL, it looks up the Firebase
 * account for that email and promotes or creates a row with role=ADMIN.
 */
@Component
class AdminSeedRunner(
    private val userRepository: UserRepository,
    private val firebaseAuth: FirebaseAuth,
    @Value("\${app.admin.seed-email:}") private val seedEmail: String
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(AdminSeedRunner::class.java)

    override fun run(args: ApplicationArguments) {
        if (seedEmail.isBlank()) {
            log.info("AdminSeedRunner: INITIAL_ADMIN_EMAIL not set — skipping")
            return
        }

        val activeAdminCount = userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN)
        if (activeAdminCount > 0) {
            log.info("AdminSeedRunner: active admin already exists — skipping")
            return
        }

        val firebaseUser = try {
            firebaseAuth.getUserByEmail(seedEmail)
        } catch (ex: FirebaseAuthException) {
            log.warn("AdminSeedRunner: no Firebase account found for '$seedEmail' — create it in Firebase Console first")
            return
        }

        val existingUser = userRepository.findByFirebaseUid(firebaseUser.uid)
            .orElseGet {
                userRepository.findByEmail(seedEmail).orElse(null)
            }

        if (existingUser != null) {
            existingUser.role = Role.ADMIN
            existingUser.firebaseUid = firebaseUser.uid
            existingUser.isBanned = false
            existingUser.deletedAt = null
            existingUser.lockUntil = null
            userRepository.save(existingUser)
            log.info("AdminSeedRunner: promoted existing user '{}' to admin (uid={})", seedEmail, firebaseUser.uid)
            return
        }

        val admin = User(
            firebaseUid = firebaseUser.uid,
            email = seedEmail,
            role = Role.ADMIN,
            name = "Admin"
        )
        userRepository.save(admin)
        log.info("AdminSeedRunner: seeded admin '{}' (uid={})", seedEmail, firebaseUser.uid)
    }
}
