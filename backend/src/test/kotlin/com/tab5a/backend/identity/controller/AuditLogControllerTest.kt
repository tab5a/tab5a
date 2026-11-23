package com.tab5a.backend.identity.controller

import com.ninjasquad.springmockk.MockkBean
import com.tab5a.backend.config.FirebaseConfig
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.AuditLog
import com.tab5a.backend.identity.service.AuditLogService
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
import org.springframework.security.test.context.support.WithMockUser
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.time.Instant

@WebMvcTest(controllers = [AuditLogController::class])
@Import(SecurityConfig::class)
class AuditLogControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockkBean
    private lateinit var auditLogService: AuditLogService

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseTokenFilter: FirebaseTokenFilter

    @MockkBean(relaxed = true, relaxUnitFun = true)
    private lateinit var firebaseConfig: FirebaseConfig

    @BeforeEach
    fun setUp() {
        every { firebaseTokenFilter.doFilter(any(), any(), any()) } answers {
            val req = firstArg<ServletRequest>()
            val res = secondArg<ServletResponse>()
            val chain = thirdArg<FilterChain>()
            chain.doFilter(req, res)
        }
    }

    @Test
    fun `unauthenticated request returns 401`() {
        mockMvc.perform(get("/api/admin/audit-logs"))
            .andExpect(status().isUnauthorized)
    }

    @Test
    @WithMockUser(roles = ["CUSTOMER"])
    fun `customer request returns 403`() {
        mockMvc.perform(get("/api/admin/audit-logs"))
            .andExpect(status().isForbidden)
    }

    @Test
    @WithMockUser(roles = ["VENDOR"])
    fun `vendor request returns 403`() {
        mockMvc.perform(get("/api/admin/audit-logs"))
            .andExpect(status().isForbidden)
    }

    @Test
    @WithMockUser(roles = ["ADMIN"])
    fun `admin request returns 200 with paginated audit logs`() {
        val log = AuditLog(
            id = 10L,
            actorId = 1L,
            action = AuditAction.USER_PROMOTED,
            targetUserId = 2L,
            createdAt = Instant.parse("2026-11-23T00:00:00Z")
        )
        val pageable = PageRequest.of(0, 20)
        val page = PageImpl(listOf(log), pageable, 1)
        every { auditLogService.getAuditLogs(any()) } returns page

        mockMvc.perform(get("/api/admin/audit-logs?page=0&size=20"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content[0].id").value(10))
            .andExpect(jsonPath("$.content[0].actorId").value(1))
            .andExpect(jsonPath("$.content[0].action").value("USER_PROMOTED"))
            .andExpect(jsonPath("$.content[0].targetUserId").value(2))
    }
}