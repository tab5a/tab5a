package com.tab5a.backend.support.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import com.tab5a.backend.support.dto.SupportPageDto
import com.tab5a.backend.support.service.VendorSupportService
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(VendorSupportController::class)
@Import(SecurityConfig::class, GlobalExceptionHandler::class)
class VendorSupportControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var service: VendorSupportService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role) =
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid-$userId", "u$userId@tab5a.com", userId, role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )

    @Test
    fun `support requests allow both CUSTOMER and VENDOR and reject unauthenticated and ADMIN`() {
        `when`(service.listMine(1L, 0, 20)).thenReturn(SupportPageDto(emptyList(), 0, 20, 0, 0))
        `when`(service.listMine(2L, 0, 20)).thenReturn(SupportPageDto(emptyList(), 0, 20, 0, 0))

        mockMvc.perform(get("/api/vendor/support-requests")).andExpect(status().isUnauthorized)
        mockMvc.perform(get("/api/support-requests").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/vendor/support-requests").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/vendor/support-requests").with(authentication(authAs(2L, Role.VENDOR))))
            .andExpect(status().isOk)
        mockMvc.perform(get("/api/vendor/support-requests").with(authentication(authAs(9L, Role.ADMIN))))
            .andExpect(status().isForbidden)
    }
}
