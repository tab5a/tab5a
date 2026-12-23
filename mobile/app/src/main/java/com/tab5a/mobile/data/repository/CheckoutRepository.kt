package com.tab5a.mobile.data.repository

import com.google.gson.JsonSyntaxException
import com.tab5a.mobile.core.network.CheckoutApi
import com.tab5a.mobile.core.network.CheckoutOrderDto
import com.tab5a.mobile.core.network.DeliveryDetailsRequestDto
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.core.network.PaymentMethodDto
import com.tab5a.mobile.core.network.PaymentMethodsResponseDto
import com.tab5a.mobile.core.network.ProcessSimulatedPaymentRequestDto
import com.tab5a.mobile.core.network.ProcessSimulatedPaymentResponseDto
import com.tab5a.mobile.core.network.SavedAddressDto
import com.tab5a.mobile.core.network.SelectPaymentMethodRequestDto
import com.tab5a.mobile.core.network.SelectPaymentMethodResponseDto
import retrofit2.HttpException

/**
 * Checkout flow repository (CART-02 / TAB-186, CART-03 / TAB-187).
 */
class CheckoutRepository(
    private val checkoutApi: CheckoutApi
) {
    suspend fun getSavedAddresses(): List<SavedAddressDto> {
        return try {
            checkoutApi.getSavedAddresses()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun submitDeliveryDetails(
        request: DeliveryDetailsRequestDto
    ): DeliveryDetailsResponseDto {
        return try {
            checkoutApi.submitDeliveryDetails(request)
        } catch (e: HttpException) {
            // TAB-307: keep the backend's code and message (kitchen closed, dish gone, too far)
            throw e.toCheckoutException()
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse delivery response: ${e.message}")
        }
    }

    suspend fun getPaymentMethods(): PaymentMethodsResponseDto {
        return try {
            checkoutApi.getPaymentMethods()
        } catch (e: HttpException) {
            throw RuntimeException("Server error ${e.code()}: ${e.message()}")
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse payment methods: ${e.message}")
        }
    }

    suspend fun selectPaymentMethod(
        request: SelectPaymentMethodRequestDto
    ): SelectPaymentMethodResponseDto {
        return try {
            checkoutApi.selectPaymentMethod(request)
        } catch (e: HttpException) {
            // TAB-307: keep the backend's code and message (kitchen closed, dish gone, too far)
            throw e.toCheckoutException()
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse payment selection: ${e.message}")
        }
    }

    suspend fun processSimulatedPayment(
        orderId: Long,
        outcome: String
    ): ProcessSimulatedPaymentResponseDto {
        return try {
            checkoutApi.processSimulatedPayment(
                orderId = orderId,
                request = ProcessSimulatedPaymentRequestDto(outcome = outcome)
            )
        } catch (e: HttpException) {
            // TAB-307: keep the backend's code and message (kitchen closed, dish gone, too far)
            throw e.toCheckoutException()
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse payment result: ${e.message}")
        }
    }

    suspend fun getOrder(orderId: Long): CheckoutOrderDto {
        return try {
            checkoutApi.getOrder(orderId)
        } catch (e: HttpException) {
            throw RuntimeException("Server error ${e.code()}: ${e.message()}")
        } catch (e: JsonSyntaxException) {
            throw RuntimeException("Failed to parse order: ${e.message}")
        }
    }
}