package com.tab5a.backend.community.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.community.dto.FollowUsersPageResponse
import com.tab5a.backend.community.service.FollowGraphService
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@WebMvcTest(FollowGraphController::class)
@Import(SecurityConfig::class, GlobalExceptionHandler::class)
class FollowGraphControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var followGraphService: FollowGraphService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role = Role.CUSTOMER) =
        UsernamePasswordAuthenticationToken(
            AuthenticatedUser("uid-$userId", "u$userId@tab5a.com", userId, role),
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )

    @Test
    fun `followers route requires auth and delegates when authenticated`() {
        mockMvc.perform(get("/api/profiles/2/followers"))
            .andExpect(status().isUnauthorized)

        val empty = FollowUsersPageResponse(emptyList(), 0, 20, 0, 0, false)
        `when`(followGraphService.getFollowers(1L, 2L, "salma", 0, 20)).thenReturn(empty)
        `when`(followGraphService.getFollowing(1L, 2L, null, 0, 20)).thenReturn(empty)
        `when`(followGraphService.getPendingFollowRequests(1L, 0, 20)).thenReturn(empty)

        mockMvc.perform(get("/api/profiles/2/followers?q=salma").with(authentication(authAs(1L))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.totalElements").value(0))

        mockMvc.perform(get("/api/profiles/2/following").with(authentication(authAs(1L))))
            .andExpect(status().isOk)

        mockMvc.perform(get("/api/profiles/me/follow-requests").with(authentication(authAs(1L))))
            .andExpect(status().isOk)

        mockMvc.perform(delete("/api/profiles/me/followers/9").with(authentication(authAs(1L))))
            .andExpect(status().isNoContent)
        verify(followGraphService).removeFollower(1L, 9L)
    }
}
