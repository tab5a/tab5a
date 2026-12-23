package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import jakarta.persistence.LockModeType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.domain.Slice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.Instant

interface VendorSalesAggregate {
    val totalSales: BigDecimal?
    val completedOrders: Long
    val firstOrderAt: Instant?
    val lastOrderAt: Instant?
}

@Repository
interface OrderRepository : JpaRepository<Order, Long> {

    /**
     * ORD-02 (TAB-313): the kitchen's live queue. PLACED orders only once their grace period is over
     * (they are only ever placed when cash or paid), plus the ones being prepared or delivered.
     */
    @Query(
        """
        SELECT o FROM Order o
        WHERE o.vendorId = :vendorId
          AND (
            (o.status = com.tab5a.backend.checkout.model.OrderStatus.PLACED AND o.sentToKitchenAt <= :now)
            OR o.status IN :inProgress
          )
        """
    )
    fun findVendorQueue(
        @Param("vendorId") vendorId: Long,
        @Param("now") now: Instant,
        @Param("inProgress") inProgress: Collection<OrderStatus>
    ): List<Order>

    @Query(
        """
        SELECT o FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.placedAt IS NOT NULL
          AND o.status IN :statuses
          AND (:fromInstant IS NULL OR COALESCE(o.deliveredAt, o.updatedAt, o.createdAt) >= :fromInstant)
          AND (
            :hasSearch = false
            OR (:searchId IS NOT NULL AND o.id = :searchId)
            OR LOWER(o.address) LIKE :searchPattern
            OR (:hasMatchingUsers = true AND o.userId IN :matchingUserIds)
          )
        ORDER BY COALESCE(o.deliveredAt, o.updatedAt, o.createdAt) DESC, o.id DESC
        """
    )
    fun findVendorPastOrders(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<OrderStatus>,
        @Param("fromInstant") fromInstant: Instant?,
        @Param("hasSearch") hasSearch: Boolean,
        @Param("searchId") searchId: Long?,
        @Param("searchPattern") searchPattern: String,
        @Param("hasMatchingUsers") hasMatchingUsers: Boolean,
        @Param("matchingUserIds") matchingUserIds: Collection<Long>,
        pageable: Pageable
    ): Page<Order>

    @Query(
        """
        SELECT COUNT(o) FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.placedAt IS NOT NULL
          AND o.status IN :statuses
        """
    )
    fun countPlacedByVendorAndStatusIn(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<OrderStatus>
    ): Long

    @Query(
        """
        SELECT COUNT(o),
               SUM(CASE WHEN o.deliveredAt <= o.promisedAt THEN 1 ELSE 0 END)
        FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.status = com.tab5a.backend.checkout.model.OrderStatus.DELIVERED
          AND o.deliveredAt IS NOT NULL
          AND o.promisedAt IS NOT NULL
          AND o.deliveredAt >= :since
        """
    )
    fun countOnTimeDeliveriesSince(
        @Param("vendorId") vendorId: Long,
        @Param("since") since: Instant
    ): List<Array<Any?>>

    @Query(
        """
        SELECT o.sentToKitchenAt, o.acceptedAt
        FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.sentToKitchenAt IS NOT NULL
          AND o.acceptedAt IS NOT NULL
          AND o.acceptedAt >= o.sentToKitchenAt
          AND o.acceptedAt >= :since
        """
    )
    fun findAcceptTimestampsSince(
        @Param("vendorId") vendorId: Long,
        @Param("since") since: Instant
    ): List<Array<Any?>>

    fun findByIdAndVendorId(id: Long, vendorId: Long): Order?

    /** ORD-05 (TAB-322): the customer's placed orders, still-moving ones first, then newest first. */
    @Query(
        """
        SELECT o FROM Order o
        WHERE o.userId = :userId AND o.placedAt IS NOT NULL
        ORDER BY CASE WHEN o.status IN :active THEN 0 ELSE 1 END, o.placedAt DESC, o.id DESC
        """
    )
    fun findPlacedByUser(
        @Param("userId") userId: Long,
        @Param("active") active: Collection<OrderStatus>,
        pageable: Pageable
    ): Slice<Order>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id AND o.vendorId = :vendorId")
    fun findByIdAndVendorIdForUpdate(@Param("id") id: Long, @Param("vendorId") vendorId: Long): Order?

    // ORD-03 (TAB-317): what the order timer job has to do. Ids only; each order is then locked and re-checked.

    @Query(
        """
        SELECT o.id FROM Order o
        WHERE o.status = com.tab5a.backend.checkout.model.OrderStatus.PLACED
          AND o.sentToKitchenAt <= :now AND o.vendorNotifiedAt IS NULL
        """
    )
    fun findIdsToRelease(@Param("now") now: Instant): List<Long>

    @Query(
        """
        SELECT o.id FROM Order o
        WHERE o.status = com.tab5a.backend.checkout.model.OrderStatus.PLACED AND o.acceptDeadline <= :now
        """
    )
    fun findIdsToExpire(@Param("now") now: Instant): List<Long>

    @Query(
        """
        SELECT o.id FROM Order o
        WHERE o.status = com.tab5a.backend.checkout.model.OrderStatus.PENDING AND o.createdAt <= :cutoff
        """
    )
    fun findIdsOfUnfinishedCheckouts(@Param("cutoff") cutoff: Instant): List<Long>

    @Query("SELECT o FROM Order o WHERE o.userId = :userId ORDER BY o.createdAt DESC")
    fun findByUserIdOrderByCreatedAtDesc(@Param("userId") userId: Long): List<Order>

    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdAt DESC")
    fun findByUserIdAndStatusOrderByCreatedAtDesc(@Param("userId") userId: Long, @Param("status") status: OrderStatus): List<Order>

    @Query("SELECT o FROM Order o WHERE o.vendorId = :vendorId ORDER BY o.createdAt DESC")
    fun findByVendorIdOrderByCreatedAtDesc(@Param("vendorId") vendorId: Long): List<Order>

    fun findFirstByUserIdAndStatusOrderByCreatedAtDesc(userId: Long, status: OrderStatus): Order?

    fun findByIdAndUserId(id: Long, userId: Long): Order?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id AND o.userId = :userId")
    fun findByIdAndUserIdForUpdate(@Param("id") id: Long, @Param("userId") userId: Long): Order?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    fun findByIdForUpdate(@Param("id") id: Long): Order?

    /**
     * The user's orders in [status], newest first, locked. A list on purpose: a JPQL query can't LIMIT, and a
     * user can have more than one unfinished checkout, which made a single-result lookup fail with a 500.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdAt DESC, o.id DESC")
    fun findByUserIdAndStatusForUpdate(
        @Param("userId") userId: Long,
        @Param("status") status: OrderStatus
    ): List<Order>

    @Query(
        """
        SELECT SUM(o.subtotal) AS totalSales,
               COUNT(o) AS completedOrders,
               MIN(o.createdAt) AS firstOrderAt,
               MAX(o.createdAt) AS lastOrderAt
        FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.status IN :statuses
        """
    )
    fun aggregateVendorSales(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<OrderStatus>
    ): VendorSalesAggregate

    @Query(
        """
        SELECT SUM(o.subtotal)
        FROM Order o
        WHERE o.vendorId = :vendorId
          AND o.status IN :statuses
          AND o.createdAt >= :from
        """
    )
    fun sumVendorSalesSince(
        @Param("vendorId") vendorId: Long,
        @Param("statuses") statuses: Collection<OrderStatus>,
        @Param("from") from: Instant
    ): BigDecimal?
}
