package com.tab5a.backend.identity.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.identity.dto.DeleteAccountResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.UserService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant
import java.time.temporal.ChronoUnit

@WebMvcTest(UserController::class)
@Import(SecurityConfig::class)
class UserControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var userService: UserService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    @Test
    fun `DELETE api users me should return 200 when authenticated`() {
        val now = Instant.now()
        val restoreUntil = now.plus(30, ChronoUnit.DAYS)
        val response = DeleteAccountResponse(
            message = "Account scheduled for deletion. You can restore it within 30 days.",
            deletedAt = now,
            restoreUntil = restoreUntil
        )

        `when`(userService.deleteMyAccount(1L)).thenReturn(response)

        val principal = AuthenticatedUser(uid = "uid-1", email = "user@test.com", userId = 1L, role = Role.CUSTOMER)
        val auth = UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_CUSTOMER"))
        )

        mockMvc.perform(delete("/api/users/me").with(authentication(auth)))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.message").value(response.message))
            .andExpect(jsonPath("$.deletedAt").exists())
            .andExpect(jsonPath("$.restoreUntil").exists())
    }

    @Test
    fun `DELETE api users me should return 401 when unauthenticated`() {
        mockMvc.perform(delete("/api/users/me"))
            .andExpect(status().isUnauthorized)
    }
}