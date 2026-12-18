package com.tab5a.mobile.feature.donations

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CharityPartnerDto
import com.tab5a.mobile.core.network.DonationBatchDto
import com.tab5a.mobile.core.network.DonationImpactDto
import com.tab5a.mobile.core.network.SaveDonationRequestDto
import com.tab5a.mobile.data.repository.VendorDonationsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

enum class DonationStatusGroup(val label: String, val apiValue: String) {
    ACTIVE("Active", "ACTIVE"),
    SCHEDULED("Scheduled", "SCHEDULED"),
    COMPLETED("Completed", "COMPLETED")
}

enum class DonationSource {
    MENU,
    CUSTOM
}

enum class DonationUnitOption(val label: String, val apiValue: String, val shortLabel: String) {
    PORTIONS("Portions", "PORTIONS", "portions"),
    TRAYS("Family Trays", "TRAYS", "trays"),
    BOXES("Boxes", "BOXES", "boxes")
}

data class DonationFormDraft(
    val editingDonationId: Long? = null,
    val source: DonationSource = DonationSource.MENU,
    val menuDishId: Long? = null,
    val title: String = "",
    val quantity: Int = 4,
    val unit: DonationUnitOption = DonationUnitOption.PORTIONS,
    val notes: String = "",
    val tags: Set<String> = DEFAULT_TAGS,
    val recipientType: String = "NEAREST_CHARITY",
    val partnerId: Long? = null,
    val pickupDateIso: String = LocalDate.now(CAIRO_ZONE).toString(),
    val startTimeHm: String = "16:30",
    val endTimeHm: String = "17:30",
    val handoffMode: String = "PICKUP",
    val safetyConfirmed: Boolean = false,
    val existingPhotoUrl: String? = null,
    val clearPhoto: Boolean = false
) {
    companion object {
        val CAIRO_ZONE: ZoneId = ZoneId.of("Africa/Cairo")
        val DEFAULT_TAGS = setOf("Sealed Containers", "Cooked Today", "Halal")
        val ALL_TAGS = listOf(
            "Sealed Containers",
            "Cooked Today",
            "Halal",
            "Vegetarian",
            "Requires Reheating"
        )
    }
}

class DonationPhotoData(val bytes: ByteArray, val mimeType: String)

data class VendorDonationsUiState(
    val impact: DonationImpactDto = DonationImpactDto(),
    val partners: List<CharityPartnerDto> = emptyList(),
    val donations: List<DonationBatchDto> = emptyList(),
    val selectedGroup: DonationStatusGroup = DonationStatusGroup.ACTIVE,
    val activeCount: Long = 0,
    val scheduledCount: Long = 0,
    val completedCount: Long = 0,
    val page: Int = 0,
    val hasNext: Boolean = false,
    val hasLoaded: Boolean = false,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val busyDonationIds: Set<Long> = emptySet(),
    val isSubmitting: Boolean = false,
    val formError: String? = null,
    val message: String? = null,
    val draft: DonationFormDraft = DonationFormDraft()
)

