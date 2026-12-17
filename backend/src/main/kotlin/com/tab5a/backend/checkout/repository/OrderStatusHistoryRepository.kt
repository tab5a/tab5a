package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.OrderStatusHistory
import org.springframework.data.jpa.repository.JpaRepository

interface OrderStatusHistoryRepository : JpaRepository<OrderStatusHistory, Long> {
    fun findAllByOrderIdOrderByChangedAtAscIdAsc(orderId: Long): List<OrderStatusHistory>
}
