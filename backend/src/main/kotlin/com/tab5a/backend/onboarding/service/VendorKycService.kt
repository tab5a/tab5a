package com.tab5a.backend.onboarding.service

import com.tab5a.backend.identity.model.AuditAction
import com.tab5a.backend.identity.model.Role
import com.tab5a.backend.identity.repository.UserRepository
import com.tab5a.backend.identity.service.AuditLogService
import com.tab5a.backend.image.service.ImageProcessingService
import com.tab5a.backend.image.service.ImageValidationService
import com.tab5a.backend.onboarding.dto.KycDocumentUploadResponse
import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.VendorKycDocument
import com.tab5a.backend.onboarding.repository.VendorApplicationRepository
import com.tab5a.backend.onboarding.repository.VendorKycDocumentRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.server.ResponseStatusException
import java.time.Instant
import java.util.UUID

data class KycDocumentBundle(
    val front: VendorKycDocument,
    val back: VendorKycDocument,
    val selfie: VendorKycDocument
)

data class KycDocumentContent(
    val bytes: ByteArray,
    val contentType: String
)

@Service
class VendorKycService(
    private val kycDocumentRepository: VendorKycDocumentRepository,
    private val vendorApplicationRepository: VendorApplicationRepository,
    private val userRepository: UserRepository,
    private val imageValidationService: ImageValidationService,
    private val imageProcessingService: ImageProcessingService,
    private val kycStorageService: VendorKycStorageService,
    private val auditLogService: AuditLogService
) {

    @Transactional
    fun uploadDraft(
        userId: Long,
        documentType: KycDocumentType,
        file: MultipartFile
    ): KycDocumentUploadResponse {
        val user = userRepository.findById(userId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "User not found") }

        if (user.isBanned || user.isDeleted) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not eligible to upload verification documents")
        }
        if (user.role != Role.CUSTOMER) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Only customers can upload vendor verification documents")
        }

        val validated = imageValidationService.validate(file)
        val processedBytes = imageProcessingService.processKycImage(validated.bytes)

        val existingDrafts = kycDocumentRepository.findAllByUserIdAndApplicationIdIsNullAndDocumentType(
            userId = userId,
            documentType = documentType
        )
        val newKey = kycStorageService.upload(userId, documentType, processedBytes, "image/jpeg")

        val saved = try {
            if (existingDrafts.isNotEmpty()) {
                kycDocumentRepository.deleteAll(existingDrafts)
                kycDocumentRepository.flush()
            }
            val now = Instant.now()
            kycDocumentRepository.save(
                VendorKycDocument(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    applicationId = null,
                    documentType = documentType,
                    objectKey = newKey,
                    contentType = "image/jpeg",
                    sizeBytes = processedBytes.size.toLong(),
                    createdAt = now
                )
            )
        } catch (ex: Exception) {
            // Avoid leaving an orphaned object if DB persistence fails.
            kycStorageService.deleteSafely(newKey)
            throw ex
        }

        val oldKeys = existingDrafts.map { it.objectKey }.toTypedArray()
        if (oldKeys.isNotEmpty()) {
            runAfterCommit { kycStorageService.deleteSafely(*oldKeys) }
        }

        return KycDocumentUploadResponse(
            documentId = saved.id,
            documentType = saved.documentType,
            contentType = saved.contentType,
            sizeBytes = saved.sizeBytes,
            uploadedAt = saved.createdAt
        )
    }

    fun resolveAndValidateDrafts(
        userId: Long,
        frontId: String,
        backId: String,
        selfieId: String
    ): KycDocumentBundle {
        val front = requireOwnedDraft(userId, frontId.trim(), KycDocumentType.NATIONAL_ID_FRONT, "National ID front photo")
        val back = requireOwnedDraft(userId, backId.trim(), KycDocumentType.NATIONAL_ID_BACK, "National ID back photo")
        val selfie = requireOwnedDraft(userId, selfieId.trim(), KycDocumentType.SELFIE, "Selfie with National ID")
        return KycDocumentBundle(front = front, back = back, selfie = selfie)
    }

    fun attachDraftsToApplication(bundle: KycDocumentBundle, applicationId: Long) {
        val docs = listOf(bundle.front, bundle.back, bundle.selfie)
        docs.forEach { it.applicationId = applicationId }
        kycDocumentRepository.saveAll(docs)
    }

    @Transactional
    fun getApplicationDocumentForAdmin(
        applicationId: Long,
        documentType: KycDocumentType,
        actingAdminId: Long
    ): KycDocumentContent {
        val application = vendorApplicationRepository.findById(applicationId)
            .orElseThrow { ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor application not found") }

        val objectKey = when (documentType) {
            KycDocumentType.NATIONAL_ID_FRONT -> application.nationalIdFrontKey
            KycDocumentType.NATIONAL_ID_BACK -> application.nationalIdBackKey
            KycDocumentType.SELFIE -> application.selfieKey
        }?.takeIf { it.isNotBlank() }
            ?: throw ResponseStatusException(HttpStatus.NOT_FOUND, "Verification document was not uploaded for this application")

        val bytes = kycStorageService.download(objectKey)

        auditLogService.record(
            actorId = actingAdminId,
            action = AuditAction.VENDOR_KYC_DOCUMENT_VIEWED,
            targetUserId = application.userId
        )

        return KycDocumentContent(bytes = bytes, contentType = "image/jpeg")
    }

    private fun requireOwnedDraft(
        userId: Long,
        documentId: String,
        expectedType: KycDocumentType,
        label: String
    ): VendorKycDocument {
        if (documentId.isEmpty()) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "$label is required")
        }
        val doc = kycDocumentRepository.findById(documentId)
            .orElseThrow { ResponseStatusException(HttpStatus.BAD_REQUEST, "$label is missing or expired. Please upload it again.") }

        if (doc.userId != userId) {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own the referenced $label")
        }
        if (doc.documentType != expectedType) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file does not match $label")
        }
        if (doc.applicationId != null) {
            throw ResponseStatusException(HttpStatus.CONFLICT, "$label was already used in another application. Please upload a fresh photo.")
        }
        return doc
    }

    private fun runAfterCommit(action: () -> Unit) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                override fun afterCommit() {
                    action()
                }
            })
        } else {
            action()
        }
    }
}
