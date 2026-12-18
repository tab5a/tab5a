package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.OrderItem
import com.tab5a.backend.checkout.model.OrderStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

interface DailyPortionOrderProjection {
    val orderCreatedAt: Instant
    val quantity: Int
}

interface OrderItemRepository : JpaRepository<OrderItem, Long> {
    @Query(
        """
        SELECT item.order.createdAt AS orderCreatedAt, item.quantity AS quantity
        FROM OrderItem item
        WHERE item.menuItemId = :menuItemId
          AND item.order.createdAt >= :from
          AND item.order.createdAt < :until
          AND item.order.status IN :activeStatuses
        ORDER BY item.order.createdAt ASC, item.order.id ASC, item.id ASC
        """
    )
    fun findActiveDailyPortions(
        @Param("menuItemId") menuItemId: Long,
        @Param("from") from: Instant,
        @Param("until") until: Instant,
        @Param("activeStatuses") activeStatuses: Collection<OrderStatus>
    ): List<DailyPortionOrderProjection>
}
