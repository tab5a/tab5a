package com.tab5a.backend.onboarding.service

import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.onboarding.dto.SubmitVendorApplicationRequest
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import com.tab5a.backend.onboarding.model.VendorKycDocument
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.Optional

// unit tests for VendorApplicationService (VEND-01 & VEND-03)
class VendorApplicationServiceTest {

    private lateinit var vendorApplicationRepository: VendorApplicationRepository
    private lateinit var userRepository: UserRepository
    private lateinit var vendorKycService: VendorKycService
    private lateinit var whatsAppPhoneVerificationService: WhatsAppPhoneVerificationService
    private lateinit var vendorApplicationService: VendorApplicationService

    private val verifiedAt = Instant.parse("2026-12-01T09:55:00Z")

    private fun sampleBundle(userId: Long = 10L) = KycDocumentBundle(
        front = VendorKycDocument("doc-front", userId, null, KycDocumentType.NATIONAL_ID_FRONT, "kyc/$userId/front.jpg", "image/jpeg", 1024),
        back = VendorKycDocument("doc-back", userId, null, KycDocumentType.NATIONAL_ID_BACK, "kyc/$userId/back.jpg", "image/jpeg", 1024),
        selfie = VendorKycDocument("doc-selfie", userId, null, KycDocumentType.SELFIE, "kyc/$userId/selfie.jpg", "image/jpeg", 2048)
    )

    @BeforeEach
    fun setUp() {
        vendorApplicationRepository = mockk()
        userRepository = mockk()
        vendorKycService = mockk(relaxUnitFun = true)
        whatsAppPhoneVerificationService = mockk()
        every { vendorKycService.resolveAndValidateDrafts(any(), any(), any(), any()) } returns sampleBundle()
        every { whatsAppPhoneVerificationService.verifyAndConsume(any(), any(), any()) } returns verifiedAt
        vendorApplicationService = VendorApplicationService(
            vendorApplicationRepository,
            userRepository,
            vendorKycService,
            whatsAppPhoneVerificationService
        )
    }

    private fun validRequest(
        kitchenBio: String? = "  Authentic Alexandrian home meals  ",
        acceptedTerms: Boolean = true
    ) = SubmitVendorApplicationRequest(
        kitchenName = "  Mama's Kitchen  ",
        phoneNumber = " +201012345678 ",
        neighborhoodArea = "  Smouha  ",
        exactAddress = "  12 Victor Emanuel St, Apt 4  ",
        primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio = kitchenBio,
        acceptedTerms = acceptedTerms,
        phoneVerificationId = "ver-123",
        nationalIdFrontId = "doc-front",
        nationalIdBackId = "doc-back",
        selfieId = "doc-selfie"
    )

    private fun sampleUser(
        id: Long = 10L,
        role: Role = Role.CUSTOMER,
        isBanned: Boolean = false,
        deletedAt: Instant? = null
    ) = User(
        id = id,
        firebaseUid = "uid_$id",
        email = "user$id@tab5a.com",
        role = role,
        isBanned = isBanned,
        deletedAt = deletedAt,
        name = "Test User"
    )

    private fun sampleApplication(
        id: Long = 50L,
        userId: Long = 10L,
        status: VendorApplicationStatus = VendorApplicationStatus.PENDING,
        rejectionReason: String? = null,
        reviewedAt: Instant? = null
    ) = VendorApplication(
        id = id,
        userId = userId,
        kitchenName = "Mama's Kitchen",
        phoneNumber = "+201012345678",
        neighborhoodArea = "Smouha",
        exactAddress = "12 Victor Emanuel St, Apt 4",
        primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
        kitchenBio = "Home cooked food",
        acceptedTerms = true,
        status = status,
        rejectionReason = rejectionReason,
        reviewedAt = reviewedAt,
        createdAt = Instant.parse("2026-12-01T10:00:00Z"),
        updatedAt = Instant.parse("2026-12-01T10:00:00Z")
    )

    // --- submitApplication (VEND-01 / TAB-53) ---

