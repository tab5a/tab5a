package com.tab5a.backend.community.controller

import com.google.firebase.auth.FirebaseAuth
import com.tab5a.backend.common.GlobalExceptionHandler
import com.tab5a.backend.community.dto.HandleAvailabilityResponse
import com.tab5a.backend.community.dto.OwnedKitchenSummaryDto
import com.tab5a.backend.community.dto.PostsPageResponse
import com.tab5a.backend.community.dto.PublicProfileResponse
import com.tab5a.backend.community.dto.UpdateProfileRequest
import com.tab5a.backend.community.dto.UserProfileResponse
import com.tab5a.backend.community.exception.CommunityException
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
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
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

    @Test
    fun `PATCH api profiles me updates profile and rejects bio over 160 chars`() {
        val req = UpdateProfileRequest(name = "Salma M.", bio = "Baker")
        `when`(profileService.updateProfile(1L, req)).thenReturn(sampleProfile(Role.CUSTOMER).copy(name = "Salma M."))

        mockMvc.perform(
            patch("/api/profiles/me")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"name":"Salma M.","bio":"Baker"}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("Salma M."))

        val longBio = "a".repeat(161)
        mockMvc.perform(
            patch("/api/profiles/me")
                .with(authentication(authAs(1L, Role.CUSTOMER)))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"bio":"$longBio"}""")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.fieldErrors.bio").exists())
    }

    @Test
    fun `GET handle-availability avatar upload remove and public profile routes work`() {
        `when`(profileService.checkHandleAvailability(1L, "salma"))
            .thenReturn(HandleAvailabilityResponse("salma", true, null))

        mockMvc.perform(get("/api/profiles/handle-availability?handle=salma").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.available").value(true))

        val file = MockMultipartFile("file", "avatar.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        `when`(profileService.updateAvatar(1L, file))
            .thenReturn(sampleProfile(Role.CUSTOMER).copy(profileImageUrl = "https://cdn/a.jpg"))
        mockMvc.perform(
            multipart("/api/profiles/me/avatar").file(file).with {
                it.method = "PUT"
                it
            }.with(authentication(authAs(1L, Role.CUSTOMER)))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.profileImageUrl").value("https://cdn/a.jpg"))

        `when`(profileService.removeAvatar(1L)).thenReturn(sampleProfile(Role.CUSTOMER))
        mockMvc.perform(delete("/api/profiles/me/avatar").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)

        val pub = PublicProfileResponse(
            id = 2L, name = "Omar", handle = "omar", role = Role.CUSTOMER, bio = null, location = "Cairo",
            profileImageUrl = null, isPrivate = true, isVerified = false, postsCount = 1, followersCount = 5,
            followingCount = 2, ownedKitchen = null, createdAt = Instant.parse("2026-12-01T10:00:00Z"),
            isMe = false, followStatusByMe = null, followsMe = false, canViewContent = false
        )
        `when`(profileService.getPublicProfile(1L, 2L)).thenReturn(pub)
        mockMvc.perform(get("/api/profiles/2").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.canViewContent").value(false))

        `when`(profileService.getUserPosts(1L, 2L, 0, 10))
            .thenThrow(CommunityException(HttpStatus.FORBIDDEN, "PROFILE_PRIVATE", "This account is private"))
        mockMvc.perform(get("/api/profiles/2/posts").with(authentication(authAs(1L, Role.CUSTOMER))))
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.code").value("PROFILE_PRIVATE"))
    }
}
