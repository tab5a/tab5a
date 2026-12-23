package com.tab5a.backend.identity.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.dto.AdminUserDirectoryItem
import com.tab5a.backend.identity.dto.UserResponse
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.service.AdminUserService
import com.tab5a.backend.security.AuthenticatedUser
import com.tab5a.backend.security.FirebaseTokenFilter
import com.tab5a.backend.security.SecurityConfig
import io.mockk.every
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.context.annotation.Import
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.web.server.ResponseStatusException
import java.time.Instant

// acceptance tests for auth-10 & auth-11 (admin user management)
@WebMvcTest(controllers = [AdminUserController::class])
@Import(SecurityConfig::class)
class AdminUserControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var adminUserService: AdminUserService

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseTokenFilter: FirebaseTokenFilter

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseConfig: FirebaseConfig

    @BeforeEach
    fun setUp() {
        // forward request through the filter chain
        every { firebaseTokenFilter.doFilter(any(), any(), any()) } answers {
            val req = firstArg<ServletRequest>()
            val res = secondArg<ServletResponse>()
            val chain = thirdArg<FilterChain>()
            chain.doFilter(req, res)
        }
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `admin can list users with search and ban status filters`() {
        val user = AdminUserDirectoryItem(
            id = 12L,
            name = "Alice Example",
            email = "alice@example.com",
            role = Role.CUSTOMER,
            isBanned = true,
            isDeleted = false,
            createdAt = Instant.parse("2026-11-29T10:00:00Z")
        )
        every { adminUserService.listUsers("alice", true, any()) } returns
            PageImpl(listOf(user), PageRequest.of(0, 20), 1)

        mockMvc.perform(get("/api/admin/users?search=alice&isBanned=true"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].id").value(12))
            .andExpect(jsonPath("$.content[0].name").value("Alice Example"))
            .andExpect(jsonPath("$.content[0].email").value("alice@example.com"))
            .andExpect(jsonPath("$.content[0].isBanned").value(true))
            .andExpect(jsonPath("$.content[0].isDeleted").value(false))
            .andExpect(jsonPath("$.totalElements").value(1))
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `customer cannot list users`() {
        mockMvc.perform(get("/api/admin/users"))
            .andExpect(status().isForbidden)
    }

    @Test
    fun `unauthenticated caller cannot list users`() {
        mockMvc.perform(get("/api/admin/users"))
            .andExpect(status().isUnauthorized)
    }

    // 1. admin can ban a user (200 ok)
    @Test
    fun `admin can ban a user successfully - 200 OK`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_99",
            email = "admin@tab5a.com",
            userId = 99L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        val expectedResponse = UserResponse(
            id = 1L,
            firebaseUid = "uid_123",
            email = "target@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = true
        )
        every { adminUserService.setUserBanStatus(1L, true, 99L) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.email").value("target@tab5a.com"))
            .andExpect(jsonPath("$.isBanned").value(true))
    }

    // 2. admin can unban a user (200 ok)
    @Test
    fun `admin can unban a user successfully - 200 OK`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_99",
            email = "admin@tab5a.com",
            userId = 99L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        val expectedResponse = UserResponse(
            id = 1L,
            firebaseUid = "uid_123",
            email = "target@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = false
        )
        every { adminUserService.setUserBanStatus(1L, false, 99L) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": false}""")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(1))
            .andExpect(jsonPath("$.isBanned").value(false))
    }

    // 3. customer is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `regular customer cannot update user ban status - 403 Forbidden`() {
        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
            .andExpect(status().isForbidden)
    }

    // 4. unauthenticated caller is blocked (401 unauthorized)
    @Test
    fun `unauthenticated caller cannot update user ban status - 401 Unauthorized`() {
        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
            .andExpect(status().isUnauthorized)
    }

    // 5. admin cannot ban their own account (400 bad request)
    @Test
    fun `admin cannot ban their own account - 400 Bad Request`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.setUserBanStatus(1L, true, 1L) } throws ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Admins cannot ban their own account"
        )

        mockMvc.perform(
            patch("/api/admin/users/1/status")
                .with(authentication(auth))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""{"isBanned": true}""")
        )
            .andExpect(status().isBadRequest)
    }

    // --- AUTH-10: Demote Admin Controller Tests ---

    // 6. admin can demote another admin (200 ok)
    @Test
    fun `admin can demote another admin successfully - 200 OK`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        val expectedResponse = UserResponse(
            id = 2L,
            firebaseUid = "uid_2",
            email = "admin2@tab5a.com",
            role = Role.CUSTOMER,
            isBanned = false
        )
        every { adminUserService.demoteAdmin(2L, 1L) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/2/demote")
                .with(authentication(auth))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(2))
            .andExpect(jsonPath("$.email").value("admin2@tab5a.com"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
    }

    // 7. customer is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `regular customer cannot demote an admin - 403 Forbidden`() {
        mockMvc.perform(patch("/api/admin/users/2/demote"))
            .andExpect(status().isForbidden)
    }

    // 8. vendor is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["VENDOR"])
    fun `vendor cannot demote an admin - 403 Forbidden`() {
        mockMvc.perform(patch("/api/admin/users/2/demote"))
            .andExpect(status().isForbidden)
    }

    // 9. unauthenticated caller is blocked (401 unauthorized)
    @Test
    fun `unauthenticated caller cannot demote an admin - 401 Unauthorized`() {
        mockMvc.perform(patch("/api/admin/users/2/demote"))
            .andExpect(status().isUnauthorized)
    }

    // 10. admin cannot demote their own account (400 bad request)
    @Test
    fun `admin cannot demote their own account - 400 Bad Request`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.demoteAdmin(1L, 1L) } throws ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Admins cannot demote their own account"
        )

        mockMvc.perform(
            patch("/api/admin/users/1/demote")
                .with(authentication(auth))
        )
            .andExpect(status().isBadRequest)
    }

    // 11. demoting non-existent user returns 404
    @Test
    fun `demoting non-existent user returns 404 Not Found`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.demoteAdmin(999L, 1L) } throws ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "User not found with id: 999"
        )

        mockMvc.perform(
            patch("/api/admin/users/999/demote")
                .with(authentication(auth))
        )
            .andExpect(status().isNotFound)
    }

    // --- AUTH-09: Promote User to Admin Controller Tests ---

    // 12. admin can promote a customer to admin (200 ok)
    @Test
    fun `admin can promote a customer to admin successfully - 200 OK`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        val expectedResponse = UserResponse(
            id = 2L,
            firebaseUid = "uid_2",
            email = "customer@tab5a.com",
            role = Role.ADMIN,
            isBanned = false
        )
        every { adminUserService.promoteToAdmin(2L, 1L) } returns expectedResponse

        mockMvc.perform(
            patch("/api/admin/users/2/promote")
                .with(authentication(auth))
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.id").value(2))
            .andExpect(jsonPath("$.email").value("customer@tab5a.com"))
            .andExpect(jsonPath("$.role").value("ADMIN"))
            .andExpect(jsonPath("$.isBanned").value(false))
    }

    // 13. customer is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `regular customer cannot promote a user - 403 Forbidden`() {
        mockMvc.perform(patch("/api/admin/users/2/promote"))
            .andExpect(status().isForbidden)
    }

    // 14. vendor is forbidden (403 forbidden)
    @Test
    @WithMockUser(roles = ["VENDOR"])
    fun `vendor cannot promote a user - 403 Forbidden`() {
        mockMvc.perform(patch("/api/admin/users/2/promote"))
            .andExpect(status().isForbidden)
    }

    // 15. unauthenticated caller is blocked (401 unauthorized)
    @Test
    fun `unauthenticated caller cannot promote a user - 401 Unauthorized`() {
        mockMvc.perform(patch("/api/admin/users/2/promote"))
            .andExpect(status().isUnauthorized)
    }

    // 16. admin cannot promote their own account / invalid target role or state (400 bad request)
    @Test
    fun `promoting invalid target user returns 400 Bad Request`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.promoteToAdmin(1L, 1L) } throws ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Admins cannot promote their own account"
        )

        mockMvc.perform(
            patch("/api/admin/users/1/promote")
                .with(authentication(auth))
        )
            .andExpect(status().isBadRequest)
    }

    // 17. promoting non-existent user returns 404
    @Test
    fun `promoting non-existent user returns 404 Not Found`() {
        val adminUser = AuthenticatedUser(
            uid = "admin_uid_1",
            email = "admin@tab5a.com",
            userId = 1L,
            role = Role.ADMIN
        )
        val auth = UsernamePasswordAuthenticationToken(
            adminUser,
            null,
            listOf(SimpleGrantedAuthority("ROLE_ADMIN"))
        )

        every { adminUserService.promoteToAdmin(999L, 1L) } throws ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "User not found with id: 999"
        )

        mockMvc.perform(
            patch("/api/admin/users/999/promote")
                .with(authentication(auth))
        )
            .andExpect(status().isNotFound)
    }
}
