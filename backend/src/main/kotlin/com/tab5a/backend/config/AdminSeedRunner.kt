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
 * no admin exists in MySQL yet, it looks up the Firebase account for that
 * email and inserts a row with role=ADMIN.
 *
 * Safe to run on every restart: skips when an admin already exists.
 */
@Component
class AdminSeedRunner(
    private val userRepository: UserRepository,
    private val firebaseAuth: FirebaseAuth,
    @Value("\${app.admin.seed-email:}") private val seedEmail: String
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(AdminSeedRunner::class.java)

    override fun run(args: ApplicationArguments) {
        // Skip if no email was configured
        if (seedEmail.isBlank()) {
            log.info("AdminSeedRunner: INITIAL_ADMIN_EMAIL not set — skipping")
            return
        }

        // Skip if an admin already exists (safe to restart)
        if (userRepository.existsByRole(Role.ADMIN)) {
            log.info("AdminSeedRunner: admin already exists — skipping")
            return
        }

        // Look up the Firebase account for this email
        val firebaseUser = try {
            firebaseAuth.getUserByEmail(seedEmail)
        } catch (ex: FirebaseAuthException) {
            log.warn("AdminSeedRunner: no Firebase account found for '$seedEmail' — create it in Firebase Console first")
            return
        }

        // Insert the admin row in MySQL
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
