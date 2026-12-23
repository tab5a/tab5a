package com.tab5a.backend.donation.repository

import com.tab5a.backend.donation.model.CharityPartner
import com.tab5a.backend.donation.model.DonationBatch
import com.tab5a.backend.donation.model.DonationStatus
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.time.Instant

@Repository
interface CharityPartnerRepository : JpaRepository<CharityPartner, Long> {
    fun findAllByIsActiveTrueAndIsVerifiedTrueOrderByNameAsc(): List<CharityPartner>
    fun findByIdAndIsActiveTrueAndIsVerifiedTrue(id: Long): CharityPartner?
}

@Repository
interface DonationBatchRepository : JpaRepository<DonationBatch, Long> {

    @Query(
        """
        SELECT d FROM DonationBatch d
        WHERE d.vendorId = :vendorId
          AND d.status IN :statuses
        ORDER BY d.pickupStart ASC, d.id DESC
        """
    )
    fun findUpcomingByVendorAndStatusIn(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<DonationStatus>,
        pageable: Pageable
    ): Page<DonationBatch>

    @Query(
        """
        SELECT d FROM DonationBatch d
        WHERE d.vendorId = :vendorId
          AND d.status IN :statuses
        ORDER BY COALESCE(d.completedAt, d.cancelledAt, d.updatedAt) DESC, d.id DESC
        """
    )
    fun findHistoryByVendorAndStatusIn(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<DonationStatus>,
        pageable: Pageable
    ): Page<DonationBatch>

    fun countByVendorIdAndStatusIn(vendorId: Long, statuses: Collection<DonationStatus>): Long

    fun findAllByVendorIdAndStatus(vendorId: Long, status: DonationStatus): List<DonationBatch>

    @Query(
        """
        SELECT COUNT(d) FROM DonationBatch d
        WHERE d.vendorId = :vendorId
          AND d.status IN :activeStatuses
          AND d.pickupStart < :dayEndExclusive
          AND d.pickupEnd > :dayStart
        """
    )
    fun countActiveOverlappingDay(
        @Param("vendorId") vendorId: Long,
        @Param("activeStatuses") activeStatuses: Collection<DonationStatus>,
        @Param("dayStart") dayStart: Instant,
        @Param("dayEndExclusive") dayEndExclusive: Instant
    ): Long

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DonationBatch d WHERE d.id = :id AND d.vendorId = :vendorId")
    fun findByIdAndVendorIdForUpdate(
        @Param("id") id: Long,
        @Param("vendorId") vendorId: Long
    ): DonationBatch?
}
