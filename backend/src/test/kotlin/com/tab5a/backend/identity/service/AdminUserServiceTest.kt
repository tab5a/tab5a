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
}
