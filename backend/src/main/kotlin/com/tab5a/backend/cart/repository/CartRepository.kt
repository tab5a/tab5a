package com.tab5a.backend.cart.repository

import com.tab5a.backend.cart.model.Cart
import org.springframework.data.jpa.repository.JpaRepository

interface CartRepository : JpaRepository<Cart, Long> {
    fun findByUserId(userId: Long): Cart?
    fun deleteByUserId(userId: Long)
}
