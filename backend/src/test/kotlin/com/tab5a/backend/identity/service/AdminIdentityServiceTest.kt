package com.tab5a.backend.identity.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Optional

class AdminIdentityServiceTest {

    private val userRepository = mockk<UserRepository>()
    private val adminIdentityService = AdminIdentityService(userRepository)

    @Test
    fun `returns stable identity fields for the authenticated admin`() {
        val createdAt = Instant.parse("2026-11-29T10:00:00Z")
        every { userRepository.findById(17L) } returns Optional.of(
            User(
                id = 17L,
                firebaseUid = "admin-uid-17",
                email = "admin17@example.com",
                role = Role.ADMIN,
                createdAt = createdAt,
                name = "Admin Seventeen"
            )
        )

        val response = adminIdentityService.getCurrentAdmin(17L)

        assertEquals(17L, response.id)
        assertEquals("ADM-000017", response.adminCode)
        assertEquals("Admin Seventeen", response.name)
        assertEquals("admin17@example.com", response.email)
        assertEquals(Role.ADMIN, response.role)
        assertEquals(createdAt, response.createdAt)
    }

    @Test
    fun `different admin primary keys produce different admin codes`() {
        val first = User(id = 17L, firebaseUid = "admin-17", email = "one@example.com", role = Role.ADMIN)
        val second = User(id = 18L, firebaseUid = "admin-18", email = "two@example.com", role = Role.ADMIN)

        val firstIdentity = com.tab5a.backend.identity.dto.AdminIdentityResponse.from(first)
        val secondIdentity = com.tab5a.backend.identity.dto.AdminIdentityResponse.from(second)

        assertNotEquals(firstIdentity.id, secondIdentity.id)
        assertNotEquals(firstIdentity.adminCode, secondIdentity.adminCode)
    }

    @Test
    fun `forbids a user whose role is no longer admin`() {
        every { userRepository.findById(17L) } returns Optional.of(
            User(id = 17L, firebaseUid = "customer-17", email = "person@example.com", role = Role.CUSTOMER)
        )

        val exception = assertThrows(ResponseStatusException::class.java) {
            adminIdentityService.getCurrentAdmin(17L)
        }

        assertEquals(HttpStatus.FORBIDDEN, exception.statusCode)
    }
}
