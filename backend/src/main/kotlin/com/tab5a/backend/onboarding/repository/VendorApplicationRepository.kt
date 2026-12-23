package com.tab5a.backend.onboarding.repository

import com.tab5a.backend.onboarding.model.VendorApplication
import com.tab5a.backend.onboarding.model.VendorApplicationStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.Optional

interface VendorApplicationRepository :
    JpaRepository<VendorApplication, Long>,
    JpaSpecificationExecutor<VendorApplication> {

    fun existsByUserIdAndStatus(userId: Long, status: VendorApplicationStatus): Boolean
    fun findFirstByUserIdOrderByCreatedAtDescIdDesc(userId: Long): VendorApplication?
    fun findAllByUserIdInAndStatusOrderByCreatedAtDescIdDesc(
        userIds: Collection<Long>,
        status: VendorApplicationStatus
    ): List<VendorApplication>
    fun countByStatus(status: VendorApplicationStatus): Long

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from VendorApplication application where application.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): Optional<VendorApplication>
}
