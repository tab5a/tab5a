package com.tab5a.mobile.feature.kitchen

import com.tab5a.mobile.core.network.VendorKitchenSettingsDto
import com.tab5a.mobile.data.repository.VendorKitchenSettingsRepository
import com.tab5a.mobile.feature.profile.AvatarImagePreparer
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class VendorKitchenSettingsPhotoViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: VendorKitchenSettingsRepository

    private fun sampleSettings(imageUrl: String? = null) = VendorKitchenSettingsDto(
        id = 10L,
        name = "Mama's Kitchen",
        bio = "Home-cooked meals",
        phoneNumber = "01012345678",
        neighborhoodArea = "Maadi",
        imageUrl = imageUrl,
        baseDeliveryFee = 20.0,
        deliveryFeePerKm = 5.0,
        maxDeliveryKm = 12.0,
        prepTimeMinutes = 45
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
        coEvery { repository.getSettings() } returns sampleSettings(null)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `uploadPhoto updates settings imageUrl and invokes onSuccess`() = runTest {
        val updated = sampleSettings("https://cdn.tab5a.com/kitchen-images/5/new.jpg")
        coEvery { repository.uploadPhoto(any(), "banner.jpg", "image/jpeg") } returns updated

        val vm = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        var succeededUrl: String? = null
        vm.uploadPhoto(byteArrayOf(1, 2, 3), "banner.jpg", "image/jpeg", onSuccess = { succeededUrl = it.imageUrl })
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUploadingPhoto)
        assertEquals("https://cdn.tab5a.com/kitchen-images/5/new.jpg", vm.uiState.value.settings?.imageUrl)
        assertEquals("https://cdn.tab5a.com/kitchen-images/5/new.jpg", succeededUrl)
        coVerify(exactly = 1) { repository.uploadPhoto(any(), "banner.jpg", "image/jpeg") }
    }

    @Test
    fun `uploadPhoto rejects empty bytes without calling repository`() = runTest {
        val vm = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        var error: String? = null
        vm.uploadPhoto(byteArrayOf(), "empty.jpg", onError = { error = it })
        advanceUntilIdle()

        assertEquals("Selected image is empty", error)
        coVerify(exactly = 0) { repository.uploadPhoto(any(), any(), any()) }
    }

    @Test
    fun `uploadPhoto parses error field from ImageErrorResponse`() = runTest {
        val body = """{"status":400,"error":"Only JPEG and PNG images are allowed"}"""
            .toResponseBody("application/json".toMediaType())
        coEvery { repository.uploadPhoto(any(), any(), any()) } throws HttpException(Response.error<Any>(400, body))

        val vm = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()

        var error: String? = null
        vm.uploadPhoto(byteArrayOf(9, 8), "bad.gif", onError = { error = it })
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isUploadingPhoto)
        assertEquals("Only JPEG and PNG images are allowed", error)
        assertEquals("Only JPEG and PNG images are allowed", vm.uiState.value.formErrorMessage)
    }

    @Test
    fun `removePhoto clears imageUrl and invokes onSuccess`() = runTest {
        coEvery { repository.getSettings() } returns sampleSettings("https://cdn.tab5a.com/kitchen-images/5/old.jpg")
        coEvery { repository.removePhoto() } returns sampleSettings(null)

        val vm = VendorKitchenSettingsViewModel(repository)
        advanceUntilIdle()
        assertEquals("https://cdn.tab5a.com/kitchen-images/5/old.jpg", vm.uiState.value.settings?.imageUrl)

        var removed = false
        vm.removePhoto(onSuccess = { removed = true })
        advanceUntilIdle()

        assertTrue(removed)
        assertFalse(vm.uiState.value.isUploadingPhoto)
        assertNull(vm.uiState.value.settings?.imageUrl)
        coVerify(exactly = 1) { repository.removePhoto() }
    }

    @Test
    fun `computeOutputAspectSize keeps banner dimensions within backend 400 to 1080 bounds`() {
        assertEquals(1080 to 540, AvatarImagePreparer.computeOutputAspectSize(2000, 1000))
        assertEquals(800 to 400, AvatarImagePreparer.computeOutputAspectSize(200, 100))
        assertEquals(900 to 600, AvatarImagePreparer.computeOutputAspectSize(900, 600))
        assertEquals(540 to 1080, AvatarImagePreparer.computeOutputAspectSize(1000, 2000))
    }
}
