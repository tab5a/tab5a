package com.tab5a.backend.onboarding

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.ninjasquad.springmockk.SpykBean
import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.discovery.repository.KitchenRepository
import com.tab5a.backend.identity.repository.AuditLogRepository
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.onboarding.dto.SubmitVendorApplicationRequest
import com.tab5a.backend.onboarding.dto.VendorApplicationDecision
import com.tab5a.backend.onboarding.dto.VendorApplicationDecisionRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.PhoneVerificationChallenge
import com.tab5a.backend.onboarding.model.PhoneVerificationStatus
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.notification.repository.VendorNotificationRepository
import com.tab5a.backend.onboarding.model.VendorKycDocument
import com.tab5a.backend.onboarding.repository.PhoneVerificationChallengeRepository
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import com.tab5a.backend.onboarding.repository.VendorKycDocumentRepository
import com.tab5a.backend.onboarding.service.AdminVendorApplicationService
import com.tab5a.backend.onboarding.service.VendorApplicationService
import com.tab5a.backend.onboarding.service.notification.VendorApplicationDecidedEvent
import com.tab5a.backend.onboarding.service.notification.VendorDecisionNotificationService
import io.mockk.every
import io.mockk.slot
import io.mockk.verify
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doThrow
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.mockito.ArgumentMatchers
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.boot.test.mock.mockito.SpyBean
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.test.context.TestPropertySource
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.UUID

// Integration tests verifying Flyway V1-V7 + Hibernate schema validation, real JPA specs,
// applicant lifecycle ordering, and post-commit transactional notification/rollback isolation
@SpringBootTest
@TestPropertySource(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:onboarding_flyway_test;DB_CLOSE_DELAY=-1;MODE=MySQL;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "app.admin.seed-email=",
        // backend/.env is loaded into tests too; the kitchen seed would add rows this test can't clean up
        "app.discovery.seed-kitchens=false",
        "app.orders.timer-enabled=false"
    ]
)
class VendorOnboardingIntegrationTest {

    @MockBean
    private lateinit var firebaseApp: FirebaseApp

    @MockBean
    private lateinit var firebaseAuth: FirebaseAuth

    @SpykBean
    private lateinit var notificationService: VendorDecisionNotificationService

    @SpyBean
    private lateinit var auditLogService: AuditLogService

    @Autowired
    private lateinit var flyway: Flyway

    @Autowired
    private lateinit var vendorApplicationService: VendorApplicationService

    @Autowired
    private lateinit var adminVendorApplicationService: AdminVendorApplicationService

    @Autowired
    private lateinit var vendorApplicationRepository: VendorApplicationRepository

    @Autowired
    private lateinit var vendorKycDocumentRepository: VendorKycDocumentRepository

    @Autowired
    private lateinit var phoneVerificationChallengeRepository: PhoneVerificationChallengeRepository

    @Autowired
    private lateinit var userRepository: UserRepository

    @Autowired
    private lateinit var auditLogRepository: AuditLogRepository

    @Autowired
    private lateinit var kitchenRepository: KitchenRepository

    @Autowired
    private lateinit var vendorNotificationRepository: VendorNotificationRepository

    @BeforeEach
    fun setUp() {
        // rows that point at users go first: approving a vendor now also creates a kitchen and a notification
        auditLogRepository.deleteAll()
        vendorKycDocumentRepository.deleteAll()
        phoneVerificationChallengeRepository.deleteAll()
        vendorNotificationRepository.deleteAll()
        kitchenRepository.deleteAll()
        vendorApplicationRepository.deleteAll()
        userRepository.deleteAll()
    }

    private fun createUser(
        uid: String,
        email: String,
        name: String,
        role: Role = Role.CUSTOMER
    ): User = userRepository.save(
        User(
            firebaseUid = uid,
            email = email,
            name = name,
            role = role
        )
    )

