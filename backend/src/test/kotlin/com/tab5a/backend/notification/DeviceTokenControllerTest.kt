package com.tab5a.backend.notification

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.notification.controller.DeviceTokenController
import com.tab5a.backend.notification.service.DeviceTokenService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(DeviceTokenController::class)
@Import(SecurityConfig::class)
class DeviceTokenControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var deviceTokenService: DeviceTokenService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(role: Role, userId: Long) = authentication(
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser(uid = "uid-$userId", email = "user$userId@test.com", userId = userId, role = role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    )

    @Test
    fun `vendors and customers can save their token`() {
        mockMvc.perform(
            put("/api/users/me/device-token").with(authAs(Role.VENDOR, 20L))
                .contentType(MediaType.APPLICATION_JSON).content("""{"token":"abc"}""")
        ).andExpect(status().isNoContent)
        mockMvc.perform(
            put("/api/users/me/device-token").with(authAs(Role.CUSTOMER, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("""{"token":"def"}""")
        ).andExpect(status().isNoContent)

        verify(deviceTokenService).register(20L, "abc")
        verify(deviceTokenService).register(1L, "def")
    }

    @Test
    fun `logout removes the token`() {
        mockMvc.perform(
            delete("/api/users/me/device-token").with(authAs(Role.CUSTOMER, 1L))
                .contentType(MediaType.APPLICATION_JSON).content("""{"token":"def"}""")
        ).andExpect(status().isNoContent)

        verify(deviceTokenService).unregister(1L, "def")
    }

    @Test
    fun `nobody signed in gets 401`() {
        mockMvc.perform(
            put("/api/users/me/device-token").contentType(MediaType.APPLICATION_JSON).content("""{"token":"abc"}""")
        ).andExpect(status().isUnauthorized)
    }
}
