package com.tab5a.mobile.feature.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import com.tab5a.mobile.core.location.EgyptLocations
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.UpdateProfileRequestDto
import com.tab5a.mobile.core.network.UserProfileDto
import com.tab5a.mobile.data.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.util.Locale

enum class HandleCheckStatus {
    IDLE,
    CHECKING,
    AVAILABLE,
    UNAVAILABLE
}

data class EditProfileUiState(
    val initializedUserId: Long? = null,
    val email: String = "",
    val profileImageUrl: String? = null,
    val originalName: String = "",
    val originalHandle: String = "",
    val originalBio: String = "",
    val originalLocation: String = "",
    val name: String = "",
    val handle: String = "",
    val bio: String = "",
    val governorate: String = "",
    val area: String = "",
    val nameError: String? = null,
    val handleError: String? = null,
    val bioError: String? = null,
    val locationError: String? = null,
    val handleCheckStatus: HandleCheckStatus = HandleCheckStatus.IDLE,
    val isSaving: Boolean = false,
    val submitError: String? = null
) {
    val formattedLocation: String
        get() = EgyptLocations.format(area = area, governorate = governorate)

    val isDirty: Boolean
        get() = name.trim() != originalName.trim() ||
            handle.trim() != originalHandle.trim() ||
            bio.trim() != originalBio.trim() ||
            formattedLocation != originalLocation.trim()

    val canSave: Boolean
        get() = isDirty &&
            !isSaving &&
            handleCheckStatus != HandleCheckStatus.CHECKING &&
            handleCheckStatus != HandleCheckStatus.UNAVAILABLE &&
            nameError == null &&
            handleError == null &&
            bioError == null &&
            locationError == null
}

class EditProfileViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: ProfileRepository,
    private val handleDebounceMs: Long = DEFAULT_DEBOUNCE_MS
) : ViewModel() {

    @Suppress("unused")
    constructor(savedStateHandle: SavedStateHandle) : this(
        savedStateHandle = savedStateHandle,
        repository = ProfileRepository(ApiClient.profileApi),
        handleDebounceMs = DEFAULT_DEBOUNCE_MS
    )

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 400L
        const val MIN_NAME_LENGTH = 2
        const val MAX_NAME_LENGTH = 50
        const val MAX_BIO_LENGTH = 160
        const val MAX_LOCATION_LENGTH = 100

        private val HANDLE_REGEX = Regex("^(?!\\.)[a-z0-9_.]{3,30}(?<!\\.)$")
        private val CONTROL_CHARS = Regex("[\\p{Cntrl}]")

        private const val KEY_USER_ID = "edit_profile_user_id"
        private const val KEY_NAME = "edit_profile_name"
        private const val KEY_HANDLE = "edit_profile_handle"
        private const val KEY_BIO = "edit_profile_bio"
        private const val KEY_GOV = "edit_profile_gov"
        private const val KEY_AREA = "edit_profile_area"
    }

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private var handleCheckJob: Job? = null

    fun initialize(profile: UserProfileDto) {
        val current = _uiState.value
        if (current.initializedUserId == profile.id) {
            // Keep draft, refresh avatar/email if updated externally
            _uiState.update {
                it.copy(
                    email = profile.email,
                    profileImageUrl = profile.profileImageUrl
                )
            }
            return
        }

        val savedUserId = savedStateHandle.get<Long>(KEY_USER_ID)
        val hasSavedDraft = savedUserId == profile.id
        val origName = profile.name.trim()
        val origHandle = profile.handle?.trim()?.removePrefix("@")?.lowercase(Locale.ROOT).orEmpty()
        val origBio = profile.bio?.trim().orEmpty()
        val origLocation = profile.location?.trim().orEmpty()
        val (origArea, origGov) = EgyptLocations.parse(origLocation)

        val draftName = if (hasSavedDraft) savedStateHandle.get<String>(KEY_NAME) ?: origName else origName
        val draftHandle = if (hasSavedDraft) savedStateHandle.get<String>(KEY_HANDLE) ?: origHandle else origHandle
        val draftBio = if (hasSavedDraft) savedStateHandle.get<String>(KEY_BIO) ?: origBio else origBio
        val draftGov = if (hasSavedDraft) savedStateHandle.get<String>(KEY_GOV) ?: origGov else origGov
        val draftArea = if (hasSavedDraft) savedStateHandle.get<String>(KEY_AREA) ?: origArea else origArea

        savedStateHandle[KEY_USER_ID] = profile.id
        persistDraft(draftName, draftHandle, draftBio, draftGov, draftArea)

        val handleErr = validateHandleLocal(draftHandle)
        _uiState.value = EditProfileUiState(
            initializedUserId = profile.id,
            email = profile.email,
            profileImageUrl = profile.profileImageUrl,
            originalName = origName,
            originalHandle = origHandle,
            originalBio = origBio,
            originalLocation = origLocation,
            name = draftName,
            handle = draftHandle,
            bio = draftBio,
            governorate = draftGov,
            area = draftArea,
            nameError = validateName(draftName),
            handleError = handleErr,
            bioError = validateBio(draftBio),
            locationError = validateLocation(draftArea, draftGov),
            handleCheckStatus = HandleCheckStatus.IDLE
        )

        if (draftHandle.isNotEmpty() && draftHandle != origHandle && handleErr == null) {
            scheduleHandleCheck(draftHandle)
        }
    }

    fun onNameChange(value: String) {
        val sanitized = value.replace(CONTROL_CHARS, "")
        savedStateHandle[KEY_NAME] = sanitized
        _uiState.update {
            it.copy(
                name = sanitized,
                nameError = validateName(sanitized),
                submitError = null
            )
        }
    }

    fun onHandleChange(value: String) {
        val normalized = value.replace(CONTROL_CHARS, "").trimStart().removePrefix("@").lowercase(Locale.ROOT)
        savedStateHandle[KEY_HANDLE] = normalized
        val localError = validateHandleLocal(normalized)
        val orig = _uiState.value.originalHandle

        handleCheckJob?.cancel()
        val needsRemoteCheck = normalized.isNotEmpty() && normalized != orig && localError == null

        _uiState.update {
            it.copy(
                handle = normalized,
                handleError = localError,
                handleCheckStatus = if (needsRemoteCheck) HandleCheckStatus.CHECKING else HandleCheckStatus.IDLE,
                submitError = null
            )
        }

        if (needsRemoteCheck) {
            scheduleHandleCheck(normalized)
        }
    }

    fun onBioChange(value: String) {
        val capped = if (value.length > MAX_BIO_LENGTH) value.take(MAX_BIO_LENGTH) else value
        savedStateHandle[KEY_BIO] = capped
        _uiState.update {
            it.copy(
                bio = capped,
                bioError = validateBio(capped),
                submitError = null
            )
        }
    }

    fun onGovernorateChange(value: String) {
        savedStateHandle[KEY_GOV] = value
        _uiState.update {
            it.copy(
                governorate = value,
                locationError = validateLocation(it.area, value),
                submitError = null
            )
        }
    }

    fun onAreaChange(value: String) {
        val sanitized = value.replace(CONTROL_CHARS, "")
        savedStateHandle[KEY_AREA] = sanitized
        _uiState.update {
            it.copy(
                area = sanitized,
                locationError = validateLocation(sanitized, it.governorate),
                submitError = null
            )
        }
    }

    fun save(onSaved: (UserProfileDto) -> Unit) {
        val state = _uiState.value
        val nameErr = validateName(state.name)
        val handleErr = state.handleError ?: validateHandleLocal(state.handle)
        val bioErr = validateBio(state.bio)
        val locErr = validateLocation(state.area, state.governorate)

        if (nameErr != null || handleErr != null || bioErr != null || locErr != null) {
            _uiState.update {
                it.copy(nameError = nameErr, handleError = handleErr, bioError = bioErr, locationError = locErr)
            }
            return
        }
        if (!state.canSave) return

        val trimmedName = state.name.trim()
        val trimmedHandle = state.handle.trim()
        val trimmedBio = state.bio.trim()
        val nextLocation = state.formattedLocation

        val request = UpdateProfileRequestDto(
            name = trimmedName.takeIf { it != state.originalName },
            handle = trimmedHandle.takeIf { it != state.originalHandle },
            bio = trimmedBio.takeIf { it != state.originalBio },
            location = nextLocation.takeIf { it != state.originalLocation }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, submitError = null) }
            try {
                val updated = repository.updateMyProfile(request)
                clearDraft()
                onSaved(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                applyHttpError(e)
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(isSaving = false, submitError = "Couldn't save your profile. Please try again.")
                }
            }
        }
    }

    fun clearDraft() {
        handleCheckJob?.cancel()
        savedStateHandle.remove<Long>(KEY_USER_ID)
        savedStateHandle.remove<String>(KEY_NAME)
        savedStateHandle.remove<String>(KEY_HANDLE)
        savedStateHandle.remove<String>(KEY_BIO)
        savedStateHandle.remove<String>(KEY_GOV)
        savedStateHandle.remove<String>(KEY_AREA)
        _uiState.value = EditProfileUiState()
    }

    private fun scheduleHandleCheck(candidate: String) {
        handleCheckJob?.cancel()
        handleCheckJob = viewModelScope.launch {
            if (handleDebounceMs > 0L) delay(handleDebounceMs)
            try {
                val response = repository.checkHandleAvailability(candidate)
                _uiState.update { current ->
                    if (current.handle != candidate) return@update current
                    if (response.available) {
                        current.copy(handleCheckStatus = HandleCheckStatus.AVAILABLE, handleError = null)
                    } else {
                        current.copy(
                            handleCheckStatus = HandleCheckStatus.UNAVAILABLE,
                            handleError = response.reason ?: "This username is unavailable"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { current ->
                    if (current.handle != candidate) return@update current
                    current.copy(handleCheckStatus = HandleCheckStatus.IDLE)
                }
            }
        }
    }

    private fun applyHttpError(ex: HttpException) {
        val rawBody = runCatching { ex.response()?.errorBody()?.string() }.getOrNull()
        val parsed = runCatching {
            rawBody?.let { JsonParser.parseString(it).asJsonObject }
        }.getOrNull()

        val code = parsed?.get("code")?.takeIf { !it.isJsonNull }?.asString
        val message = parsed?.get("message")?.takeIf { !it.isJsonNull }?.asString
        val fieldErrors = parsed?.getAsJsonObject("fieldErrors")

        var nameErr: String? = fieldErrors?.get("name")?.asString
        var handleErr: String? = fieldErrors?.get("handle")?.asString
        var bioErr: String? = fieldErrors?.get("bio")?.asString
        var locErr: String? = fieldErrors?.get("location")?.asString
        var generalErr: String? = null
        var checkStatus = _uiState.value.handleCheckStatus

        when (code) {
            "PROFILE_HANDLE_TAKEN", "PROFILE_HANDLE_RESERVED", "PROFILE_INVALID_HANDLE" -> {
                handleErr = message ?: "This username is unavailable"
                checkStatus = HandleCheckStatus.UNAVAILABLE
            }
            "PROFILE_INVALID_NAME" -> nameErr = message ?: "Invalid display name"
            "PROFILE_INVALID_BIO" -> bioErr = message ?: "Invalid bio"
            "PROFILE_INVALID_LOCATION" -> locErr = message ?: "Invalid location"
            else -> {
                if (ex.code() == 409) {
                    handleErr = message ?: "This username is already taken"
                    checkStatus = HandleCheckStatus.UNAVAILABLE
                } else if (nameErr == null && handleErr == null && bioErr == null && locErr == null) {
                    generalErr = message ?: "Couldn't save your profile. Please check your entries."
                }
            }
        }

        _uiState.update {
            it.copy(
                isSaving = false,
                nameError = nameErr ?: it.nameError,
                handleError = handleErr ?: it.handleError,
                bioError = bioErr ?: it.bioError,
                locationError = locErr ?: it.locationError,
                handleCheckStatus = checkStatus,
                submitError = generalErr
            )
        }
    }

    private fun persistDraft(name: String, handle: String, bio: String, gov: String, area: String) {
        savedStateHandle[KEY_NAME] = name
        savedStateHandle[KEY_HANDLE] = handle
        savedStateHandle[KEY_BIO] = bio
        savedStateHandle[KEY_GOV] = gov
        savedStateHandle[KEY_AREA] = area
    }

    private fun validateName(value: String): String? {
        val len = value.trim().length
        return when {
            len == 0 -> "Display name is required"
            len < MIN_NAME_LENGTH -> "Use at least $MIN_NAME_LENGTH characters"
            len > MAX_NAME_LENGTH -> "Keep under $MAX_NAME_LENGTH characters"
            else -> null
        }
    }

    private fun validateHandleLocal(value: String): String? {
        if (value.isEmpty()) return null
        return if (HANDLE_REGEX.matches(value)) null
        else "3–30 letters, numbers, dots, or underscores (no leading/trailing dot)"
    }

    private fun validateBio(value: String): String? =
        if (value.trim().length > MAX_BIO_LENGTH) "Bio must be at most $MAX_BIO_LENGTH characters" else null

    private fun validateLocation(area: String, gov: String): String? =
        if (EgyptLocations.format(area, gov).length > MAX_LOCATION_LENGTH) {
            "Location must be at most $MAX_LOCATION_LENGTH characters"
        } else null
}
