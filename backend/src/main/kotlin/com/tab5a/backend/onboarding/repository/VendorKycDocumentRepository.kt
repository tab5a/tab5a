package com.tab5a.backend.onboarding.repository

import com.tab5a.backend.onboarding.model.KycDocumentType
import com.tab5a.backend.onboarding.model.VendorKycDocument
import org.springframework.data.jpa.repository.JpaRepository

interface VendorKycDocumentRepository : JpaRepository<VendorKycDocument, String> {
    fun findAllByUserIdAndApplicationIdIsNullAndDocumentType(
        userId: Long,
        documentType: KycDocumentType
    ): List<VendorKycDocument>
}
