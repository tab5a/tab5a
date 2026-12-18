package com.tab5a.mobile.feature.checkout

import com.tab5a.mobile.data.repository.CheckoutException
import com.tab5a.mobile.data.repository.toCheckoutException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// CART-05 (TAB-307): checkout errors the customer can understand
class CheckoutProblemsTest {

    private fun httpError(status: Int, body: String) =
        HttpException(Response.error<Any>(status, body.toResponseBody("application/json".toMediaType())))

    @Test
    fun `a busy kitchen says until when, in Cairo time`() {
        val e = httpError(
            409,
            """{"code":"KITCHEN_UNAVAILABLE","message":"Om Ali is busy right now","availability":{"status":"BUSY","busyUntil":"2026-12-18T12:30:00Z"}}"""
        ).toCheckoutException()

        val problem = CheckoutProblems.from(e, "fallback")

        assertEquals("Kitchen not taking orders", problem.title)
        assertEquals("The kitchen is busy until 2:30 PM. Please try again then.", problem.message)
        assertEquals(CheckoutErrorAction.NONE, problem.action)
    }

    @Test
    fun `a closed kitchen says when it opens`() {
        val e = httpError(
            409,
            """{"code":"KITCHEN_UNAVAILABLE","message":"Om Ali is closed right now","availability":{"status":"CLOSED","opensAt":"14:30"}}"""
        ).toCheckoutException()

        assertEquals("The kitchen is closed right now. It opens at 2:30 PM.", CheckoutProblems.from(e, "fallback").message)
    }

    @Test
    fun `dishes that are gone are named and send the customer back to the cart`() {
        val e = httpError(409, """{"code":"ITEM_UNAVAILABLE","message":"No longer available: Mahshi, Salad","items":["Mahshi","Salad"]}""")
            .toCheckoutException()

        val problem = CheckoutProblems.from(e, "fallback")

        assertEquals(listOf("Mahshi", "Salad"), e.items)
        assertEquals("Mahshi, Salad are no longer available. Remove them from your cart to continue.", problem.message)
        assertEquals(CheckoutErrorAction.BACK_TO_CART, problem.action)
    }

    @Test
    fun `too far says how far the kitchen delivers`() {
        val e = httpError(400, """{"code":"OUT_OF_RANGE","message":"Too far","distanceKm":12.4,"maxDeliveryKm":8}""")
            .toCheckoutException()

        val problem = CheckoutProblems.from(e, "fallback")

        assertEquals("This kitchen delivers up to 8 km. Choose a closer address or pick up your order.", problem.message)
        assertEquals(CheckoutErrorAction.CHANGE_ADDRESS, problem.action)
    }

    @Test
    fun `other errors keep the backend's message, and a body without one still reads well`() {
        assertEquals("Cart is empty", CheckoutProblems.from(CheckoutException("CART_EMPTY", "Cart is empty"), "fallback").message)
        assertEquals(
            "Something went wrong (error 500). Please try again.",
            CheckoutProblems.from(httpError(500, "oops").toCheckoutException(), "fallback").message
        )
        assertEquals("fallback", CheckoutProblems.from(RuntimeException(), "fallback").message)
    }
}
