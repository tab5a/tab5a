package com.tab5a.mobile.feature.profile

import androidx.lifecycle.SavedStateHandle
import com.tab5a.mobile.core.network.HandleAvailabilityDto
import com.tab5a.mobile.core.network.UpdateProfileRequestDto
import com.tab5a.mobile.core.network.UserProfileDto
import com.tab5a.mobile.data.repository.ProfileRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class EditProfileViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: ProfileRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun sampleProfile() = UserProfileDto(
        id = 1L,
        name = "Salma",
        handle = "salma_eats",
        email = "salma@tab5a.com",
        bio = "Baker",
        location = "Maadi, Cairo"
    )

    @Test
    fun `debounces handle availability check and enables save when valid`() = runTest {
        coEvery { repository.checkHandleAvailability("salma_chef") } returns HandleAvailabilityDto(
            handle = "salma_chef", available = true, reason = null
        )
        val vm = EditProfileViewModel(SavedStateHandle(), repository, handleDebounceMs = 400L)
        vm.initialize(sampleProfile())
        assertFalse(vm.uiState.value.isDirty)
        assertFalse(vm.uiState.value.canSave)

        vm.onHandleChange("@Salma_Chef")
        assertEquals("salma_chef", vm.uiState.value.handle)
        assertEquals(HandleCheckStatus.CHECKING, vm.uiState.value.handleCheckStatus)
        assertFalse(vm.uiState.value.canSave)

        advanceTimeBy(200L)
        coVerify(exactly = 0) { repository.checkHandleAvailability(any()) }

        advanceUntilIdle()
        assertEquals(HandleCheckStatus.AVAILABLE, vm.uiState.value.handleCheckStatus)
        assertTrue(vm.uiState.value.canSave)
    }

    @Test
    fun `save maps 409 handle conflict to inline handle error`() = runTest {
        coEvery { repository.checkHandleAvailability("taken_name") } returns HandleAvailabilityDto("taken_name", true)
        val body = """{"code":"PROFILE_HANDLE_TAKEN","message":"This username is already taken"}"""
            .toResponseBody("application/json".toMediaType())
        coEvery { repository.updateMyProfile(any()) } throws HttpException(Response.error<Any>(409, body))

        val vm = EditProfileViewModel(SavedStateHandle(), repository, handleDebounceMs = 0L)
        vm.initialize(sampleProfile())
        vm.onHandleChange("taken_name")
        advanceUntilIdle()

        var savedCalled = false
        vm.save { savedCalled = true }
        advanceUntilIdle()

        assertFalse(savedCalled)
        assertEquals("This username is already taken", vm.uiState.value.handleError)
        assertEquals(HandleCheckStatus.UNAVAILABLE, vm.uiState.value.handleCheckStatus)
    }

    @Test
    fun `restores draft from SavedStateHandle after recreation`() = runTest {
        val handle = SavedStateHandle()
        val first = EditProfileViewModel(handle, repository, handleDebounceMs = 0L)
        first.initialize(sampleProfile())
        first.onNameChange("Salma Updated")
        first.onGovernorateChange("Giza")
        first.onAreaChange("Dokki")

        val recreated = EditProfileViewModel(handle, repository, handleDebounceMs = 0L)
        recreated.initialize(sampleProfile())

        assertEquals("Salma Updated", recreated.uiState.value.name)
        assertEquals("Giza", recreated.uiState.value.governorate)
        assertEquals("Dokki", recreated.uiState.value.area)
        assertTrue(recreated.uiState.value.isDirty)
    }

    @Test
    fun `save sends only changed fields and clears draft on success`() = runTest {
        val updated = sampleProfile().copy(name = "Salma M.")
        coEvery { repository.updateMyProfile(UpdateProfileRequestDto(name = "Salma M.")) } returns updated

        val handle = SavedStateHandle()
        val vm = EditProfileViewModel(handle, repository, handleDebounceMs = 0L)
        vm.initialize(sampleProfile())
        vm.onNameChange("Salma M.")

        var result: UserProfileDto? = null
        vm.save { result = it }
        advanceUntilIdle()

        assertNotNull(result)
        assertNull(vm.uiState.value.initializedUserId)
    }
}
