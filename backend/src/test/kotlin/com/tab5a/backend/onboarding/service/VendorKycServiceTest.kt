package com.tab5a.backend.onboarding.service

import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.model.User
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.image.service.ValidatedImage
import com.tab5a.backend.onboarding.model.CulinaryCategory
import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorKycDocument
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import com.tab5a.backend.onboarding.repository.VendorKycDocumentRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockMultipartFile
import org.springframework.web.server.ResponseStatusException
import java.util.Optional

class VendorKycServiceTest {

    private lateinit var docRepo: VendorKycDocumentRepository
    private lateinit var appRepo: VendorApplicationRepository
    private lateinit var userRepo: UserRepository
    private lateinit var validationService: ImageValidationService
    private lateinit var processingService: ImageProcessingService
    private lateinit var storageService: VendorKycStorageService
    private lateinit var auditLogService: AuditLogService
    private lateinit var service: VendorKycService

    private val customer = User(id = 10L, firebaseUid = "uid_10", email = "c@tab5a.com", role = Role.CUSTOMER, name = "Salma")

    @BeforeEach
    fun setUp() {
        docRepo = mockk(relaxUnitFun = true)
        appRepo = mockk()
        userRepo = mockk()
        validationService = mockk()
        processingService = mockk()
        storageService = mockk(relaxUnitFun = true)
        auditLogService = mockk(relaxed = true)
        service = VendorKycService(docRepo, appRepo, userRepo, validationService, processingService, storageService, auditLogService)
    }

    @Test
    fun `uploadDraft replaces existing unattached draft and deletes old MinIO object`() {
        val file = MockMultipartFile("file", "id.jpg", "image/jpeg", byteArrayOf(1, 2, 3))
        val processed = byteArrayOf(4, 5, 6, 7)
        val oldDraft = VendorKycDocument("old-id", 10L, null, KycDocumentType.NATIONAL_ID_FRONT, "kyc/10/old.jpg", "image/jpeg", 100)

        every { userRepo.findById(10L) } returns Optional.of(customer)
        every { validationService.validate(file) } returns ValidatedImage(byteArrayOf(1, 2, 3), "image/jpeg", 800, 600)
        every { processingService.processKycImage(any()) } returns processed
        every { docRepo.findAllByUserIdAndApplicationIdIsNullAndDocumentType(10L, KycDocumentType.NATIONAL_ID_FRONT) } returns listOf(oldDraft)
        every { storageService.upload(10L, KycDocumentType.NATIONAL_ID_FRONT, processed, "image/jpeg") } returns "kyc/10/new.jpg"
        every { docRepo.save(any()) } answers { firstArg() }

        val res = service.uploadDraft(10L, KycDocumentType.NATIONAL_ID_FRONT, file)

        assertEquals(KycDocumentType.NATIONAL_ID_FRONT, res.documentType)
        assertEquals(4L, res.sizeBytes)
        verify(exactly = 1) { docRepo.deleteAll(listOf(oldDraft)) }
        verify(exactly = 1) { storageService.deleteSafely("kyc/10/old.jpg") }
    }

    @Test
    fun `resolveAndValidateDrafts rejects documents owned by another user or already attached`() {
        every { docRepo.findById("other-front") } returns Optional.of(
            VendorKycDocument("other-front", 99L, null, KycDocumentType.NATIONAL_ID_FRONT, "k1", "image/jpeg", 10)
        )
        val forbidden = assertThrows<ResponseStatusException> {
            service.resolveAndValidateDrafts(10L, "other-front", "b", "s")
        }
        assertEquals(HttpStatus.FORBIDDEN, forbidden.statusCode)

        every { docRepo.findById("used-front") } returns Optional.of(
            VendorKycDocument("used-front", 10L, 50L, KycDocumentType.NATIONAL_ID_FRONT, "k2", "image/jpeg", 10)
        )
        val conflict = assertThrows<ResponseStatusException> {
            service.resolveAndValidateDrafts(10L, "used-front", "b", "s")
        }
        assertEquals(HttpStatus.CONFLICT, conflict.statusCode)
    }

    @Test
    fun `getApplicationDocumentForAdmin streams bytes and records audit log`() {
        val app = VendorApplication(
            id = 50L, userId = 10L, kitchenName = "K", phoneNumber = "+201012345678",
            neighborhoodArea = "Smouha", exactAddress = "Addr", primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS,
            selfieKey = "kyc/10/selfie.jpg"
        )
        val bytes = byteArrayOf(9, 8, 7)
        every { appRepo.findById(50L) } returns Optional.of(app)
        every { storageService.download("kyc/10/selfie.jpg") } returns bytes

        val content = service.getApplicationDocumentForAdmin(50L, KycDocumentType.SELFIE, actingAdminId = 1L)

        assertArrayEquals(bytes, content.bytes)
        assertEquals("image/jpeg", content.contentType)
        verify(exactly = 1) {
            auditLogService.record(
                actorId = 1L,
                action = AuditAction.VENDOR_KYC_DOCUMENT_VIEWED,
                targetUserId = 10L,
                createdAt = any()
            )
        }
    }

    @Test
    fun `getApplicationDocumentForAdmin returns 404 for legacy application without document`() {
        val legacy = VendorApplication(
            id = 51L, userId = 10L, kitchenName = "Legacy", phoneNumber = "+201012345678",
            neighborhoodArea = "Smouha", exactAddress = "Addr", primaryCategory = CulinaryCategory.SAVORY_HOME_FEASTS
        )
        every { appRepo.findById(51L) } returns Optional.of(legacy)

        val ex = assertThrows<ResponseStatusException> {
            service.getApplicationDocumentForAdmin(51L, KycDocumentType.NATIONAL_ID_FRONT, actingAdminId = 1L)
        }
        assertEquals(HttpStatus.NOT_FOUND, ex.statusCode)
        verify(exactly = 0) { auditLogService.record(any(), any(), any()) }
    }
}
