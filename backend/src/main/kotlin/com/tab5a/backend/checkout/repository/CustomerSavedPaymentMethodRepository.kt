package com.tab5a.backend.checkout.repository

import com.tab5a.backend.checkout.model.CustomerSavedPaymentMethod
import com.tab5a.backend.discovery.model.PaymentMethod
import org.springframework.data.jpa.repository.JpaRepository

interface CustomerSavedPaymentMethodRepository : JpaRepository<CustomerSavedPaymentMethod, Long> {
    fun findAllByUserIdOrderByIsVerifiedDescUpdatedAtDesc(userId: Long): List<CustomerSavedPaymentMethod>
    fun findFirstByUserIdAndMethodTypeAndWalletPhone(
        userId: Long,
        methodType: PaymentMethod,
        walletPhone: String
    ): CustomerSavedPaymentMethod?

    fun findFirstByUserIdAndMethodTypeAndInstapayAddressIgnoreCase(
        userId: Long,
        methodType: PaymentMethod,
        instapayAddress: String
    ): CustomerSavedPaymentMethod?
}
