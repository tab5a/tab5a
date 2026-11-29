package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.Optional

// unit tests for admin user service
class AdminUserServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var adminUserService: AdminUserService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        adminUserService = AdminUserService(userRepository)
    }

    @Test
    fun `should return current admin with unique database id`() {
        val admin = User(id = 42L, firebaseUid = "admin_uid_42", email = "admin@tab5a.com", role = Role.ADMIN)
        every { userRepository.findById(42L) } returns Optional.of(admin)

        val response = adminUserService.getAdmin(42L)

        assertEquals(42L, response.id)
        assertEquals(Role.ADMIN, response.role)
        assertEquals("admin@tab5a.com", response.email)
        verify(exactly = 1) { userRepository.findById(42L) }
    }

    @Test
    fun `should return 404 when current admin record is missing`() {
        every { userRepository.findById(404L) } returns Optional.empty()

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.getAdmin(404L)
        }

        assertEquals(HttpStatus.NOT_FOUND, exception.statusCode)
    }

    @Test
    fun `should forbid current identity lookup when user is no longer an admin`() {
        val customer = User(id = 5L, firebaseUid = "uid_5", email = "customer@tab5a.com", role = Role.CUSTOMER)
        every { userRepository.findById(5L) } returns Optional.of(customer)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.getAdmin(5L)
        }

        assertEquals(HttpStatus.FORBIDDEN, exception.statusCode)
    }

    @Test
    fun `should forbid current identity lookup for banned admin`() {
        val bannedAdmin = User(
            id = 6L,
            firebaseUid = "uid_6",
            email = "banned-admin@tab5a.com",
            role = Role.ADMIN,
            isBanned = true
        )
        every { userRepository.findById(6L) } returns Optional.of(bannedAdmin)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.getAdmin(6L)
        }

        assertEquals(HttpStatus.FORBIDDEN, exception.statusCode)
    }

    @Test
    fun `should forbid current identity lookup for deleted admin`() {
        val deletedAdmin = User(
            id = 7L,
            firebaseUid = "uid_7",
            email = "deleted-admin@tab5a.com",
            role = Role.ADMIN,
            deletedAt = java.time.Instant.now()
        )
        every { userRepository.findById(7L) } returns Optional.of(deletedAdmin)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.getAdmin(7L)
        }

        assertEquals(HttpStatus.FORBIDDEN, exception.statusCode)
    }

    // 1. should ban user successfully
    @Test
    fun `should set isBanned to true when banning user`() {
        val user = User(id = 1L, firebaseUid = "uid_1", email = "test@tab5a.com", role = Role.CUSTOMER, isBanned = false)
        every { userRepository.findById(1L) } returns Optional.of(user)
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.setUserBanStatus(1L, true)

        assertTrue(response.isBanned)
        assertEquals(1L, response.id)
        verify(exactly = 1) { userRepository.save(match { it.isBanned }) }
    }

    // 2. should unban user successfully
    @Test
    fun `should set isBanned to false when unbanning user`() {
        val user = User(id = 2L, firebaseUid = "uid_2", email = "banned@tab5a.com", role = Role.CUSTOMER, isBanned = true)
        every { userRepository.findById(2L) } returns Optional.of(user)
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.setUserBanStatus(2L, false)

        assertFalse(response.isBanned)
        assertEquals(2L, response.id)
        verify(exactly = 1) { userRepository.save(match { !it.isBanned }) }
    }

    // 3. should throw 404 when user is not found
    @Test
    fun `should throw 404 response status exception when user is not found`() {
        every { userRepository.findById(999L) } returns Optional.empty()

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.setUserBanStatus(999L, true)
        }

        assertEquals(HttpStatus.NOT_FOUND, exception.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 4. should throw 400 when admin attempts to ban themselves
    @Test
    fun `should throw 400 response status exception when admin attempts to ban themselves`() {
        val exception = assertThrows<ResponseStatusException> {
            adminUserService.setUserBanStatus(userId = 5L, isBanned = true, actingAdminId = 5L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Admins cannot ban their own account", exception.reason)
        verify(exactly = 0) { userRepository.findById(any()) }
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 5. should allow admin to ban another user when actingAdminId is provided
    @Test
    fun `should allow admin to ban another user when actingAdminId is different from target userId`() {
        val user = User(id = 1L, firebaseUid = "uid_1", email = "target@tab5a.com", role = Role.CUSTOMER, isBanned = false)
        every { userRepository.findById(1L) } returns Optional.of(user)
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.setUserBanStatus(userId = 1L, isBanned = true, actingAdminId = 5L)

        assertTrue(response.isBanned)
        assertEquals(1L, response.id)
        verify(exactly = 1) { userRepository.save(match { it.isBanned }) }
    }

    // --- AUTH-10: Demote Admin Tests ---

    // 6. should demote admin to customer successfully
    @Test
    fun `should demote admin to customer when multiple admins exist`() {
        val admin = User(id = 10L, firebaseUid = "uid_10", email = "admin2@tab5a.com", role = Role.ADMIN, isBanned = false)
        every { userRepository.findById(10L) } returns Optional.of(admin)
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 2L
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.demoteAdmin(userId = 10L, actingAdminId = 1L)

        assertEquals(Role.CUSTOMER, response.role)
        assertEquals(10L, response.id)
        verify(exactly = 1) { userRepository.save(match { it.role == Role.CUSTOMER }) }
    }

    // 7. should throw 400 when admin attempts to demote themselves
    @Test
    fun `should throw 400 when admin attempts to demote themselves`() {
        val exception = assertThrows<ResponseStatusException> {
            adminUserService.demoteAdmin(userId = 5L, actingAdminId = 5L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Admins cannot demote their own account", exception.reason)
        verify(exactly = 0) { userRepository.findById(any()) }
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 8. should throw 404 when target user does not exist
    @Test
    fun `should throw 404 when demoting a non-existent user`() {
        every { userRepository.findById(999L) } returns Optional.empty()

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.demoteAdmin(userId = 999L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.NOT_FOUND, exception.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 9. should throw 400 when target user is not an admin
    @Test
    fun `should throw 400 when target user is not an admin`() {
        val customer = User(id = 3L, firebaseUid = "uid_3", email = "cust@tab5a.com", role = Role.CUSTOMER, isBanned = false)
        every { userRepository.findById(3L) } returns Optional.of(customer)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.demoteAdmin(userId = 3L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("User is not an admin", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 10. should throw 400 when attempting to demote the last remaining admin
    @Test
    fun `should throw 400 when attempting to demote the last remaining admin`() {
        val lastAdmin = User(id = 2L, firebaseUid = "uid_2", email = "last@tab5a.com", role = Role.ADMIN, isBanned = false)
        every { userRepository.findById(2L) } returns Optional.of(lastAdmin)
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 1L

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.demoteAdmin(userId = 2L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Cannot demote the last remaining admin", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }
}
