package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.VendorKitchenSettingsDto
import com.tab5a.mobile.data.repository.VendorKitchenSettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// kit-06 (TAB-287): unit tests for VendorKitchenSettingsViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class VendorKitchenSettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorKitchenSettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleDto(lat: Double? = null, lng: Double? = null) = VendorKitchenSettingsDto(
        id = 10L,
        name = "Mama's Kitchen",
        bio = "Home food",
        phoneNumber = "01012345678",
        neighborhoodArea = "Sidi Gaber",
        imageUrl = null,
        latitude = lat,
        longitude = lng,
        baseDeliveryFee = 15.0,
        deliveryFeePerKm = 5.0,
        maxDeliveryKm = 10.0,
        prepTimeMinutes = 30,
        opensAt = null,
        closesAt = null
    )

    @Test
    fun `loadSettings sets needsLocationReminder when latitude or longitude is missing`() = runTest {
        coEvery { repository.getSettings() } returns sampleDto(lat = null, lng = null)

        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.needsLocationReminder)
        assertEquals("Mama's Kitchen", viewModel.uiState.value.settings?.name)
    }

    @Test
    fun `loadSettings clears needsLocationReminder when location is set`() = runTest {
        coEvery { repository.getSettings() } returns sampleDto(lat = 31.2156, lng = 29.9553)

        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.needsLocationReminder)
    }

    @Test
    fun `saveSettings rejects invalid Egyptian phone number`() = runTest {
        coEvery { repository.getSettings() } returns sampleDto()
        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        viewModel.saveSettings(
            name = "Mama's Kitchen",
            bio = "",
            phoneNumber = "12345",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = "",
            latitudeText = "31.2156",
            longitudeText = "29.9553",
            baseFeeText = "15",
            perKmFeeText = "5",
            maxDistanceText = "10",
            prepTimeText = "30",
            opensAtText = "18:00",
            closesAtText = "02:00"
        )
        advanceUntilIdle()

        assertEquals("Enter a valid Egyptian mobile number (e.g. 01012345678)", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.updateSettings(any()) }
    }

    @Test
    fun `saveSettings rejects maxDistance outside 1 to 50`() = runTest {
        coEvery { repository.getSettings() } returns sampleDto()
        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        viewModel.saveSettings(
            name = "Mama's Kitchen",
            bio = "",
            phoneNumber = "01012345678",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = "",
            latitudeText = "",
            longitudeText = "",
            baseFeeText = "15",
            perKmFeeText = "5",
            maxDistanceText = "60",
            prepTimeText = "30",
            opensAtText = "",
            closesAtText = ""
        )
        advanceUntilIdle()

        assertEquals("Max delivery distance must be between 1 and 50 km", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.updateSettings(any()) }
    }

    @Test
    fun `saveSettings sends valid request including after-midnight opening hours`() = runTest {
        val updated = sampleDto(lat = 31.2156, lng = 29.9553).copy(
            deliveryFeePerKm = 7.0,
            opensAt = "18:00",
            closesAt = "02:00"
        )
        coEvery { repository.getSettings() } returns sampleDto()
        coEvery { repository.updateSettings(any()) } returns updated

        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        viewModel.saveSettings(
            name = "Mama's Kitchen",
            bio = "Home food",
            phoneNumber = "01012345678",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = "",
            latitudeText = "31.2156",
            longitudeText = "29.9553",
            baseFeeText = "15",
            perKmFeeText = "7",
            maxDistanceText = "10",
            prepTimeText = "30",
            opensAtText = "18:00",
            closesAtText = "02:00"
        )
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.formErrorMessage)
        assertTrue(viewModel.uiState.value.saveSuccess)
        assertFalse(viewModel.uiState.value.needsLocationReminder)
        coVerify(exactly = 1) {
            repository.updateSettings(
                match { it.deliveryFeePerKm == 7.0 && it.opensAt == "18:00" && it.closesAt == "02:00" }
            )
        }
    }

    @Test
    fun `saveSettings rejects empty acceptedPaymentMethods`() = runTest {
        coEvery { repository.getSettings() } returns sampleDto()
        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        viewModel.saveSettings(
            name = "Mama's Kitchen",
            bio = "",
            phoneNumber = "01012345678",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = "",
            latitudeText = "31.2156",
            longitudeText = "29.9553",
            baseFeeText = "15",
            perKmFeeText = "5",
            maxDistanceText = "10",
            prepTimeText = "30",
            opensAtText = "",
            closesAtText = "",
            acceptedPaymentMethods = emptyList()
        )
        advanceUntilIdle()

        assertEquals("Select at least one accepted payment method", viewModel.uiState.value.formErrorMessage)
        coVerify(exactly = 0) { repository.updateSettings(any()) }
    }

    @Test
    fun `saveSettings sends selected acceptedPaymentMethods`() = runTest {
        val methods = listOf("CASH_ON_DELIVERY", "INSTAPAY")
        val updated = sampleDto(lat = 31.2156, lng = 29.9553).copy(acceptedPaymentMethods = methods)
        coEvery { repository.getSettings() } returns sampleDto()
        coEvery { repository.updateSettings(any()) } returns updated

        val viewModel = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        viewModel.saveSettings(
            name = "Mama's Kitchen",
            bio = "",
            phoneNumber = "01012345678",
            neighborhoodArea = "Sidi Gaber",
            imageUrl = "",
            latitudeText = "31.2156",
            longitudeText = "29.9553",
            baseFeeText = "15",
            perKmFeeText = "5",
            maxDistanceText = "10",
            prepTimeText = "30",
            opensAtText = "",
            closesAtText = "",
            acceptedPaymentMethods = methods
        )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.saveSuccess)
        coVerify(exactly = 1) {
            repository.updateSettings(match { it.acceptedPaymentMethods == methods })
        }
    }
}