    private fun submitRequest(
        userId: Long,
        kitchenName: String = "Mama's Kitchen",
        phoneNumber: String = "+201012345678",
        neighborhoodArea: String = "Smouha",
        exactAddress: String = "12 Victor Emanuel St, Apt 4",
        primaryCategory: CulinaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio: String? = "Authentic Alexandria home cooking"
    ): SubmitVendorApplicationRequest {
        val now = Instant.now()
        val challenge = phoneVerificationChallengeRepository.save(
            PhoneVerificationChallenge(
                id = UUID.randomUUID().toString(),
                userId = userId,
                phoneNumber = phoneNumber.trim(),
                codeHash = "0".repeat(64),
                status = PhoneVerificationStatus.VERIFIED,
                expiresAt = now.plusSeconds(600),
                verifiedAt = now,
                createdAt = now
            )
        )
        fun draft(type: KycDocumentType) = vendorKycDocumentRepository.save(
            VendorKycDocument(
                id = UUID.randomUUID().toString(),
                userId = userId,
                applicationId = null,
                documentType = type,
                objectKey = "kyc/$userId/${type.name.lowercase()}/${UUID.randomUUID()}.jpg",
                contentType = "image/jpeg",
                sizeBytes = 2048L,
                createdAt = now
            )
        )
        val front = draft(KycDocumentType.NATIONAL_ID_FRONT)
        val back = draft(KycDocumentType.NATIONAL_ID_BACK)
        val selfie = draft(KycDocumentType.SELFIE)

        return SubmitVendorApplicationRequest(
            kitchenName = kitchenName,
            phoneNumber = phoneNumber,
            neighborhoodArea = neighborhoodArea,
            exactAddress = exactAddress,
            primaryCategory = primaryCategory,
            kitchenBio = kitchenBio,
            acceptedTerms = true,
            phoneVerificationId = challenge.id,
            nationalIdFrontId = front.id,
            nationalIdBackId = back.id,
            selfieId = selfie.id
        )
    }

    // --- 1. Flyway Migration & Hibernate Schema Validation (TAB-161) ---

    @Test
    fun `Flyway applies V1 through V7 cleanly and Hibernate validates vendor_applications schema`() {
        val appliedVersions = flyway.info().applied().map { it.version.version }

        assertTrue(appliedVersions.containsAll(listOf("1", "2", "3", "4", "5", "6", "7", "28")))
        assertEquals(0L, vendorApplicationRepository.count())
    }

    // --- 2. Applicant Lifecycle & Deterministic Latest Ordering (TAB-163) ---

    @Test
    fun `applicant lifecycle submit then getMyLatest then withdraw then resubmit returns newest PENDING row`() {
        val customer = createUser("uid_cust_1", "salma@tab5a.com", "Salma Hassan", Role.CUSTOMER)

        val first = vendorApplicationService.submitApplication(
            customer.id,
            submitRequest(userId = customer.id, kitchenName = "First Kitchen")
        )
        assertEquals(VendorApplicationStatus.PENDING, first.status)
        assertEquals("First Kitchen", first.kitchenName)
        assertNotNull(first.phoneVerifiedAt)
        assertTrue(first.hasNationalIdFront)
        assertTrue(first.hasNationalIdBack)
        assertTrue(first.hasSelfie)

        val latestAfterFirst = vendorApplicationService.getMyLatestApplication(customer.id)
        assertEquals(first.applicationId, latestAfterFirst.applicationId)
        assertEquals(VendorApplicationStatus.PENDING, latestAfterFirst.status)

        // Duplicate PENDING application must be rejected with 409 Conflict
        val conflictEx = assertThrows(ResponseStatusException::class.java) {
            vendorApplicationService.submitApplication(
                customer.id,
                submitRequest(userId = customer.id, kitchenName = "Duplicate Kitchen")
            )
        }
        assertEquals(HttpStatus.CONFLICT, conflictEx.statusCode)

        // Withdraw first application (KYC audit records must be retained)
        val withdrawn = vendorApplicationService.withdrawApplication(customer.id, first.applicationId)
        assertEquals(VendorApplicationStatus.WITHDRAWN, withdrawn.status)
        assertTrue(withdrawn.hasNationalIdFront && withdrawn.hasNationalIdBack && withdrawn.hasSelfie)

        // Re-submit after withdrawal creates a new PENDING application row with fresh verification
        val second = vendorApplicationService.submitApplication(
            customer.id,
            submitRequest(userId = customer.id, kitchenName = "Second Kitchen")
        )
        assertTrue(second.applicationId > first.applicationId)
        assertEquals(VendorApplicationStatus.PENDING, second.status)

        // GET /me must deterministically return the newer PENDING application (not the withdrawn one)
        val latestAfterResubmit = vendorApplicationService.getMyLatestApplication(customer.id)
        assertEquals(second.applicationId, latestAfterResubmit.applicationId)
        assertEquals("Second Kitchen", latestAfterResubmit.kitchenName)
        assertEquals(VendorApplicationStatus.PENDING, latestAfterResubmit.status)
        assertEquals(2L, vendorApplicationRepository.count())
    }

