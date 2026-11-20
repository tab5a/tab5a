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
    fun `seeds admin when email is set and no admin exists`() {
        every { userRepository.existsByRole(Role.ADMIN) } returns false
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } returns fakeFirebaseUser()
        every { userRepository.save(any()) } answers { firstArg() }

        runner("admin@tab5a.com").run(args)

        verify(exactly = 1) { userRepository.save(match { it.role == Role.ADMIN && it.email == "admin@tab5a.com" }) }
    }

    // 2. admin already exists → skips
    @Test
    fun `skips seeding when an admin already exists`() {
        every { userRepository.existsByRole(Role.ADMIN) } returns true

        runner("admin@tab5a.com").run(args)

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { firebaseAuth.getUserByEmail(any()) }
    }

    // 3. email not configured → skips
    @Test
    fun `skips seeding when seed email is blank`() {
        runner("").run(args)

        verify(exactly = 0) { userRepository.existsByRole(any()) }
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 4. Firebase has no account for this email → logs warning and skips
    @Test
    fun `skips seeding when Firebase account does not exist for the email`() {
        every { userRepository.existsByRole(Role.ADMIN) } returns false
        every { firebaseAuth.getUserByEmail("admin@tab5a.com") } throws mockk<FirebaseAuthException>()

        runner("admin@tab5a.com").run(args)

        verify(exactly = 0) { userRepository.save(any()) }
    }
}
