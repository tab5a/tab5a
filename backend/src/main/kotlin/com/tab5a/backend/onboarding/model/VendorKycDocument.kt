package com.tab5a.backend.onboarding.model

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "vendor_kyc_documents")
class VendorKycDocument(
    @Id
    @Column(name = "id", nullable = false, length = 36)
    val id: String,

    @Column(name = "user_id", nullable = false)
    val userId: Long,

    @Column(name = "application_id")
    var applicationId: Long? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    val documentType: KycDocumentType,

    @Column(name = "object_key", nullable = false, length = 255)
    val objectKey: String,

    @Column(name = "content_type", nullable = false, length = 50)
    val contentType: String = "image/jpeg",

    @Column(name = "size_bytes", nullable = false)
    val sizeBytes: Long,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now()
)
