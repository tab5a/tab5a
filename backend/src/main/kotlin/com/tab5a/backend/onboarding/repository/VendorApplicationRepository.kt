package com.tab5a.backend.onboarding.repository

import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor

interface VendorApplicationRepository :
    JpaRepository<VendorApplication, Long>,
    JpaSpecificationExecutor<VendorApplication> {

    fun existsByUserIdAndStatus(userId: Long, status: VendorApplicationStatus): Boolean
    fun findFirstByUserIdOrderByCreatedAtDescIdDesc(userId: Long): VendorApplication?
    fun countByStatus(status: VendorApplicationStatus): Long
}