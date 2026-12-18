package com.tab5a.backend.checkout.controller

import com.tab5a.backend.checkout.service.OrderPlacementService
import com.tab5a.backend.config.OrderProperties
import com.tab5a.backend.checkout.repository.OrderStatusHistoryRepository
import com.tab5a.backend.checkout.service.OrderStatusService
import com.tab5a.backend.checkout.model.OrderActor
import com.tab5a.backend.checkout.model.PaymentStatus
import com.tab5a.backend.cart.repository.CartRepository
import com.tab5a.backend.checkout.model.Order
import com.tab5a.backend.checkout.model.OrderStatus
import com.tab5a.backend.checkout.repository.CustomerSavedPaymentMethodRepository
import com.tab5a.backend.checkout.repository.OrderRepository
import com.tab5a.backend.checkout.repository.PaymentTransactionRepository
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class PaymobWebhookControllerTest {

    private lateinit var historyRepository: OrderStatusHistoryRepository
    private lateinit var orderRepository: OrderRepository
    private lateinit var cartRepository: CartRepository
    private lateinit var paymentTransactionRepository: PaymentTransactionRepository
    private lateinit var savedPaymentMethodRepository: CustomerSavedPaymentMethodRepository
    private lateinit var controller: PaymobWebhookController

    private val testHmacSecret = "test_hmac_secret_123"

    @BeforeEach
    fun setUp() {
        orderRepository = mockk()
        cartRepository = mockk()
        paymentTransactionRepository = mockk()
        savedPaymentMethodRepository = mockk()
        historyRepository = mockk()
        every { historyRepository.save(any()) } answers { firstArg() }
        every { orderRepository.saveAndFlush(any()) } answers { firstArg() }
        controller = PaymobWebhookController(
            orderRepository,
            paymentTransactionRepository,
            savedPaymentMethodRepository,
            OrderPlacementService(
                orderRepository, OrderStatusService(orderRepository, historyRepository), cartRepository, OrderProperties(),
                com.tab5a.backend.checkout.service.OrderRefunds(com.tab5a.backend.checkout.gateway.SimulatedPaymentGateway())
            ),
            testHmacSecret
        )
    }

    private fun sampleObj(success: Boolean = true, txnId: String = "998877"): Map<String, Any?> = mapOf(
        "id" to txnId,
        "amount_cents" to 40500,
        "created_at" to "2026-12-16T10:00:00",
        "currency" to "EGP",
        "error_occured" to false,
        "has_parent_transaction" to false,
        "integration_id" to 12345,
        "is_3d_secure" to true,
        "is_auth" to false,
        "is_capture" to false,
        "is_refunded" to false,
        "is_standalone_payment" to true,
        "is_voided" to false,
        "owner" to 1,
        "pending" to false,
        "success" to success,
        "order" to mapOf("id" to 777, "merchant_order_id" to "55"),
        "source_data" to mapOf("pan" to "4242", "sub_type" to "Visa", "type" to "card"),
        "token" to "tok_abc"
    )

    private fun computeHmac(obj: Map<String, Any?>): String {
        @Suppress("UNCHECKED_CAST")
        val orderMap = obj["order"] as? Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val sourceData = obj["source_data"] as? Map<String, Any?>
        val concatenated = listOf(
            obj["amount_cents"], obj["created_at"], obj["currency"], obj["error_occured"],
            obj["has_parent_transaction"], obj["id"], obj["integration_id"], obj["is_3d_secure"],
            obj["is_auth"], obj["is_capture"], obj["is_refunded"], obj["is_standalone_payment"],
            obj["is_voided"], orderMap?.get("id"), obj["owner"], obj["pending"],
            sourceData?.get("pan"), sourceData?.get("sub_type"), sourceData?.get("type"),
            obj["success"]
        ).joinToString("") { it?.toString() ?: "" }

        val mac = Mac.getInstance("HmacSHA512")
        mac.init(SecretKeySpec(testHmacSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA512"))
        return mac.doFinal(concatenated.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    @Test
    fun `invalid HMAC is rejected with 400`() {
        val obj = sampleObj()
        val ex = assertThrows(ResponseStatusException::class.java) {
            controller.handleWebhook("bad_hmac", null, mapOf("obj" to obj))
        }
        assertEquals(HttpStatus.BAD_REQUEST, ex.statusCode)
    }

    @Test
    fun `valid SUCCESS webhook places the order as paid, clears cart, and saves verified card`() {
        val obj = sampleObj(success = true)
        val hmac = computeHmac(obj)
        val order = Order(
            id = 55L, userId = 1L, vendorId = 20L, status = OrderStatus.PENDING,
            subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"),
            total = BigDecimal("405.00"), paymentMethodId = "card",
            phone = "01065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 40
        )

        every { paymentTransactionRepository.existsByProviderTxnId("998877") } returns false
        every { orderRepository.findByIdForUpdate(55L) } returns order
        every { paymentTransactionRepository.save(any()) } answers { firstArg() }
        every { orderRepository.save(any()) } answers { firstArg() }
        every { cartRepository.deleteByUserId(1L) } just runs
        every { savedPaymentMethodRepository.save(any()) } answers { firstArg() }

        val response = controller.handleWebhook(hmac, null, mapOf("obj" to obj))

        assertEquals(OrderStatus.PLACED, order.status)
        assertEquals(PaymentStatus.PAID, order.paymentStatus)
        assertEquals("PLACED", response.body?.get("orderStatus"))
        verify(exactly = 1) {
            historyRepository.save(match { it.toStatus == OrderStatus.PLACED && it.changedByType == OrderActor.SYSTEM })
        }
        verify(exactly = 1) { cartRepository.deleteByUserId(1L) }
    }

    @Test
    fun `failed webhook keeps the order PENDING for a retry and marks the payment FAILED`() {
        val obj = sampleObj(success = false)
        val hmac = computeHmac(obj)
        val order = Order(
            id = 55L, userId = 1L, vendorId = 20L, status = OrderStatus.PENDING,
            subtotal = BigDecimal("380.00"), deliveryFee = BigDecimal("25.00"),
            total = BigDecimal("405.00"), paymentMethodId = "card",
            phone = "01065894432", address = "Sidi Gaber", estimatedDeliveryMinutes = 40
        )
        every { paymentTransactionRepository.existsByProviderTxnId("998877") } returns false
        every { orderRepository.findByIdForUpdate(55L) } returns order
        every { paymentTransactionRepository.save(any()) } answers { firstArg() }
        every { orderRepository.save(any()) } answers { firstArg() }
        every { savedPaymentMethodRepository.save(any()) } answers { firstArg() }

        val response = controller.handleWebhook(hmac, null, mapOf("obj" to obj))

        assertEquals(OrderStatus.PENDING, order.status)
        assertEquals(PaymentStatus.FAILED, order.paymentStatus)
        assertEquals("PENDING", response.body?.get("orderStatus"))
        verify(exactly = 0) { cartRepository.deleteByUserId(any()) }
        verify(exactly = 0) { historyRepository.save(any()) }
    }

    @Test
    fun `duplicate webhook callback is ignored idempotently`() {
        val obj = sampleObj(success = true)
        val hmac = computeHmac(obj)
        every { paymentTransactionRepository.existsByProviderTxnId("998877") } returns true

        val response = controller.handleWebhook(hmac, null, mapOf("obj" to obj))

        assertEquals("ignored", response.body?.get("status"))
        verify(exactly = 0) { orderRepository.findByIdForUpdate(any()) }
    }
}
