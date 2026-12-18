package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.List

@Repository
interface OrderRepository : JpaRepository<Order, Long> {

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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.userId = :userId AND o.status = :status ORDER BY o.createdAt DESC")
    fun findFirstByUserIdAndStatusForUpdate(
        @Param("userId") userId: Long,
        @Param("status") status: OrderStatus
    ): Order?
}
