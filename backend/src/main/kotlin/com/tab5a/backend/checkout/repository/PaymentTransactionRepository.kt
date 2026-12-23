package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.PaymentTransaction
import org.springframework.data.jpa.repository.JpaRepository

interface PaymentTransactionRepository : JpaRepository<PaymentTransaction, Long> {
    fun existsByProviderTxnId(providerTxnId: String): Boolean
    fun findFirstByOrderIdOrderByCreatedAtDesc(orderId: Long): PaymentTransaction?
}
