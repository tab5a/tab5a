package com.tab5a.backend.onboarding.service

import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.onboarding.dto.VendorApplicationDecision
import com.tab5a.backend.onboarding.dto.VendorApplicationDecisionRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import com.tab5a.backend.onboarding.service.notification.VendorApplicationDecidedEvent
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.CriteriaQuery
import jakarta.persistence.criteria.Expression
import jakarta.persistence.criteria.Path
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.context.ApplicationEventPublisher
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.data.jpa.domain.Specification
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Optional

// unit tests for AdminVendorApplicationService (VEND-04, ADM-04, ADM-05, VEND-06)
class AdminVendorApplicationServiceTest {

    private lateinit var vendorApplicationRepository: VendorApplicationRepository
    private lateinit var userRepository: UserRepository
    private lateinit var kitchenRepository: KitchenRepository
    private lateinit var auditLogService: AuditLogService
    private lateinit var eventPublisher: ApplicationEventPublisher
    private lateinit var adminVendorApplicationService: AdminVendorApplicationService

    @BeforeEach
    fun setUp() {
        vendorApplicationRepository = mockk()
        userRepository = mockk()
        kitchenRepository = mockk(relaxed = true)
        every { kitchenRepository.findByOwnerUserId(any()) } returns null
        // a relaxed save() returns a plain Object, which can't be cast to Kitchen
        every { kitchenRepository.save(any()) } answers { firstArg() }
        auditLogService = mockk(relaxed = true)
        eventPublisher = mockk(relaxed = true)
        adminVendorApplicationService = AdminVendorApplicationService(
            vendorApplicationRepository,
            userRepository,
            kitchenRepository,
            auditLogService,
            eventPublisher
        )
    }

    private fun sampleUser(
        id: Long = 10L,
        role: Role = Role.CUSTOMER,
        name: String = "Salma Hassan",
        email: String = "salma@tab5a.com",
        isBanned: Boolean = false,
        deletedAt: Instant? = null
    ) = User(
        id = id,
        firebaseUid = "uid_$id",
        email = email,
        role = role,
        isBanned = isBanned,
        deletedAt = deletedAt,
        name = name
    )

    private fun sampleApplication(
        id: Long = 42L,
        userId: Long = 10L,
        status: VendorApplicationStatus = VendorApplicationStatus.PENDING,
        reviewedByAdminId: Long? = null,
        reviewedAt: Instant? = null,
        rejectionReason: String? = null
    ) = VendorApplication(
        id = id,
        userId = userId,
        kitchenName = "Mama's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "12 Victor Emanuel St, Apt 4",
        primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio = "Home cooked Egyptian dishes",
        acceptedTerms = true,
        status = status,
        reviewedByAdminId = reviewedByAdminId,
        reviewedAt = reviewedAt,
        rejectionReason = rejectionReason,
        createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z")
    )

    // --- listApplications (VEND-04 / TAB-56) ---

    @Test
    fun `listApplications returns paginated summaries with batched user lookup and tab counts`() {
        val pageable = PageRequest.of(0, 20)
        val app1 = sampleApplication(id = 1L, userId = 10L)
        val app2 = sampleApplication(id = 2L, userId = 10L) // duplicate userId to verify distinct()
        val app3 = sampleApplication(id = 3L, userId = 20L)
        val page = PageImpl(listOf(app1, app2, app3), pageable, 3L)

        val user10 = sampleUser(id = 10L, name = "", email = "blankname@tab5a.com")
        // user 20 intentionally missing to verify graceful fallback

        every { vendorApplicationRepository.findAll(any<Specification<VendorApplication>>(), pageable) } returns page
        every { userRepository.findAllById(listOf(10L, 20L)) } returns listOf(user10)
        every { vendorApplicationRepository.countByStatus(VendorApplicationStatus.PENDING) } returns 5L
        every { vendorApplicationRepository.countByStatus(VendorApplicationStatus.APPROVED) } returns 12L
        every { vendorApplicationRepository.countByStatus(VendorApplicationStatus.REJECTED) } returns 3L

        val result = adminVendorApplicationService.listApplications(
            status = VendorApplicationStatus.PENDING,
            neighborhood = "Smouha",
            category = CulinaryCategory.SAVORY_HOME_FEASTS,
            search = "Mama",
            pageable = pageable
        )

        assertEquals(3, result.content.size)
        assertEquals("blankname@tab5a.com", result.content[0].applicantName)
        assertEquals("blankname@tab5a.com", result.content[0].applicantEmail)
        assertEquals("Unknown Applicant", result.content[2].applicantName)
        assertEquals("", result.content[2].applicantEmail)

        assertEquals(0, result.page)
        assertEquals(20, result.size)
        assertEquals(3L, result.totalElements)
        assertEquals(1, result.totalPages)
        assertFalse(result.hasNext)
        assertEquals(5L, result.pendingCount)
        assertEquals(12L, result.approvedCount)
        assertEquals(3L, result.rejectedCount)

        verify(exactly = 1) { userRepository.findAllById(listOf(10L, 20L)) }
    }

