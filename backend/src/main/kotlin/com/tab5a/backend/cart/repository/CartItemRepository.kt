package com.tab5a.backend.cart.repository

import com.tab5a.backend.cart.model.CartItem
import org.springframework.data.jpa.repository.JpaRepository

interface CartItemRepository : JpaRepository<CartItem, Long> {
    fun findByIdAndCartUserId(id: Long, userId: Long): CartItem?
}
