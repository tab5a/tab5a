package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Optional

// unit tests for admin user service
class AdminUserServiceTest {

    private lateinit var userRepository: UserRepository
    private lateinit var auditLogService: AuditLogService
    private lateinit var adminUserService: AdminUserService

    @BeforeEach
    fun setUp() {
        userRepository = mockk()
        auditLogService = mockk(relaxed = true)
        adminUserService = AdminUserService(userRepository, auditLogService)
    }

    @Test
    fun `should return a paged directory and trim search term`() {
        val pageable = PageRequest.of(0, 20)
        val user = User(
            id = 12L,
            firebaseUid = "uid_12",
            email = "alice@example.com",
            role = Role.CUSTOMER,
            isBanned = true,
            createdAt = Instant.parse("2026-11-29T10:00:00Z"),
            name = "Alice Example"
        )
        every { userRepository.searchAdminDirectory("alice", true, pageable) } returns
            PageImpl(listOf(user), pageable, 1)

        val result = adminUserService.listUsers("  alice  ", true, pageable)

        assertEquals(1, result.totalElements)
        assertEquals(12L, result.content.single().id)
        assertEquals("Alice Example", result.content.single().name)
        assertTrue(result.content.single().isBanned)
        assertFalse(result.content.single().isDeleted)
        verify(exactly = 1) { userRepository.searchAdminDirectory("alice", true, pageable) }
    }

    @Test
    fun `should treat blank directory search as no search`() {
        val pageable = PageRequest.of(0, 20)
        every { userRepository.searchAdminDirectory(null, null, pageable) } returns
            PageImpl(emptyList(), pageable, 0)

        val result = adminUserService.listUsers("   ", null, pageable)

        assertTrue(result.content.isEmpty())
        verify(exactly = 1) { userRepository.searchAdminDirectory(null, null, pageable) }
    }

    @Test
    fun `should not ban the last active admin`() {
        val admin = User(id = 2L, firebaseUid = "uid_2", email = "admin2@example.com", role = Role.ADMIN)
        every { userRepository.findById(2L) } returns Optional.of(admin)
        every { userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN) } returns 1L

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.setUserBanStatus(userId = 2L, isBanned = true, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Cannot ban the last remaining admin", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any()) }
    }

    // 1. should ban user successfully
    @Test
    fun `should set isBanned to true when banning user`() {
        val user = User(id = 1L, firebaseUid = "uid_1", email = "test@tab5a.com", role = Role.CUSTOMER, isBanned = false)
        every { userRepository.findById(1L) } returns Optional.of(user)
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.setUserBanStatus(1L, true, 99L)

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

        val response = adminUserService.setUserBanStatus(2L, false, 99L)

        assertFalse(response.isBanned)
        assertEquals(2L, response.id)
        verify(exactly = 1) { userRepository.save(match { !it.isBanned }) }
    }

    // 3. should throw 404 when user is not found
    @Test
    fun `should throw 404 response status exception when user is not found`() {
        every { userRepository.findById(999L) } returns Optional.empty()

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.setUserBanStatus(999L, true, 99L)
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
    // --- AUTH-09: Promote User to Admin Tests ---

    // 11. should promote active customer to admin successfully
    @Test
    fun `should promote active customer to admin successfully`() {
        val customer = User(id = 10L, firebaseUid = "uid_10", email = "cust@tab5a.com", role = Role.CUSTOMER, isBanned = false)
        every { userRepository.findById(10L) } returns Optional.of(customer)
        every { userRepository.save(any()) } answers { firstArg() }

        val response = adminUserService.promoteToAdmin(userId = 10L, actingAdminId = 1L)

        assertEquals(Role.ADMIN, response.role)
        assertEquals(10L, response.id)
        verify(exactly = 1) { userRepository.save(match { it.role == Role.ADMIN }) }
    }

    // 12. should throw 400 when admin attempts to promote themselves
    @Test
    fun `should throw 400 when admin attempts to promote themselves`() {
        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 5L, actingAdminId = 5L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Admins cannot promote their own account", exception.reason)
        verify(exactly = 0) { userRepository.findById(any()) }
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 13. should throw 404 when target user does not exist
    @Test
    fun `should throw 404 when promoting a non-existent user`() {
        every { userRepository.findById(999L) } returns Optional.empty()

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 999L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.NOT_FOUND, exception.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 14. should throw 400 when target user is already an admin
    @Test
    fun `should throw 400 when target user is already an admin`() {
        val existingAdmin = User(id = 3L, firebaseUid = "uid_3", email = "admin2@tab5a.com", role = Role.ADMIN, isBanned = false)
        every { userRepository.findById(3L) } returns Optional.of(existingAdmin)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 3L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Only customers can be promoted to admin", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 15. should throw 400 when target user is a vendor
    @Test
    fun `should throw 400 when target user is a vendor`() {
        val vendor = User(id = 4L, firebaseUid = "uid_4", email = "vendor@tab5a.com", role = Role.VENDOR, isBanned = false)
        every { userRepository.findById(4L) } returns Optional.of(vendor)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 4L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Only customers can be promoted to admin", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 16. should throw 400 when target user is banned
    @Test
    fun `should throw 400 when target user is banned`() {
        val bannedCustomer = User(id = 6L, firebaseUid = "uid_6", email = "banned@tab5a.com", role = Role.CUSTOMER, isBanned = true)
        every { userRepository.findById(6L) } returns Optional.of(bannedCustomer)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 6L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Cannot promote a banned or deleted user", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }

    // 17. should throw 400 when target user is soft-deleted
    @Test
    fun `should throw 400 when target user is soft-deleted`() {
        val deletedCustomer = User(
            id = 7L,
            firebaseUid = "uid_7",
            email = "deleted@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = false,
            deletedAt = java.time.Instant.now() // match your User.deletedAt type (e.g., Instant or LocalDateTime)
        )
        every { userRepository.findById(7L) } returns Optional.of(deletedCustomer)

        val exception = assertThrows<ResponseStatusException> {
            adminUserService.promoteToAdmin(userId = 7L, actingAdminId = 1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, exception.statusCode)
        assertEquals("Cannot promote a banned or deleted user", exception.reason)
        verify(exactly = 0) { userRepository.save(any()) }
    }
}