class VendorDonationsViewModel internal constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: VendorDonationsRepository,
    private val clock: () -> Instant
) : ViewModel() {

    // Required public (SavedStateHandle) constructor for ComponentActivity.by viewModels()
    constructor(savedStateHandle: SavedStateHandle) : this(
        savedStateHandle = savedStateHandle,
        repository = VendorDonationsRepository(ApiClient.vendorDonationsApi),
        clock = Instant::now
    )

    private val _uiState = MutableStateFlow(VendorDonationsUiState(draft = restoreDraft()))
    val uiState: StateFlow<VendorDonationsUiState> = _uiState.asStateFlow()

    private var generation = 0L

    fun load() = fetchAll(refreshing = _uiState.value.hasLoaded)

    fun refresh() = fetchAll(refreshing = true)

    fun selectGroup(group: DonationStatusGroup) {
        if (_uiState.value.selectedGroup == group && _uiState.value.hasLoaded) return
        _uiState.update { it.copy(selectedGroup = group) }
        loadDonationsPage(reset = true)
    }

    fun loadMore() = loadDonationsPage(reset = false)

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    fun clearFormError() {
        savedStateHandle.remove<Long>(KEY_CREATED_ID)
        _uiState.update { it.copy(formError = null) }
    }

    fun startNewDraft(source: DonationSource) {
        val nowCairo = ZonedDateTime.ofInstant(clock(), DonationFormDraft.CAIRO_ZONE)
        val roundedStart = nowCairo.plusMinutes(30).withSecond(0).withNano(0)
        val roundedEnd = roundedStart.plusHours(1)
        val next = DonationFormDraft(
            source = source,
            pickupDateIso = roundedStart.toLocalDate().toString(),
            startTimeHm = String.format("%02d:%02d", roundedStart.hour, roundedStart.minute),
            endTimeHm = String.format("%02d:%02d", roundedEnd.hour, roundedEnd.minute),
            safetyConfirmed = false
        )
        savedStateHandle.remove<Long>(KEY_CREATED_ID)
        updateDraft(next)
        _uiState.update { it.copy(formError = null) }
    }

    fun startEditDraft(batch: DonationBatchDto) {
        val startZdt = runCatching {
            Instant.parse(batch.pickupStart).atZone(DonationFormDraft.CAIRO_ZONE)
        }.getOrElse { ZonedDateTime.now(DonationFormDraft.CAIRO_ZONE).plusHours(1) }
        val endZdt = runCatching {
            Instant.parse(batch.pickupEnd).atZone(DonationFormDraft.CAIRO_ZONE)
        }.getOrElse { startZdt.plusHours(1) }
        val unit = DonationUnitOption.entries.firstOrNull { it.apiValue == batch.unit }
            ?: DonationUnitOption.PORTIONS
        val next = DonationFormDraft(
            editingDonationId = batch.id,
            source = if (batch.menuDishId != null) DonationSource.MENU else DonationSource.CUSTOM,
            menuDishId = batch.menuDishId,
            title = batch.title,
            quantity = batch.quantity.coerceAtLeast(1),
            unit = unit,
            notes = batch.notes.orEmpty(),
            tags = batch.tags.toSet(),
            recipientType = batch.recipientType,
            partnerId = batch.partnerId,
            pickupDateIso = startZdt.toLocalDate().toString(),
            startTimeHm = String.format("%02d:%02d", startZdt.hour, startZdt.minute),
            endTimeHm = String.format("%02d:%02d", endZdt.hour, endZdt.minute),
            handoffMode = batch.handoffMode,
            safetyConfirmed = batch.safetyConfirmed,
            existingPhotoUrl = batch.photoUrl ?: batch.thumbnailUrl,
            clearPhoto = false
        )
        savedStateHandle.remove<Long>(KEY_CREATED_ID)
        updateDraft(next)
        _uiState.update { it.copy(formError = null) }
    }

    fun updateDraft(transform: (DonationFormDraft) -> DonationFormDraft) {
        updateDraft(transform(_uiState.value.draft))
    }

    private fun updateDraft(draft: DonationFormDraft) {
        persistDraft(draft)
        _uiState.update { it.copy(draft = draft, formError = null) }
    }

    fun submitDraft(photo: DonationPhotoData?, onSuccess: () -> Unit) {
        if (_uiState.value.isSubmitting) return
        val draft = _uiState.value.draft
        val validationError = validateDraft(draft, clock())
        if (validationError != null) {
            _uiState.update { it.copy(formError = validationError) }
            return
        }

        val (startInstant, endInstant) = parseWindowInstants(draft) ?: run {
            _uiState.update { it.copy(formError = "Please select a valid pickup date and time window") }
            return
        }

        val request = SaveDonationRequestDto(
            menuDishId = if (draft.source == DonationSource.MENU) draft.menuDishId else null,
            title = draft.title.trim(),
            quantity = draft.quantity,
            unit = draft.unit.apiValue,
            notes = draft.notes.trim().takeIf { it.isNotEmpty() },
            tags = draft.tags.sorted(),
            recipientType = draft.recipientType,
            partnerId = if (draft.recipientType == "SPECIFIC_PARTNER") draft.partnerId else null,
            pickupStart = startInstant.toString(),
            pickupEnd = endInstant.toString(),
            handoffMode = draft.handoffMode,
            safetyConfirmed = draft.safetyConfirmed,
            clearPhoto = draft.clearPhoto
        )

        val token = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, formError = null) }
            var savedOnce = false
            try {
                val targetId = draft.editingDonationId ?: savedStateHandle.get<Long>(KEY_CREATED_ID)
                val saved = if (targetId == null) {
                    repository.createDonation(request)
                } else {
                    repository.updateDonation(targetId, request)
                }
                if (draft.editingDonationId == null) {
                    savedStateHandle[KEY_CREATED_ID] = saved.id
                }
                savedOnce = true

                if (photo != null) {
                    repository.uploadPhoto(saved.id, photo.bytes, photo.mimeType)
                }

                if (token != generation) return@launch
                savedStateHandle.remove<Long>(KEY_CREATED_ID)
                val successMsg = if (draft.editingDonationId == null) {
                    "Donation batch published!"
                } else {
                    "Donation updated"
                }
                _uiState.update { it.copy(isSubmitting = false, formError = null, message = successMsg) }
                fetchAll(refreshing = true)
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != generation) return@launch
                val reason = extractError(e, if (savedOnce) "Photo upload failed" else "Couldn't save donation")
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = if (savedOnce) "Donation saved, but photo failed: $reason" else reason
                    )
                }
            }
        }
    }

    fun markHandedOver(donationId: Long) {
        if (donationId in _uiState.value.busyDonationIds) return
        val token = generation
        _uiState.update { it.copy(busyDonationIds = it.busyDonationIds + donationId) }
        viewModelScope.launch {
            try {
                repository.markHandedOver(donationId)
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        busyDonationIds = it.busyDonationIds - donationId,
                        message = "Handover confirmed! Thank you for sharing."
                    )
                }
                fetchAll(refreshing = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        busyDonationIds = it.busyDonationIds - donationId,
                        message = extractError(e, "Couldn't confirm handover")
                    )
                }
            }
        }
    }

    fun cancelDonation(donationId: Long) {
        if (donationId in _uiState.value.busyDonationIds) return
        val token = generation
        _uiState.update { it.copy(busyDonationIds = it.busyDonationIds + donationId) }
        viewModelScope.launch {
            try {
                repository.cancelDonation(donationId)
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        busyDonationIds = it.busyDonationIds - donationId,
                        message = "Donation cancelled"
                    )
                }
                fetchAll(refreshing = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        busyDonationIds = it.busyDonationIds - donationId,
                        message = extractError(e, "Couldn't cancel donation")
                    )
                }
            }
        }
    }

    fun reset() {
        generation++
        savedStateHandle.remove<Long>(KEY_CREATED_ID)
        _uiState.value = VendorDonationsUiState()
    }

    private fun fetchAll(refreshing: Boolean) {
        val token = generation
        val group = _uiState.value.selectedGroup
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = !refreshing, isRefreshing = refreshing, errorMessage = null)
            }
            try {
                val page = repository.listDonations(group.apiValue, page = 0, size = PAGE_SIZE)
                if (token != generation) return@launch
                _uiState.update { state ->
                    if (state.selectedGroup != group) state else state.copy(
                        donations = page.donations,
                        page = page.page,
                        hasNext = page.hasNext,
                        activeCount = page.activeCount,
                        scheduledCount = page.scheduledCount,
                        completedCount = page.completedCount,
                        hasLoaded = true,
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = extractError(e, "Couldn't load donations. Please try again.")
                    )
                }
            }

            runCatching { repository.getImpact() }.getOrNull()?.let { impact ->
                if (token == generation) _uiState.update { it.copy(impact = impact) }
            }
            runCatching { repository.listCharityPartners() }.getOrNull()?.let { partners ->
                if (token == generation) _uiState.update { it.copy(partners = partners) }
            }
        }
    }

    private fun loadDonationsPage(reset: Boolean) {
        val current = _uiState.value
        if (!reset && (!current.hasNext || current.isLoadingMore)) return
        val targetPage = if (reset) 0 else current.page + 1
        val group = current.selectedGroup
        val token = generation
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = if (reset && !it.hasLoaded) true else it.isLoading,
                    isRefreshing = if (reset && it.hasLoaded) true else it.isRefreshing,
                    isLoadingMore = if (!reset) true else it.isLoadingMore,
                    errorMessage = if (reset) null else it.errorMessage
                )
            }
            try {
                val page = repository.listDonations(group.apiValue, page = targetPage, size = PAGE_SIZE)
                if (token != generation || _uiState.value.selectedGroup != group) return@launch
                _uiState.update { state ->
                    state.copy(
                        donations = if (reset) page.donations else state.donations + page.donations,
                        page = page.page,
                        hasNext = page.hasNext,
                        activeCount = page.activeCount,
                        scheduledCount = page.scheduledCount,
                        completedCount = page.completedCount,
                        hasLoaded = true,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = extractError(e, "Couldn't load donations")
                    )
                }
            }
        }
    }

    private fun persistDraft(draft: DonationFormDraft) {
        savedStateHandle[KEY_EDIT_ID] = draft.editingDonationId
        savedStateHandle[KEY_SOURCE] = draft.source.name
        savedStateHandle[KEY_DISH_ID] = draft.menuDishId
        savedStateHandle[KEY_TITLE] = draft.title
        savedStateHandle[KEY_QTY] = draft.quantity
        savedStateHandle[KEY_UNIT] = draft.unit.name
        savedStateHandle[KEY_NOTES] = draft.notes
        savedStateHandle[KEY_TAGS] = ArrayList(draft.tags)
        savedStateHandle[KEY_RECIPIENT] = draft.recipientType
        savedStateHandle[KEY_PARTNER_ID] = draft.partnerId
        savedStateHandle[KEY_DATE] = draft.pickupDateIso
        savedStateHandle[KEY_START] = draft.startTimeHm
        savedStateHandle[KEY_END] = draft.endTimeHm
        savedStateHandle[KEY_HANDOFF] = draft.handoffMode
        savedStateHandle[KEY_SAFETY] = draft.safetyConfirmed
        savedStateHandle[KEY_PHOTO_URL] = draft.existingPhotoUrl
        savedStateHandle[KEY_CLEAR_PHOTO] = draft.clearPhoto
    }

    private fun restoreDraft(): DonationFormDraft {
        val defaults = DonationFormDraft()
        return DonationFormDraft(
            editingDonationId = savedStateHandle[KEY_EDIT_ID],
            source = savedStateHandle.get<String>(KEY_SOURCE)
                ?.let { runCatching { DonationSource.valueOf(it) }.getOrNull() } ?: defaults.source,
            menuDishId = savedStateHandle[KEY_DISH_ID],
            title = savedStateHandle[KEY_TITLE] ?: defaults.title,
            quantity = (savedStateHandle.get<Int>(KEY_QTY) ?: defaults.quantity).coerceAtLeast(1),
            unit = savedStateHandle.get<String>(KEY_UNIT)
                ?.let { runCatching { DonationUnitOption.valueOf(it) }.getOrNull() } ?: defaults.unit,
            notes = savedStateHandle[KEY_NOTES] ?: defaults.notes,
            tags = savedStateHandle.get<ArrayList<String>>(KEY_TAGS)?.toSet() ?: defaults.tags,
            recipientType = savedStateHandle[KEY_RECIPIENT] ?: defaults.recipientType,
            partnerId = savedStateHandle[KEY_PARTNER_ID],
            pickupDateIso = savedStateHandle[KEY_DATE] ?: defaults.pickupDateIso,
            startTimeHm = savedStateHandle[KEY_START] ?: defaults.startTimeHm,
            endTimeHm = savedStateHandle[KEY_END] ?: defaults.endTimeHm,
            handoffMode = savedStateHandle[KEY_HANDOFF] ?: defaults.handoffMode,
            safetyConfirmed = savedStateHandle[KEY_SAFETY] ?: defaults.safetyConfirmed,
            existingPhotoUrl = savedStateHandle[KEY_PHOTO_URL],
            clearPhoto = savedStateHandle[KEY_CLEAR_PHOTO] ?: defaults.clearPhoto
        )
    }

    private fun extractError(e: Exception, fallback: String): String {
        if (e is HttpException) {
            val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.getOrNull(1)?.let { return it }
        }
        return e.message?.takeIf { it.isNotBlank() } ?: fallback
    }

    companion object {
        private const val PAGE_SIZE = 20
        private const val KEY_CREATED_ID = "donation_created_id"
        private const val KEY_EDIT_ID = "donation_edit_id"
        private const val KEY_SOURCE = "donation_source"
        private const val KEY_DISH_ID = "donation_dish_id"
        private const val KEY_TITLE = "donation_title"
        private const val KEY_QTY = "donation_qty"
        private const val KEY_UNIT = "donation_unit"
        private const val KEY_NOTES = "donation_notes"
        private const val KEY_TAGS = "donation_tags"
        private const val KEY_RECIPIENT = "donation_recipient"
        private const val KEY_PARTNER_ID = "donation_partner_id"
        private const val KEY_DATE = "donation_date"
        private const val KEY_START = "donation_start"
        private const val KEY_END = "donation_end"
        private const val KEY_HANDOFF = "donation_handoff"
        private const val KEY_SAFETY = "donation_safety"
        private const val KEY_PHOTO_URL = "donation_photo_url"
        private const val KEY_CLEAR_PHOTO = "donation_clear_photo"

        fun validateDraft(draft: DonationFormDraft, now: Instant = Instant.now()): String? {
            if (draft.title.trim().isEmpty()) return "Please enter a dish or meal name"
            if (draft.quantity < 1) return "Quantity must be at least 1"
            if (draft.recipientType == "SPECIFIC_PARTNER" && draft.partnerId == null) {
                return "Please choose a verified charity partner"
            }
            val window = parseWindowInstants(draft) ?: return "Please select a valid pickup date and time window"
            if (!window.second.isAfter(window.first)) {
                return "Pickup end time must be after start time"
            }
            if (draft.editingDonationId == null &&
                (window.first.isBefore(now.minusSeconds(15 * 60)) || !window.second.isAfter(now))
            ) {
                return "Pickup window cannot be in the past"
            }
            if (!draft.safetyConfirmed) {
                return "Please confirm the food-safety pledge before publishing"
            }
            return null
        }

        fun parseWindowInstants(draft: DonationFormDraft): Pair<Instant, Instant>? = runCatching {
            val date = LocalDate.parse(draft.pickupDateIso)
            val start = LocalTime.parse(draft.startTimeHm)
            val end = LocalTime.parse(draft.endTimeHm)
            val zone = DonationFormDraft.CAIRO_ZONE
            val startInstant = ZonedDateTime.of(date, start, zone).toInstant()
            val endInstant = ZonedDateTime.of(date, end, zone).toInstant()
            startInstant to endInstant
        }.getOrNull()
    }
}
