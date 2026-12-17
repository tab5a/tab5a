package com.tab5a.backend.community.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.service.ProfileService
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.SecurityConfig
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.time.Instant

@WebMvcTest(ProfileController::class)
@Import(SecurityConfig::class, GlobalExceptionHandler::class)
class ProfileControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockBean
    private lateinit var profileService: ProfileService

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockBean
    private lateinit var userRepository: UserRepository

    private fun authAs(userId: Long, role: Role): UsernamePasswordAuthenticationToken {
        val principal = AuthenticatedUser(
            uid = "uid-$userId",
            email = "u$userId@tab5a.com",
            userId = userId,
            role = role
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
        )
    }

    private fun sampleProfile(role: Role, kitchen: OwnedKitchenSummaryDto? = null, isPrivate: Boolean = false) =
        UserProfileResponse(
            id = 1L,
            name = "Salma",
            handle = "salma_eats",
            email = "u1@tab5a.com",
            role = role,
            bio = "Baker",
            location = "Gleem, Alexandria",
            profileImageUrl = null,
            isPrivate = isPrivate,
            isVerified = true,
            postsCount = 4,
            savedPostsCount = 2,
            followersCount = 120,
            followingCount = 40,
            ownedKitchen = kitchen,
            createdAt = Instant.parse("2026-12-01T10:00:00Z")
        )

    @Test
    fun `GET api profiles me returns 401 when unauthenticated`() {
        mockMvc.perform(get("/api/profiles/me"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `GET api profiles me returns 200 for CUSTOMER`() {
        `when`(profileService.getMyProfile(1L)).thenReturn(sampleProfile(Role.CUSTOMER))

        mockMvc.perform(get("/api/profiles/me").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Salma"))
            .andExpect(jsonPath("$.handle").value("salma_eats"))
            .andExpect(jsonPath("$.postsCount").value(4))
            .andExpect(jsonPath("$.ownedKitchen").doesNotExist())
    }

    @Test
    fun `GET api profiles me returns 200 with ownedKitchen for VENDOR`() {
        val kitchen = OwnedKitchenSummaryDto(7L, "Mama's Kitchen", "Smouha", null, true)
        `when`(profileService.getMyProfile(2L)).thenReturn(sampleProfile(Role.VENDOR, kitchen))

        mockMvc.perform(get("/api/profiles/me").with(authentication(authAs(2L, Role.VENDOR))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.ownedKitchen.id").value(7))
            .andExpect(jsonPath("$.ownedKitchen.name").value("Mama's Kitchen"))
    }

    @Test
    fun `GET api profiles me posts and saved-posts return pagination envelope`() {
        val emptyPage = PostsPageResponse(emptyList(), page = 1, size = 5, totalElements = 0, totalPages = 0, hasNext = false)
        `when`(profileService.getMyPosts(1L, 1, 5)).thenReturn(emptyPage)
        `when`(profileService.getMySavedPosts(1L, 0, 10)).thenReturn(
            emptyPage.copy(page = 0, size = 10)
        )

        mockMvc.perform(get("/api/profiles/me/posts?page=1&size=5").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.page").value(1))
            .andExpect(jsonPath("$.size").value(5))
            .andExpect(jsonPath("$.hasNext").value(false))

        mockMvc.perform(get("/api/profiles/me/saved-posts").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(10))
    }

    @Test
    fun `PATCH api profiles me privacy updates isPrivate`() {
        `when`(profileService.updatePrivacy(1L, true)).thenReturn(sampleProfile(Role.CUSTOMER, isPrivate = true))

        mockMvc.perform(
            patch("/api/profiles/me/privacy")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isPrivate":true}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.isPrivate").value(true))
    }
}
