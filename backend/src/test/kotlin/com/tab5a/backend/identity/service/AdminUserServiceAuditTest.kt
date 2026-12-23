package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.web.server.ResponseStatusException
import java.util.*

@ExtendWith(MockitoExtension::class)
class AdminUserServiceAuditTest {

    @Mock
    lateinit var userRepository: UserRepository

    @Mock
    lateinit var auditLogService: AuditLogService

    @InjectMocks
    lateinit var adminUserService: AdminUserService

    @Test
    fun `promoteToAdmin records USER_PROMOTED audit log`() {
        val user = User(
            id = 2L,
            firebaseUid = "uid-2",
            email = "user@test.com",
            role = Role.CUSTOMER
        )
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(user))
        `when`(userRepository.save(user)).thenReturn(user)

        adminUserService.promoteToAdmin(userId = 2L, actingAdminId = 1L)

        assertAudited(AuditAction.USER_PROMOTED)
    }

    @Test
    fun `demoteAdmin records USER_DEMOTED audit log`() {
        val user = User(
            id = 2L,
            firebaseUid = "uid-2",
            email = "admin2@test.com",
            role = Role.ADMIN
        )
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(user))
        `when`(userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN)).thenReturn(2L)
        `when`(userRepository.save(user)).thenReturn(user)

        adminUserService.demoteAdmin(userId = 2L, actingAdminId = 1L)

        assertAudited(AuditAction.USER_DEMOTED)
    }

    @Test
    fun `setUserBanStatus records USER_DISABLED when banning`() {
        val user = User(
            id = 2L,
            firebaseUid = "uid-2",
            email = "user@test.com",
            role = Role.CUSTOMER,
            isBanned = false
        )
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(user))
        `when`(userRepository.save(user)).thenReturn(user)

        adminUserService.setUserBanStatus(userId = 2L, isBanned = true, actingAdminId = 1L)

        assertAudited(AuditAction.USER_DISABLED)
    }

    @Test
    fun `setUserBanStatus records USER_ENABLED when unbanning`() {
        val user = User(
            id = 2L,
            firebaseUid = "uid-2",
            email = "user@test.com",
            role = Role.CUSTOMER,
            isBanned = true
        )
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(user))
        `when`(userRepository.save(user)).thenReturn(user)

        adminUserService.setUserBanStatus(userId = 2L, isBanned = false, actingAdminId = 1L)

        assertAudited(AuditAction.USER_ENABLED)
    }

    @Test
    fun `failed self-ban does not record audit log`() {
        assertThrows(ResponseStatusException::class.java) {
            adminUserService.setUserBanStatus(userId = 1L, isBanned = true, actingAdminId = 1L)
        }

        verifyNoInteractions(auditLogService)
    }

    /**
     * Checks the one audit call by its arguments. Mockito matchers (eq/any) return null, which Kotlin's
     * non-null parameters reject, and record() fills createdAt with Instant.now(), so it isn't compared.
     */
    private fun assertAudited(action: AuditAction) {
        val call = mockingDetails(auditLogService).invocations.single { it.method.name == "record" }
        assertEquals(listOf<Any?>(1L, action, 2L, null, null), call.arguments.take(5))
    }
}