    // --- 3. Real JPA Specification Filtering, Pagination, Sorting & Tab Counts (TAB-165) ---

    @Test
    fun `admin listApplications executes real JPA Specifications for filters, search, sorting, pagination, and counts`() {
        val u1 = createUser("uid_u1", "u1@tab5a.com", "Chef One")
        val u2 = createUser("uid_u2", "u2@tab5a.com", "Chef Two")
        val u3 = createUser("uid_u3", "u3@tab5a.com", "Chef Three")
        val u4 = createUser("uid_u4", "u4@tab5a.com", "Chef Four")

        val t1 = Instant.parse("2026-12-01T08:00:00Z")
        val t2 = Instant.parse("2026-12-01T09:00:00Z")
        val t3 = Instant.parse("2026-12-01T10:00:00Z")
        val t4 = Instant.parse("2026-12-01T11:00:00Z")

        vendorApplicationRepository.saveAll(
            listOf(
                VendorApplication(
                    userId = u1.id,
                    kitchenName = "Mama's Feasts",
                    phoneNumber = "+201012345671",
                    neighborhoodArea = "Smouha",
                    exactAddress = "Addr 1",
                    primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
                    status = VendorApplicationStatus.PENDING,
                    createdAt = t1,
                    updatedAt = t1
                ),
                VendorApplication(
                    userId = u2.id,
                    kitchenName = "Alexandria Sweets",
                    phoneNumber = "+201012345672",
                    neighborhoodArea = "Gleem",
                    exactAddress = "Addr 2",
                    primaryCategory = CulinaryCategory.SWEET_DESSERTS,
                    status = VendorApplicationStatus.APPROVED,
                    createdAt = t2,
                    updatedAt = t2
                ),
                VendorApplication(
                    userId = u3.id,
                    kitchenName = "Smouha Cloud Bowls",
                    phoneNumber = "+201012345673",
                    neighborhoodArea = "Smouha",
                    exactAddress = "Addr 3",
                    primaryCategory = CulinaryCategory.CLOUD_KITCHEN,
                    status = VendorApplicationStatus.REJECTED,
                    rejectionReason = "Incomplete details",
                    createdAt = t3,
                    updatedAt = t3
                ),
                VendorApplication(
                    userId = u4.id,
                    kitchenName = "Withdrawn Kitchen",
                    phoneNumber = "+201012345674",
                    neighborhoodArea = "Sidi Gaber",
                    exactAddress = "Addr 4",
                    primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
                    status = VendorApplicationStatus.WITHDRAWN,
                    createdAt = t4,
                    updatedAt = t4
                )
            )
        )

        // Unfiltered pagination + DESC sort + global status tab counts (excluding WITHDRAWN from tab counts)
        val firstPage = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = null,
            search = null,
            pageable = PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "createdAt"))
        )
        assertEquals(4L, firstPage.totalElements)
        assertEquals(2, firstPage.totalPages)
        assertTrue(firstPage.hasNext)
        assertEquals(listOf("Withdrawn Kitchen", "Smouha Cloud Bowls"), firstPage.content.map { it.kitchenName })
        assertEquals(1L, firstPage.pendingCount)
        assertEquals(1L, firstPage.approvedCount)
        assertEquals(1L, firstPage.rejectedCount)

        // ASC sort on second page
        val ascPage = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = null,
            search = null,
            pageable = PageRequest.of(1, 2, Sort.by(Sort.Direction.ASC, "createdAt"))
        )
        assertFalse(ascPage.hasNext)
        assertEquals(listOf("Smouha Cloud Bowls", "Withdrawn Kitchen"), ascPage.content.map { it.kitchenName })

        // Filter by status
        val pendingOnly = adminVendorApplicationService.listApplications(
            status = VendorApplicationStatus.PENDING,
            neighborhood = null,
            category = null,
            search = null,
            pageable = PageRequest.of(0, 10)
        )
        assertEquals(1L, pendingOnly.totalElements)
        assertEquals("Mama's Feasts", pendingOnly.content.single().kitchenName)

        // Case-insensitive neighborhood filter
        val smouhaApps = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = "  sMoUhA ",
            category = null,
            search = null,
            pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "createdAt"))
        )
        assertEquals(listOf("Mama's Feasts", "Smouha Cloud Bowls"), smouhaApps.content.map { it.kitchenName })

        // Category filter
        val dessertsOnly = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = CulinaryCategory.SWEET_DESSERTS,
            search = null,
            pageable = PageRequest.of(0, 10)
        )
        assertEquals(listOf("Alexandria Sweets"), dessertsOnly.content.map { it.kitchenName })

        // Case-insensitive search matching kitchenName
        val searchByKitchen = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = null,
            search = "MAMA",
            pageable = PageRequest.of(0, 10)
        )
        assertEquals(listOf("Mama's Feasts"), searchByKitchen.content.map { it.kitchenName })

        // Case-insensitive search matching neighborhoodArea
        val searchByArea = adminVendorApplicationService.listApplications(
            status = null,
            neighborhood = null,
            category = null,
            search = "gLeEm",
            pageable = PageRequest.of(0, 10)
        )
        assertEquals(listOf("Alexandria Sweets"), searchByArea.content.map { it.kitchenName })
    }

    // --- 4. Post-Commit Notification & Rollback Isolation (TAB-167) ---

    @Test
    fun `decideApplication APPROVED commits role upgrade and audit log and fires notification AFTER_COMMIT`() {
        val applicant = createUser("uid_app_1", "applicant1@tab5a.com", "Nourhan Ali", Role.CUSTOMER)
        val admin = createUser("uid_adm_1", "admin1@tab5a.com", "Admin Omar", Role.ADMIN)
        val submitted = vendorApplicationService.submitApplication(applicant.id, submitRequest(userId = applicant.id))

        val detail = adminVendorApplicationService.decideApplication(
            applicationId = submitted.applicationId,
            request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
            actingAdminId = admin.id
        )

        assertEquals(VendorApplicationStatus.APPROVED, detail.status)
        assertEquals(Role.VENDOR, detail.applicantRole)
        assertEquals(admin.id, detail.reviewedByAdminId)
        assertEquals("Admin Omar", detail.reviewedByAdminName)
        assertNotNull(detail.reviewedAt)
        assertNull(detail.rejectionReason)

        // Verify persisted DB state
        val persistedApp = vendorApplicationRepository.findById(submitted.applicationId).orElseThrow()
        val persistedUser = userRepository.findById(applicant.id).orElseThrow()
        val auditLogs = auditLogRepository.findAll()

        assertEquals(VendorApplicationStatus.APPROVED, persistedApp.status)
        assertEquals(Role.VENDOR, persistedUser.role)
        assertEquals(1, auditLogs.size)
        assertEquals(AuditAction.VENDOR_APPLICATION_APPROVED, auditLogs.single().action)
        assertEquals(admin.id, auditLogs.single().actorId)
        assertEquals(applicant.id, auditLogs.single().targetUserId)

        // Verify AFTER_COMMIT listener invoked notification service once with exact event
        val eventSlot = slot<VendorApplicationDecidedEvent>()
        verify(exactly = 1) { notificationService.notifyDecision(capture(eventSlot)) }
        assertEquals(submitted.applicationId, eventSlot.captured.applicationId)
        assertEquals(applicant.id, eventSlot.captured.userId)
        assertEquals(VendorApplicationStatus.APPROVED, eventSlot.captured.decision)
        assertNull(eventSlot.captured.rejectionReason)
    }

    @Test
    fun `decideApplication REJECTED commits rejection reason and audit log and fires notification AFTER_COMMIT`() {
        val applicant = createUser("uid_app_2", "applicant2@tab5a.com", "Mona Adel", Role.CUSTOMER)
        val admin = createUser("uid_adm_2", "admin2@tab5a.com", "Admin Omar", Role.ADMIN)
        val submitted = vendorApplicationService.submitApplication(applicant.id, submitRequest(userId = applicant.id))

        val detail = adminVendorApplicationService.decideApplication(
            applicationId = submitted.applicationId,
            request = VendorApplicationDecisionRequest(
                decision = VendorApplicationDecision.REJECTED,
                reason = "  Missing address building number  "
            ),
            actingAdminId = admin.id
        )

        assertEquals(VendorApplicationStatus.REJECTED, detail.status)
        assertEquals("Missing address building number", detail.rejectionReason)
        assertEquals(Role.CUSTOMER, detail.applicantRole)

        val persistedUser = userRepository.findById(applicant.id).orElseThrow()
        val auditLogs = auditLogRepository.findAll()
        assertEquals(Role.CUSTOMER, persistedUser.role)
        assertEquals(1, auditLogs.size)
        assertEquals(AuditAction.VENDOR_APPLICATION_REJECTED, auditLogs.single().action)

        val eventSlot = slot<VendorApplicationDecidedEvent>()
        verify(exactly = 1) { notificationService.notifyDecision(capture(eventSlot)) }
        assertEquals(VendorApplicationStatus.REJECTED, eventSlot.captured.decision)
        assertEquals("Missing address building number", eventSlot.captured.rejectionReason)
    }

    @Test
    fun `decideApplication rollback leaves DB untouched and does NOT fire AFTER_COMMIT notification`() {
        val applicant = createUser("uid_app_3", "applicant3@tab5a.com", "Heba Tarek", Role.CUSTOMER)
        val admin = createUser("uid_adm_3", "admin3@tab5a.com", "Admin Omar", Role.ADMIN)
        val submitted = vendorApplicationService.submitApplication(applicant.id, submitRequest(userId = applicant.id))

        doThrow(RuntimeException("Simulated audit log persistence failure"))
            .`when`(auditLogService)
            // createdAt defaults to Instant.now(), so it must be a matcher; the "?: value" fallbacks keep
            // Kotlin's null checks away from Mockito's matcher placeholders
            .record(
                ArgumentMatchers.eq(admin.id) ?: admin.id,
                ArgumentMatchers.eq(AuditAction.VENDOR_APPLICATION_APPROVED) ?: AuditAction.VENDOR_APPLICATION_APPROVED,
                ArgumentMatchers.eq(applicant.id) ?: applicant.id,
                ArgumentMatchers.isNull(),
                ArgumentMatchers.isNull(),
                ArgumentMatchers.any(Instant::class.java) ?: Instant.EPOCH
            )

        assertThrows(RuntimeException::class.java) {
            adminVendorApplicationService.decideApplication(
                applicationId = submitted.applicationId,
                request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
                actingAdminId = admin.id
            )
        }

        // Application & user role must remain rolled back
        val persistedApp = vendorApplicationRepository.findById(submitted.applicationId).orElseThrow()
        val persistedUser = userRepository.findById(applicant.id).orElseThrow()

        assertEquals(VendorApplicationStatus.PENDING, persistedApp.status)
        assertNull(persistedApp.reviewedByAdminId)
        assertNull(persistedApp.reviewedAt)
        assertEquals(Role.CUSTOMER, persistedUser.role)
        assertEquals(0L, auditLogRepository.count())

        // AFTER_COMMIT listener must NEVER fire when transaction rolls back
        verify(exactly = 0) { notificationService.notifyDecision(any()) }
    }

    @Test
    fun `notification failure in AFTER_COMMIT listener is isolated and does NOT rollback committed decision`() {
        val applicant = createUser("uid_app_4", "applicant4@tab5a.com", "Youssef Karim", Role.CUSTOMER)
        val admin = createUser("uid_adm_4", "admin4@tab5a.com", "Admin Omar", Role.ADMIN)
        val submitted = vendorApplicationService.submitApplication(applicant.id, submitRequest(userId = applicant.id))

        every {
            notificationService.notifyDecision(any())
        } throws RuntimeException("Simulated FCM outage")

        val detail = adminVendorApplicationService.decideApplication(
            applicationId = submitted.applicationId,
            request = VendorApplicationDecisionRequest(decision = VendorApplicationDecision.APPROVED),
            actingAdminId = admin.id
        )

        assertEquals(VendorApplicationStatus.APPROVED, detail.status)

        // Decision, role upgrade, and audit log must remain committed in DB
        val persistedApp = vendorApplicationRepository.findById(submitted.applicationId).orElseThrow()
        val persistedUser = userRepository.findById(applicant.id).orElseThrow()

        assertEquals(VendorApplicationStatus.APPROVED, persistedApp.status)
        assertEquals(Role.VENDOR, persistedUser.role)
        assertEquals(1L, auditLogRepository.count())

        verify(exactly = 1) { notificationService.notifyDecision(any()) }
    }
}