    @Test
    fun `submitApplication persists trimmed PENDING application for eligible customer`() {
        val customer = sampleUser(id = 10L, role = Role.CUSTOMER)
        val savedSlot = slot<VendorApplication>()

        every { userRepository.findById(10L) } returns Optional.of(customer)
        every { vendorApplicationRepository.existsByUserIdAndStatus(10L, VendorApplicationStatus.PENDING) } returns false
        every { vendorApplicationRepository.save(capture(savedSlot)) } answers {
            val captured = savedSlot.captured
            VendorApplication(
                id = 101L,
                userId = captured.userId,
                kitchenName = captured.kitchenName,
                phoneNumber = captured.phoneNumber,
                neighborhoodArea = captured.neighborhoodArea,
                exactAddress = captured.exactAddress,
                primaryCategory = captured.primaryCategory,
                kitchenBio = captured.kitchenBio,
                acceptedTerms = captured.acceptedTerms,
                status = captured.status,
                createdAt = captured.createdAt,
                updatedAt = captured.updatedAt
            )
        }

        val response = vendorApplicationService.submitApplication(10L, validRequest())

        assertEquals(101L, response.applicationId)
        assertEquals("Mama's Kitchen", response.kitchenName)
        assertEquals("+201012345678", response.phoneNumber)
        assertEquals("Smouha", response.neighborhoodArea)
        assertEquals(CulinaryCategory.SAVORY_HOME_FEASTS, response.primaryCategory)
        assertEquals("Authentic Alexandrian home meals", response.kitchenBio)
        assertEquals(VendorApplicationStatus.PENDING, response.status)
        assertNull(response.reviewedAt)
        assertNull(response.rejectionReason)

        assertEquals("12 Victor Emanuel St, Apt 4", savedSlot.captured.exactAddress)
        assertTrue(savedSlot.captured.acceptedTerms)
        verify(exactly = 1) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication normalizes whitespace-only kitchenBio to null`() {
        val customer = sampleUser(id = 10L, role = Role.CUSTOMER)
        val savedSlot = slot<VendorApplication>()

        every { userRepository.findById(10L) } returns Optional.of(customer)
        every { vendorApplicationRepository.existsByUserIdAndStatus(10L, VendorApplicationStatus.PENDING) } returns false
        every { vendorApplicationRepository.save(capture(savedSlot)) } answers { savedSlot.captured }

        val response = vendorApplicationService.submitApplication(10L, validRequest(kitchenBio = "    "))

        assertNull(savedSlot.captured.kitchenBio)
        assertNull(response.kitchenBio)
    }

    @Test
    fun `submitApplication throws 404 when user does not exist`() {
        every { userRepository.findById(999L) } returns Optional.empty()

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(999L, validRequest())
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.existsByUserIdAndStatus(any(), any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 403 when user is banned`() {
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, isBanned = true))

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest())
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 403 when user is soft-deleted`() {
        every { userRepository.findById(10L) } returns Optional.of(
            sampleUser(id = 10L, deletedAt = Instant.now())
        )

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest())
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 403 when user is already a VENDOR`() {
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, role = Role.VENDOR))

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest())
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 403 when user is an ADMIN`() {
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, role = Role.ADMIN))

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest())
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 400 when partner terms are not accepted`() {
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, role = Role.CUSTOMER))

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest(acceptedTerms = false))
        }

        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.existsByUserIdAndStatus(any(), any()) }
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `submitApplication throws 409 when user already has a PENDING application`() {
        every { userRepository.findById(10L) } returns Optional.of(sampleUser(id = 10L, role = Role.CUSTOMER))
        every { vendorApplicationRepository.existsByUserIdAndStatus(10L, VendorApplicationStatus.PENDING) } returns true

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.submitApplication(10L, validRequest())
        }

        assertEquals(HttpStatus.CONFLICT, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    // --- getMyLatestApplication (VEND-03 / TAB-55) ---

    @Test
    fun `getMyLatestApplication returns latest application including rejection reason`() {
        val reviewedAt = Instant.parse("2026-12-02T12:00:00Z")
        val latest = sampleApplication(
            id = 77L,
            userId = 10L,
            status = VendorApplicationStatus.REJECTED,
            rejectionReason = "Incomplete address",
            reviewedAt = reviewedAt
        )
        every { vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(10L) } returns latest

        val response = vendorApplicationService.getMyLatestApplication(10L)

        assertEquals(77L, response.applicationId)
        assertEquals(VendorApplicationStatus.REJECTED, response.status)
        assertEquals("Incomplete address", response.rejectionReason)
        assertEquals(reviewedAt, response.reviewedAt)
    }

    @Test
    fun `getMyLatestApplication throws 404 when user has never applied`() {
        every { vendorApplicationRepository.findFirstByUserIdOrderByCreatedAtDescIdDesc(10L) } returns null

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.getMyLatestApplication(10L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
    }

    // --- withdrawApplication (VEND-03 / TAB-55) ---

    @Test
    fun `withdrawApplication transitions owner's PENDING application to WITHDRAWN`() {
        val pending = sampleApplication(id = 50L, userId = 10L, status = VendorApplicationStatus.PENDING)
        every { vendorApplicationRepository.findById(50L) } returns Optional.of(pending)
        every { vendorApplicationRepository.save(any()) } answers { firstArg() }

        val response = vendorApplicationService.withdrawApplication(userId = 10L, applicationId = 50L)

        assertEquals(50L, response.applicationId)
        assertEquals(VendorApplicationStatus.WITHDRAWN, response.status)
        verify(exactly = 1) {
            vendorApplicationRepository.save(match { it.id == 50L && it.status == VendorApplicationStatus.WITHDRAWN })
        }
    }

    @Test
    fun `withdrawApplication throws 404 when application does not exist`() {
        every { vendorApplicationRepository.findById(999L) } returns Optional.empty()

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.withdrawApplication(userId = 10L, applicationId = 999L)
        }

        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `withdrawApplication checks ownership (403) before status (409) for non-owner`() {
        // Another user's APPROVED application must still return 403 (not 409) to prevent status leakage
        val otherUsersApproved = sampleApplication(
            id = 60L,
            userId = 99L,
            status = VendorApplicationStatus.APPROVED
        )
        every { vendorApplicationRepository.findById(60L) } returns Optional.of(otherUsersApproved)

        val ex = assertThrows<ResponseStatusException> {
            vendorApplicationService.withdrawApplication(userId = 10L, applicationId = 60L)
        }

        assertEquals(HttpStatus.FORBIDDEN, ex.statusCode)
        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }

    @Test
    fun `withdrawApplication throws 409 when owner tries to withdraw non-PENDING application`() {
        for (nonPending in listOf(
            VendorApplicationStatus.APPROVED,
            VendorApplicationStatus.REJECTED,
            VendorApplicationStatus.WITHDRAWN
        )) {
            val app = sampleApplication(id = 55L, userId = 10L, status = nonPending)
            every { vendorApplicationRepository.findById(55L) } returns Optional.of(app)

            val ex = assertThrows<ResponseStatusException> {
                vendorApplicationService.withdrawApplication(userId = 10L, applicationId = 55L)
            }

            assertEquals(HttpStatus.CONFLICT, ex.statusCode, "Expected 409 for status $nonPending")
        }

        verify(exactly = 0) { vendorApplicationRepository.save(any()) }
    }
}
