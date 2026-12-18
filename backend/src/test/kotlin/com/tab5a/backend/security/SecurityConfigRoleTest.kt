package com.tab5a.backend.security
import java.util.Optional
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseToken
import com.tab5a.backend.identity.controller.AuthController
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.UserSyncService
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.context.TestComponent
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@WebMvcTest(controllers = [SecurityConfigRoleTest.DummyRoleTestController::class, AuthController::class])
@Import(SecurityConfig::class, FirebaseTokenFilter::class, SecurityConfigRoleTest.TestBeansConfig::class, SecurityConfigRoleTest.DummyRoleTestController::class)
class SecurityConfigRoleTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var firebaseAuth: FirebaseAuth

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var userSyncService: UserSyncService

    @TestConfiguration
    class TestBeansConfig {
        @Bean
        fun firebaseAuth(): FirebaseAuth = mockk()

        @Bean
        fun userRepository(): UserRepository = mockk()

        @Bean
        fun userSyncService(): UserSyncService = mockk()
    }

    @TestComponent
    @RestController
    class DummyRoleTestController {
        @GetMapping("/api/recipes/public-feed")
        fun publicRecipes(): ResponseEntity<String> = ResponseEntity.ok("public")

        @GetMapping("/api/orders/my")
        fun customerOrders(): ResponseEntity<String> = ResponseEntity.ok("orders")

        @GetMapping("/api/vendor/role-probe")
        fun vendorKitchen(): ResponseEntity<String> = ResponseEntity.ok("vendor-kitchen")

        @GetMapping("/api/admin/security-test")
        fun adminUsers(): ResponseEntity<String> = ResponseEntity.ok("admin-users")

        @GetMapping("/api/reports/method-guarded")
        @PreAuthorize("hasAnyRole('VENDOR', 'ADMIN')")
        fun methodGuardedReport(): ResponseEntity<String> = ResponseEntity.ok("report")
    }

    @BeforeEach
    fun setUp() {
        mockAuthenticatedToken("unsynced-token", "uid-unsynced", "new@tab5a.com", null)
        mockAuthenticatedToken("customer-token", "uid-customer", "customer@tab5a.com", Role.CUSTOMER)
        mockAuthenticatedToken("vendor-token", "uid-vendor", "vendor@tab5a.com", Role.VENDOR)
        mockAuthenticatedToken("admin-token", "uid-admin", "admin@tab5a.com", Role.ADMIN)
    }

    private fun mockAuthenticatedToken(tokenString: String, uid: String, email: String, role: Role?) {
        val firebaseToken = mockk<FirebaseToken>()
        every { firebaseToken.uid } returns uid
        every { firebaseToken.email } returns email
        every { firebaseToken.isEmailVerified } returns true
        every { firebaseToken.name } returns null
        every { firebaseAuth.verifyIdToken(tokenString) } returns firebaseToken

        if (role == null) {
            every { userRepository.findByFirebaseUid(uid) } returns Optional.empty()
        } else {
            val user = User(
                id = 1L,
                firebaseUid = uid,
                email = email,
                role = role,
                isBanned = false,
                lockUntil = null
            )
            every { userRepository.findByFirebaseUid(uid) } returns Optional.of(user)
        }
    }

    @Nested
    @DisplayName("Public & Auth Sync Endpoints")
    inner class PublicAndSyncTests {

        @Test
        fun `anonymous user can access public GET recipes endpoint`() {
            mockMvc.perform(get("/api/recipes/public-feed"))
                .andExpect(status().isOk)
        }

        @Test
        fun `anonymous user cannot call auth sync without token`() {
            mockMvc.perform(post("/api/auth/sync"))
                .andExpect(status().isUnauthorized)
        }

        @Test
        fun `unsynced Firebase user without MySQL role can call auth sync`() {
            // the real AuthController is used here, so /api/auth/sync is the actual endpoint (auth-06)
            val existing = User(id = 9L, firebaseUid = "uid-unsynced", email = "new@tab5a.com", name = "New User")
            every { userSyncService.sync(any(), any()) } returns
                UserSyncService.SyncResult(existing, created = false, emailVerified = true)

            mockMvc.perform(
                post("/api/auth/sync")
                    .header("Authorization", "Bearer unsynced-token")
            ).andExpect(status().isOk)
        }
    }

    @Nested
    @DisplayName("Domain & Customer Endpoints")
    inner class CustomerEndpointTests {

        @Test
        fun `anonymous user gets 401 on protected domain endpoint`() {
            mockMvc.perform(get("/api/orders/my"))
                .andExpect(status().isUnauthorized)
        }

        @Test
        fun `unsynced user without role gets 403 on domain endpoint`() {
            mockMvc.perform(
                get("/api/orders/my")
                    .header("Authorization", "Bearer unsynced-token")
            ).andExpect(status().isForbidden)
        }

        @Test
        fun `customer can access domain endpoint`() {
            mockMvc.perform(
                get("/api/orders/my")
                    .header("Authorization", "Bearer customer-token")
            ).andExpect(status().isOk)
        }
    }

    @Nested
    @DisplayName("Vendor Endpoints (/api/vendor/**)")
    inner class VendorEndpointTests {

        @Test
        fun `customer gets 403 on vendor endpoint`() {
            mockMvc.perform(
                get("/api/vendor/role-probe")
                    .header("Authorization", "Bearer customer-token")
            ).andExpect(status().isForbidden)
        }

        @Test
        fun `vendor can access vendor endpoint`() {
            mockMvc.perform(
                get("/api/vendor/role-probe")
                    .header("Authorization", "Bearer vendor-token")
            ).andExpect(status().isOk)
        }
    }

    @Nested
    @DisplayName("Admin Endpoints (/api/admin/**)")
    inner class AdminEndpointTests {

        @Test
        fun `customer gets 403 on admin endpoint`() {
            mockMvc.perform(
                get("/api/admin/security-test")
                    .header("Authorization", "Bearer customer-token")
            ).andExpect(status().isForbidden)
        }

        @Test
        fun `vendor gets 403 on admin endpoint`() {
            mockMvc.perform(
                get("/api/admin/security-test")
                    .header("Authorization", "Bearer vendor-token")
            ).andExpect(status().isForbidden)
        }

        @Test
        fun `admin can access admin endpoint`() {
            mockMvc.perform(
                get("/api/admin/security-test")
                    .header("Authorization", "Bearer admin-token")
            ).andExpect(status().isOk)
        }
    }

    @Nested
    @DisplayName("Method-Level @PreAuthorize Enforcement")
    inner class MethodSecurityTests {

        @Test
        fun `customer gets 403 on method-guarded vendor-or-admin endpoint`() {
            mockMvc.perform(
                get("/api/reports/method-guarded")
                    .header("Authorization", "Bearer customer-token")
            ).andExpect(status().isForbidden)
        }

        @Test
        fun `vendor passes method-guarded vendor-or-admin endpoint`() {
            mockMvc.perform(
                get("/api/reports/method-guarded")
                    .header("Authorization", "Bearer vendor-token")
            ).andExpect(status().isOk)
        }
    }
}
