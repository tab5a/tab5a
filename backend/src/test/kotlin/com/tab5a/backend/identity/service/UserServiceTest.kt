package com.tab5a.backend.identity.service

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserRecord
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentMatchers.any
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.junit.jupiter.MockitoExtension
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.*

@ExtendWith(MockitoExtension::class)
class UserServiceTest {

    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var firebaseAuth: FirebaseAuth

    private lateinit var userService: UserService

    @BeforeEach
    fun setUp() {
        userService = UserService(userRepository, firebaseAuth)
    }

    @Test
    fun `deleteMyAccount should soft delete customer and disable firebase account`() {
        val user = User(id = 1L, firebaseUid = "uid-1", email = "user@test.com", role = Role.CUSTOMER)
        `when`(userRepository.findById(1L)).thenReturn(Optional.of(user))
        `when`(userRepository.save(any(User::class.java))).thenAnswer { it.arguments[0] }

        val response = userService.deleteMyAccount(1L)

        assertNotNull(user.deletedAt)
        assertTrue(user.isDeleted)
        assertEquals(user.deletedAt, response.deletedAt)
        assertEquals(user.deletedAt!!.plus(30, ChronoUnit.DAYS), response.restoreUntil)
        verify(userRepository).save(user)
        verify(firebaseAuth).updateUser(any(UserRecord.UpdateRequest::class.java))
        verify(firebaseAuth).revokeRefreshTokens("uid-1")
    }

    @Test
    fun `deleteMyAccount should throw 404 when user not found`() {
        `when`(userRepository.findById(99L)).thenReturn(Optional.empty())

        val ex = assertThrows(ResponseStatusException::class.java) {
            userService.deleteMyAccount(99L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verifyNoInteractions(firebaseAuth)
    }

    @Test
    fun `deleteMyAccount should throw 400 when account is already deleted`() {
        val user = User(
            id = 1L,
            firebaseUid = "uid-1",
            email = "user@test.com",
            role = Role.CUSTOMER,
            deletedAt = Instant.now()
        )
        `when`(userRepository.findById(1L)).thenReturn(Optional.of(user))

        val ex = assertThrows(ResponseStatusException::class.java) {
            userService.deleteMyAccount(1L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        verifyNoInteractions(firebaseAuth)
    }

    @Test
    fun `deleteMyAccount should throw 400 when deleting last remaining admin`() {
        val admin = User(id = 2L, firebaseUid = "uid-admin", email = "admin@test.com", role = Role.ADMIN)
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(admin))
        `when`(userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN)).thenReturn(1L)

        val ex = assertThrows(ResponseStatusException::class.java) {
            userService.deleteMyAccount(2L)
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        assertNull(admin.deletedAt)
        verifyNoInteractions(firebaseAuth)
    }

    @Test
    fun `deleteMyAccount should allow admin deletion when other active admins exist`() {
        val admin = User(id = 2L, firebaseUid = "uid-admin", email = "admin@test.com", role = Role.ADMIN)
        `when`(userRepository.findById(2L)).thenReturn(Optional.of(admin))
        `when`(userRepository.countByRoleAndIsBannedFalseAndDeletedAtIsNull(Role.ADMIN)).thenReturn(2L)
        `when`(userRepository.save(any(User::class.java))).thenAnswer { it.arguments[0] }

        val response = userService.deleteMyAccount(2L)

        assertNotNull(admin.deletedAt)
        assertEquals(admin.deletedAt, response.deletedAt)
        verify(firebaseAuth).updateUser(any(UserRecord.UpdateRequest::class.java))
        verify(firebaseAuth).revokeRefreshTokens("uid-admin")
    }
}