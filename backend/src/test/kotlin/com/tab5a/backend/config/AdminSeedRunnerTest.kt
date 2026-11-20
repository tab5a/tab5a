package com.tab5a.backend.config

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserRecord
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.DefaultApplicationArguments
import java.util.Optional

// unit tests for AUTH-08 (seed the first admin)
class AdminSeedRunnerTest {

    private lateinit var userRepository: UserRepository
    private lateinit var firebaseAuth: FirebaseAuth
    private val args = DefaultApplicationArguments()

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        firebaseAuth = mockk()
    }

    private fun runner(email: String) =
        AdminSeedRunner(userRepository, firebaseAuth, email)

    private fun fakeFirebaseUser(uid: String = "admin-uid-123"): UserRecord {
        val record = mockk<UserRecord>()
        every { record.uid } returns uid
        return record
    }

    // 1. no admin yet → seeds one
    @Test
    fun `seeds admin when email is set and no active admin exists`() {
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 0
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } returns fakeFirebaseUser()
        every { userRepository.findByFirebaseUid("admin-uid-123") } returns Optional.empty()
        every { userRepository.findByEmail("admin@tab5a.com") } returns Optional.empty()
        every { userRepository.save(any()) } answers { firstArg() }

        runner("admin@tab5a.com").run(args)

        verify(exactly = 1) { userRepository.save(match { it.role == Role.ADMIN && it.email == "admin@tab5a.com" }) }
    }

    // 2. admin already exists → skips
    @Test
    fun `skips seeding when an active admin already exists`() {
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 1

        runner("admin@tab5a.com").run(args)

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { firebaseAuth.getUserByEmail(any()) }
    }

    // 3. email not configured → skips
    @Test
    fun `skips seeding when seed email is blank`() {
        runner("").run(args)

        verify(exactly = 0) { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(any()) }
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 4. Firebase has no account for this email → logs warning and skips
    @Test
    fun `skips seeding when Firebase account does not exist for the email`() {
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 0
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } throws mockk<FirebaseAuthException>()

        runner("admin@tab5a.com").run(args)

        verify(exactly = 0) { userRepository.save(any()) }
    }

    @Test
    fun `promotes existing Firebase user row to admin`() {
        val existing = User(firebaseUid = "admin-uid-123", email = "admin@tab5a.com", role = Role.CUSTOMER)
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 0
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } returns fakeFirebaseUser()
        every { userRepository.findByFirebaseUid("admin-uid-123") } returns Optional.of(existing)
        every { userRepository.save(any()) } answers { firstArg() }

        runner("admin@tab5a.com").run(args)

        verify(exactly = 1) { userRepository.save(match { it.role == Role.ADMIN && it.email == "admin@tab5a.com" }) }
    }

    @Test
    fun `promotes existing email row and synchronizes Firebase UID`() {
        val existing = User(
            firebaseUid = "admin-uid-123",
            email = "admin@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = true,
            deletedAt = java.time.Instant.now()
        )
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 0
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } returns fakeFirebaseUser()
        every { userRepository.findByFirebaseUid("admin-uid-123") } returns Optional.empty()
        every { userRepository.findByEmail("admin@tab5a.com") } returns Optional.of(existing)
        every { userRepository.save(any()) } answers { firstArg() }

        runner("admin@tab5a.com").run(args)

        verify(exactly = 1) {
            userRepository.save(match {
                it.role == Role.ADMIN &&
                    it.firebaseUid == "admin-uid-123" &&
                    !it.isBanned &&
                    it.deletedAt == null &&
                    it.lockUntil == null
            })
        }
    }
}