    @Test
    fun `listApplications includes reviewer identity and timestamp for decided cards`() {
        val pageable = PageRequest.of(0, 20)
        val reviewedAt = Instant.parse("2026-12-02T12:00:00Z")
        val approved = sampleApplication(
            id = 42L,
            userId = 10L,
            status = VendorApplicationStatus.APPROVED,
            reviewedByAdminId = 1L,
            reviewedAt = reviewedAt
        )
        val pending = sampleApplication(id = 43L, userId = 10L)
        val applicant = sampleUser(id = 10L, name = "Applicant")
        val reviewer = sampleUser(id = 1L, role = Role.ADMIN, name = "Admin Lead")
        every {
            vendorApplicationRepository.findAll(any<Specification<VendorApplication>>(), pageable)
        } returns PageImpl(listOf(approved, pending), pageable, 2L)
        every { userRepository.findAllById(listOf(10L, 1L)) } returns listOf(applicant, reviewer)
        every { vendorApplicationRepository.countByStatus(any()) } returns 0L

        val result = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = null,
            search = null,
            pageable = pageable
        )

        val approvedSummary = result.content.first()
        assertEquals(1L, approvedSummary.reviewedByAdminId)
        assertEquals("Admin Lead", approvedSummary.reviewedByAdminName)
        assertEquals(reviewedAt, approvedSummary.reviewedAt)
        assertNull(result.content.last().reviewedByAdminId)
        assertNull(result.content.last().reviewedByAdminName)
        assertNull(result.content.last().reviewedAt)
        verify(exactly = 1) { userRepository.findAllById(listOf(10L, 1L)) }
    }

    @Test
    fun `listApplications skips user batch lookup when page is empty`() {
        val pageable = PageRequest.of(0, 20)
        every { vendorApplicationRepository.findAll(any<Specification<VendorApplication>>(), pageable) } returns
            PageImpl(emptyList(), pageable, 0L)
        every { vendorApplicationRepository.countByStatus(any()) } returns 0L

        val result = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = "   ",
            category = null,
            search = "",
            pageable = pageable
        )

        assertTrue(result.content.isEmpty())
        assertEquals(0L, result.totalElements)
        verify(exactly = 0) { userRepository.findAllById(any()) }
    }

    @Test
    fun `listApplications specification builds predicates for all optional filters`() {
        val pageable = PageRequest.of(0, 10)
        val specSlot = slot<Specification<VendorApplication>>()
        every { vendorApplicationRepository.findAll(capture(specSlot), pageable) } returns
            PageImpl(emptyList(), pageable, 0L)
        every { vendorApplicationRepository.countByStatus(any()) } returns 0L

        adminVendorApplicationService.listApplications(
            status = VendorApplicationStatus.PENDING,
            neighborhood = " Smouha ",
            category = CulinaryCategory.CLOUD_KITCHEN,
            search = " Tagine ",
            pageable = pageable
        )

        val root = mockk<Root<VendorApplication>>()
        val query = mockk<CriteriaQuery<*>>()
        val cb = mockk<CriteriaBuilder>()
        val statusPath = mockk<Path<VendorApplicationStatus>>()
        val categoryPath = mockk<Path<CulinaryCategory>>()
        val stringPath = mockk<Path<String>>()
        val lowerExpr = mockk<Expression<String>>()
        val predicate = mockk<Predicate>()

        every { root.get<VendorApplicationStatus>("status") } returns statusPath
        every { root.get<CulinaryCategory>("primaryCategory") } returns categoryPath
        every { root.get<String>("neighborhoodArea") } returns stringPath
        every { root.get<String>("kitchenName") } returns stringPath
        every { cb.lower(stringPath) } returns lowerExpr
        every { cb.equal(statusPath, VendorApplicationStatus.PENDING) } returns predicate
        every { cb.like(lowerExpr, "%smouha%", '!') } returns predicate
        every { cb.equal(categoryPath, CulinaryCategory.CLOUD_KITCHEN) } returns predicate
        every { cb.like(lowerExpr, "%tagine%") } returns predicate
        every { cb.or(predicate, predicate) } returns predicate
        every { cb.and(*anyVararg()) } returns predicate

        val built = specSlot.captured.toPredicate(root, query, cb)

        assertNotNull(built)
        verify(exactly = 1) { cb.equal(statusPath, VendorApplicationStatus.PENDING) }
        verify(exactly = 1) { cb.like(lowerExpr, "%smouha%", '!') }
        verify(exactly = 1) { cb.equal(categoryPath, CulinaryCategory.CLOUD_KITCHEN) }
        verify(exactly = 2) { cb.like(lowerExpr, "%tagine%") }
    }

    // --- getApplicationDetail (VEND-04 / TAB-56) ---

    @Test
    fun `getApplicationDetail returns full detail with private exactAddress and skips reviewer lookup when pending`() {
        val app = sampleApplication(id = 42L, userId = 10L, reviewedByAdminId = null)
        val applicant = sampleUser(id = 10L, name = "Salma Hassan", email = "salma@tab5a.com", role = Role.CUSTOMER)

        every { vendorApplicationRepository.findById(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(applicant)

        val detail = adminVendorApplicationService.getApplicationDetail(42L)

        assertEquals(42L, detail.applicationId)
        assertEquals("Salma Hassan", detail.applicantName)
        assertEquals("salma@tab5a.com", detail.applicantEmail)
        assertEquals(Role.CUSTOMER, detail.applicantRole)
        assertEquals("12 Victor Emanuel St, Apt 4", detail.exactAddress)
        assertNull(detail.reviewedByAdminId)
        assertNull(detail.reviewedByAdminName)

        verify(exactly = 1) { userRepository.findById(10L) }
    }

    @Test
    fun `getApplicationDetail loads reviewer name when application was reviewed`() {
        val reviewedAt = Instant.parse("2026-12-02T14:00:00Z")
        val app = sampleApplication(
            id = 42L,
            userId = 10L,
            status = VendorApplicationStatus.REJECTED,
            reviewedByAdminId = 1L,
            reviewedAt = reviewedAt,
            rejectionReason = "Unclear address"
        )
        val applicant = sampleUser(id = 10L, name = "Salma Hassan")
        val reviewer = sampleUser(id = 1L, role = Role.ADMIN, name = "Admin Ali", email = "ali@tab5a.com")

        every { vendorApplicationRepository.findById(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(applicant)
        every { userRepository.findById(1L) } returns Optional.of(reviewer)

        val detail = adminVendorApplicationService.getApplicationDetail(42L)

        assertEquals(1L, detail.reviewedByAdminId)
        assertEquals("Admin Ali", detail.reviewedByAdminName)
        assertEquals(reviewedAt, detail.reviewedAt)
        assertEquals("Unclear address", detail.rejectionReason)
    }

    @Test
    fun `getApplicationDetail handles missing applicant and missing reviewer gracefully`() {
        val app = sampleApplication(id = 42L, userId = 10L, reviewedByAdminId = 99L)
        every { vendorApplicationRepository.findById(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.empty()
        every { userRepository.findById(99L) } returns Optional.empty()

        val detail = adminVendorApplicationService.getApplicationDetail(42L)

        assertEquals("Unknown Applicant", detail.applicantName)
        assertEquals("", detail.applicantEmail)
        assertNull(detail.applicantRole)
        assertEquals(99L, detail.reviewedByAdminId)
        assertNull(detail.reviewedByAdminName)
    }

    @Test
    fun `getApplicationDetail throws 404 when application does not exist`() {
        every { vendorApplicationRepository.findById(999L) } returns Optional.empty()

        val ex = assertThrows<ResponseStatusException> {
            adminVendorApplicationService.getApplicationDetail(999L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    // --- decideApplication (ADM-05 / TAB-60, ADM-04 / TAB-61, VEND-06 / TAB-58) ---

    @Test
    fun `decideApplication APPROVED promotes CUSTOMER to VENDOR, audits, and publishes event`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        val applicant = sampleUser(id = 10L, role = Role.CUSTOMER)
        val admin = sampleUser(id = 1L, role = Role.ADMIN, name = "Admin Ali")
        val eventSlot = slot<VendorApplicationDecidedEvent>()

        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(applicant)
        every { userRepository.findById(1L) } returns Optional.of(admin)
        every { userRepository.save(any()) } answers { firstArg() }
        every { vendorApplicationRepository.save(any()) } answers { firstArg() }
        every { eventPublisher.publishEvent(capture(eventSlot)) } returns Unit

        val result = adminVendorApplicationService.decideApplication(
            applicationId = 42L,
            request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
            actingAdminId = 1L
        )

        assertEquals(VendorApplicationStatus.APPROVED, result.status)
        assertEquals(Role.VENDOR, result.applicantRole)
        assertEquals(1L, result.reviewedByAdminId)
        assertEquals("Admin Ali", result.reviewedByAdminName)
        assertNotNull(result.reviewedAt)
        assertNull(result.rejectionReason)

        verify(exactly = 1) { userRepository.save(match { it.id == 10L && it.role == Role.VENDOR }) }
        verify(exactly = 1) {
            vendorApplicationRepository.save(
                match {
                    it.id == 42L &&
                        it.status == VendorApplicationStatus.APPROVED &&
                        it.reviewedByAdminId == 1L &&
                        it.reviewedAt != null &&
                        it.rejectionReason == null
                }
            )
        }
        verify(exactly = 1) {
            auditLogService.record(
                actorId = 1L,
                action = AuditAction.VENDOR_APPLICATION_APPROVED,
                targetUserId = 10L,
                targetMenuItemId = null,
                reason = null,
                createdAt = any()
            )
        }
        verify(exactly = 1) { eventPublisher.publishEvent(any<VendorApplicationDecidedEvent>()) }
        assertEquals(42L, eventSlot.captured.applicationId)
        assertEquals(10L, eventSlot.captured.userId)
        assertEquals(VendorApplicationStatus.APPROVED, eventSlot.captured.decision)
        assertNull(eventSlot.captured.rejectionReason)
    }

    @Test
    fun `decideApplication APPROVED does not downgrade an ADMIN applicant to VENDOR`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        val adminApplicant = sampleUser(id = 10L, role = Role.ADMIN, name = "Super Admin")
        val reviewer = sampleUser(id = 1L, role = Role.ADMIN, name = "Reviewer Admin")

        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(adminApplicant)
        every { userRepository.findById(1L) } returns Optional.of(reviewer)
        every { vendorApplicationRepository.save(any()) } answers { firstArg() }

        val result = adminVendorApplicationService.decideApplication(
            applicationId = 42L,
            request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
            actingAdminId = 1L
        )

        assertEquals(Role.ADMIN, adminApplicant.role)
        assertEquals(Role.ADMIN, result.applicantRole)
        assertEquals(VendorApplicationStatus.APPROVED, result.status)
        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 1) { vendorApplicationRepository.save(any()) }
        verify(exactly = 1) {
            auditLogService.record(1L, AuditAction.VENDOR_APPLICATION_APPROVED, 10L, null, null, any())
        }
        verify(exactly = 1) { eventPublisher.publishEvent(any<VendorApplicationDecidedEvent>()) }
    }

    @Test
    fun `decideApplication REJECTED trims reason, keeps CUSTOMER role, audits, and publishes event`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        val applicant = sampleUser(id = 10L, role = Role.CUSTOMER)
        val admin = sampleUser(id = 1L, role = Role.ADMIN, name = "Admin Ali")
        val eventSlot = slot<VendorApplicationDecidedEvent>()

        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(applicant)
        every { userRepository.findById(1L) } returns Optional.of(admin)
        every { vendorApplicationRepository.save(any()) } answers { firstArg() }
        every { eventPublisher.publishEvent(capture(eventSlot)) } returns Unit

        val result = adminVendorApplicationService.decideApplication(
            applicationId = 42L,
            request = VendorApplicationDecisionRequest(
                decision = VendorApplicationDecision.REJECTED,
                reason = "  Missing neighborhood details  "
            ),
            actingAdminId = 1L
        )

        assertEquals(VendorApplicationStatus.REJECTED, result.status)
        assertEquals(Role.CUSTOMER, applicant.role)
        assertEquals("Missing neighborhood details", result.rejectionReason)
        assertEquals(1L, result.reviewedByAdminId)
        assertNotNull(result.reviewedAt)

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 1) {
            vendorApplicationRepository.save(
                match {
                    it.status == VendorApplicationStatus.REJECTED &&
                        it.rejectionReason == "Missing neighborhood details"
                }
            )
        }
        verify(exactly = 1) {
            auditLogService.record(
                actorId = 1L,
                action = AuditAction.VENDOR_APPLICATION_REJECTED,
                targetUserId = 10L,
                targetMenuItemId = null,
                reason = null,
                createdAt = any()
            )
        }
        assertEquals(VendorApplicationStatus.REJECTED, eventSlot.captured.decision)
        assertEquals("Missing neighborhood details", eventSlot.captured.rejectionReason)
    }

    @Test
    fun `decideApplication REJECTED throws 400 when reason is null or blank with zero side effects`() {
        for (badReason in listOf(null, "", "   \t  ")) {
            val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
            every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
            every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L))

            val ex = assertThrows<ResponseStatusException> {
                adminVendorApplicationService.decideApplication(
                    applicationId = 42L,
                    request = VendorApplicationDecisionRequest(
                        decision = VendorApplicationDecision.REJECTED,
                        reason = badReason
                    ),
                    actingAdminId = 1L
                )
            }

            assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        }

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }

    @Test
    fun `decideApplication throws 409 when application is not PENDING with zero side effects`() {
        for (nonPending in listOf(
            VendorApplicationStatus.APPROVED,
            VendorApplicationStatus.REJECTED,
            VendorApplicationStatus.WITHDRAWN
        )) {
            val app = sampleApplication(id = 42L, userId = 10L, status = nonPending)
            every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)

            val ex = assertThrows<ResponseStatusException> {
                adminVendorApplicationService.decideApplication(
                    applicationId = 42L,
                    request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                    actingAdminId = 1L
                )
            }

            assertEquals(HttpStatus.CONFLICT, ex.statusCode, "Expected 409 for status $nonPending")
        }

        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }

    @Test
    fun `decideApplication throws 404 when application does not exist`() {
        every { vendorApplicationRepository.findByIdForUpdate(999L) } returns Optional.empty()

        val ex = assertThrows<ResponseStatusException> {
            adminVendorApplicationService.decideApplication(
                applicationId = 999L,
                request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                actingAdminId = 1L
            )
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }

    @Test
    fun `decideApplication throws 404 when applicant user does not exist`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.empty()

        val ex = assertThrows<ResponseStatusException> {
            adminVendorApplicationService.decideApplication(
                applicationId = 42L,
                request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                actingAdminId = 1L
            )
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }

    @Test
    fun `decideApplication APPROVED throws 409 when applicant is banned`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, isBanned = true))

        val ex = assertThrows<ResponseStatusException> {
            adminVendorApplicationService.decideApplication(
                applicationId = 42L,
                request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                actingAdminId = 1L
            )
        }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }

    @Test
    fun `decideApplication APPROVED throws 409 when applicant is soft-deleted`() {
        val app = sampleApplication(id = 42L, userId = 10L, status = VendorApplicationStatus.PENDING)
        every { vendorApplicationRepository.findByIdForUpdate(42L) } returns Optional.of(app)
        every { userRepository.findById(10L) } returns Optional.of(
            sampleUser(id = 10L, deletedAt = Instant.now())
        )

        val ex = assertThrows<ResponseStatusException> {
            adminVendorApplicationService.decideApplication(
                applicationId = 42L,
                request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                actingAdminId = 1L
            )
        }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(exactly = 0) { userRepository.save(any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
        verify(exactly = 0) { auditLogService.record(any(), any(), any(), any(), any(), any()) }
        verify(exactly = 0) { eventPublisher.publishEvent(any<Any>()) }
    }
}
