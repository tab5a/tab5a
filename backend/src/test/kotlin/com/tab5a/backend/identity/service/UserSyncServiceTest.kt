package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Optional

// unit tests for auth-06 (create user record on first login)
class UserSyncServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var service: UserSyncService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        service = UserSyncService(userRepository)
    }

    private fun principal(
        uid: String = "uid-1",
        email: String? = "new@tab5a.com",
        name: String? = null,
        verified: Boolean = false
    ) = AuthenticatedUser(uid = uid, email = email, emailVerified = verified, name = name)

    private fun noUserYet(uid: String = "uid-1") {
        every { userRepository.findByFirebaseUid(uid) } returns Optional.empty()
    }

    // 1. first login creates a CUSTOMER user with the name from the request
    @Test
    fun `first login creates a customer user with the requested name`() {
        noUserYet()
        every { userRepository.findByEmailIgnoreCase("new@tab5a.com") } returns Optional.empty()
        every { userRepository.save(any()) } answers { firstArg() }

        val result = service.sync(principal(verified = false), "  Nour Ahmed ")

        assertTrue(result.created)
        assertFalse(result.emailVerified)
        assertEquals("uid-1", result.user.firebaseUid)
        assertEquals("new@tab5a.com", result.user.email)
        assertEquals("Nour Ahmed", result.user.name)
        assertEquals(Role.CUSTOMER, result.user.role)
        assertFalse(result.user.isBanned)
        verify(exactly = 1) { userRepository.save(any()) }
    }

    // 2. google login without a request name uses the google profile name
    @Test
    fun `uses the token name when the request has no name`() {
        noUserYet()
        every { userRepository.findByEmailIgnoreCase(any()) } returns Optional.empty()
        every { userRepository.save(any()) } answers { firstArg() }

        val result = service.sync(principal(name = "Google User", verified = true), null)

        assertEquals("Google User", result.user.name)
        assertTrue(result.emailVerified)
    }

    // 3. no name anywhere falls back to the neutral default
    @Test
    fun `falls back to the default name when no name is available`() {
        noUserYet()
        every { userRepository.findByEmailIgnoreCase(any()) } returns Optional.empty()
        every { userRepository.save(any()) } answers { firstArg() }

        val result = service.sync(principal(name = null), "   ")

        assertEquals("Customer", result.user.name)
    }

    // 4. a long name is cut to the column size
    @Test
    fun `truncates names longer than 100 characters`() {
        noUserYet()
        every { userRepository.findByEmailIgnoreCase(any()) } returns Optional.empty()
        every { userRepository.save(any()) } answers { firstArg() }

        val result = service.sync(principal(), "a".repeat(150))

        assertEquals(100, result.user.name.length)
    }

    // 5. second login is idempotent: no new row, role and name untouched
    @Test
    fun `existing user is returned unchanged without creating another one`() {
        val existing = User(id = 7L, firebaseUid = "uid-1", email = "new@tab5a.com", role = Role.VENDOR, name = "Old Name")
        every { userRepository.findByFirebaseUid("uid-1") } returns Optional.of(existing)

        val result = service.sync(principal(verified = true), "Another Name")

        assertFalse(result.created)
        assertTrue(result.emailVerified)
        assertEquals(7L, result.user.id)
        assertEquals("Old Name", result.user.name)
        assertEquals(Role.VENDOR, result.user.role)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 6. unverified email already used by a different firebase account
    @Test
    fun `email owned by another account returns 409`() {
        noUserYet()
        val other = User(id = 9L, firebaseUid = "old-uid", email = "new@tab5a.com", role = Role.VENDOR, name = "Old")
        every { userRepository.findByEmailIgnoreCase("new@tab5a.com") } returns Optional.of(other)

        val ex = assertThrows<ResponseStatusException> { service.sync(principal(verified = false), "Nour") }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 6b. verified email (e.g. Google Sign-In) relinks an active row with a stale firebaseUid
    @Test
    fun `verified email relinks active existing user and preserves role`() {
        noUserYet(uid = "new-uid")
        val existing = User(id = 1L, firebaseUid = "stale-uid", email = "new@tab5a.com", role = Role.VENDOR, name = "Mohamed")
        every { userRepository.findByEmailIgnoreCase("new@tab5a.com") } returns Optional.of(existing)
        every { userRepository.save(existing) } returns existing

        val result = service.sync(principal(uid = "new-uid", verified = true), "Mohamed")

        assertFalse(result.created)
        assertTrue(result.emailVerified)
        assertEquals(1L, result.user.id)
        assertEquals("new-uid", result.user.firebaseUid)
        assertEquals(Role.VENDOR, result.user.role)
        verify(exactly = 1) { userRepository.save(existing) }
    }

    // 6c. verified email never relinks a banned or deleted user
    @Test
    fun `verified email does not relink banned or deleted user`() {
        noUserYet(uid = "new-uid")
        val banned = User(id = 2L, firebaseUid = "old-uid", email = "banned@tab5a.com", isBanned = true)
        every { userRepository.findByEmailIgnoreCase("banned@tab5a.com") } returns Optional.of(banned)
        assertEquals(
            HttpStatus.CONFLICT,
            assertThrows<ResponseStatusException> {
                service.sync(principal(uid = "new-uid", email = "banned@tab5a.com", verified = true), null)
            }.statusCode
        )

        val deleted = User(id = 3L, firebaseUid = "old-uid-2", email = "del@tab5a.com", deletedAt = Instant.now())
        every { userRepository.findByEmailIgnoreCase("del@tab5a.com") } returns Optional.of(deleted)
        assertEquals(
            HttpStatus.CONFLICT,
            assertThrows<ResponseStatusException> {
                service.sync(principal(uid = "new-uid", email = "del@tab5a.com", verified = true), null)
            }.statusCode
        )
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 7. firebase account with no email cannot be stored
    @Test
    fun `principal without email returns 400`() {
        noUserYet()

        val ex = assertThrows<ResponseStatusException> { service.sync(principal(email = null), "Nour") }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 8. two requests racing: the loser returns the winner's record
    @Test
    fun `concurrent first logins return the already created user`() {
        val winner = User(id = 3L, firebaseUid = "uid-1", email = "new@tab5a.com", name = "Nour")
        every { userRepository.findByFirebaseUid("uid-1") } returnsMany
            listOf(Optional.empty(), Optional.of(winner))
        every { userRepository.findByEmailIgnoreCase(any()) } returns Optional.empty()
        every { userRepository.save(any()) } throws DataIntegrityViolationException("duplicate")

        val result = service.sync(principal(), "Nour")

        assertFalse(result.created)
        assertEquals(3L, result.user.id)
    }

    // 9. the race loser still fails when no record for this uid exists (email taken by someone else)
    @Test
    fun `integrity violation without a record for this uid returns 409`() {
        every { userRepository.findByFirebaseUid("uid-1") } returnsMany
            listOf(Optional.empty(), Optional.empty())
        every { userRepository.findByEmailIgnoreCase(any()) } returns Optional.empty()
        every { userRepository.save(any()) } throws DataIntegrityViolationException("duplicate email")

        val ex = assertThrows<ResponseStatusException> { service.sync(principal(), "Nour") }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
    }
}
