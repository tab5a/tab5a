package com.tab5a.mobile.feature.orders

import com.tab5a.mobile.core.network.VendorAvailabilityApi
import com.tab5a.mobile.core.network.VendorOrdersApi
import com.tab5a.mobile.data.repository.VendorOrderActionException
import com.tab5a.mobile.data.repository.VendorOrdersRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

// ORD-03 (TAB-318): the backend's error code reaches the ViewModel
class VendorOrdersRepositoryTest {

    private val ordersApi = mockk<VendorOrdersApi>()
    private val repository = VendorOrdersRepository(ordersApi, mockk<VendorAvailabilityApi>())

    private fun httpError(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

    @Test
    fun `a 409 carries ORDER_STATUS_CHANGED`() = runTest {
        coEvery { ordersApi.accept(7, any()) } throws httpError(
            409, """{"code":"ORDER_STATUS_CHANGED","message":"This order is already EXPIRED","currentStatus":"EXPIRED"}"""
        )
        try {
            repository.accept(7, 30)
            fail("expected an error")
        } catch (e: VendorOrderActionException) {
            assertEquals("ORDER_STATUS_CHANGED", e.code)
            assertEquals("This order is already EXPIRED", e.message)
        }
    }

    @Test
    fun `an error without a JSON body still gives a readable message`() = runTest {
        coEvery { ordersApi.reject(7, any()) } throws httpError(502, "Bad gateway")
        try {
            repository.reject(7, "TOO_BUSY", null)
            fail("expected an error")
        } catch (e: VendorOrderActionException) {
            assertNull(e.code)
            assertEquals("Something went wrong. Please try again.", e.message)
        }
    }
}
