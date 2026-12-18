package com.tab5a.mobile.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import com.tab5a.mobile.core.network.ApiClient
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.UserProfileDto
import com.tab5a.mobile.data.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

enum class ProfileSegment {
    MY_POSTS,
    SAVED_POSTS,
    SAVED_KITCHENS
}

data class ProfileUiState(
    val profile: UserProfileDto? = null,
    val isLoadingProfile: Boolean = false,
    val isRefreshing: Boolean = false,
    val profileError: String? = null,
    val selectedSegment: ProfileSegment = ProfileSegment.MY_POSTS,
    val myPosts: List<CommunityPostDto> = emptyList(),
    val myPostsPage: Int = 0,
    val myPostsHasNext: Boolean = false,
    val isLoadingMyPosts: Boolean = false,
    val isLoadingMoreMyPosts: Boolean = false,
    val myPostsLoaded: Boolean = false,
    val myPostsError: String? = null,
    val savedPosts: List<CommunityPostDto> = emptyList(),
    val savedPostsPage: Int = 0,
    val savedPostsHasNext: Boolean = false,
    val isLoadingSavedPosts: Boolean = false,
    val isLoadingMoreSavedPosts: Boolean = false,
    val savedPostsLoaded: Boolean = false,
    val savedPostsError: String? = null,
    val isUpdatingPrivacy: Boolean = false,
    val privacyError: String? = null,
    val isUploadingAvatar: Boolean = false,
    val avatarError: String? = null
)

class ProfileViewModel(
    private val repository: ProfileRepository = ProfileRepository(ApiClient.profileApi)
) : ViewModel() {

    companion object {
        const val PAGE_SIZE = 10
    }

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private var generation: Long = 0L

    fun loadIfNeeded() {
        val state = _uiState.value
        if (state.profile == null && !state.isLoadingProfile) {
            loadProfileAndActiveSegment(isRefresh = false)
        }
    }

    fun loadProfileAndActiveSegment(isRefresh: Boolean = false) {
        val token = generation
        val segment = _uiState.value.selectedSegment
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingProfile = !isRefresh && it.profile == null,
                    isRefreshing = isRefresh,
                    profileError = null
                )
            }
            try {
                val profile = repository.getMyProfile()
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        profile = profile,
                        isLoadingProfile = false,
                        profileError = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isLoadingProfile = false,
                        isRefreshing = false,
                        profileError = "Couldn't load your profile. Pull to refresh or retry."
                    )
                }
                return@launch
            }

            when (segment) {
                ProfileSegment.MY_POSTS -> fetchMyPostsPage(page = 0, append = false, token = token, endRefresh = isRefresh)
                ProfileSegment.SAVED_POSTS -> fetchSavedPostsPage(page = 0, append = false, token = token, endRefresh = isRefresh)
                ProfileSegment.SAVED_KITCHENS -> {
                    if (token == generation && isRefresh) {
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                }
            }
        }
    }

    fun selectSegment(segment: ProfileSegment) {
        val previous = _uiState.value.selectedSegment
        if (previous == segment) return
        _uiState.update { it.copy(selectedSegment = segment) }

        val state = _uiState.value
        val token = generation
        when (segment) {
            ProfileSegment.MY_POSTS -> {
                if (!state.myPostsLoaded && !state.isLoadingMyPosts) {
                    viewModelScope.launch { fetchMyPostsPage(0, append = false, token = token, endRefresh = false) }
                }
            }
            ProfileSegment.SAVED_POSTS -> {
                if (!state.savedPostsLoaded && !state.isLoadingSavedPosts) {
                    viewModelScope.launch { fetchSavedPostsPage(0, append = false, token = token, endRefresh = false) }
                }
            }
            ProfileSegment.SAVED_KITCHENS -> Unit
        }
    }

    fun retryPosts() {
        val token = generation
        when (_uiState.value.selectedSegment) {
            ProfileSegment.MY_POSTS -> {
                viewModelScope.launch { fetchMyPostsPage(0, append = false, token = token, endRefresh = false) }
            }
            ProfileSegment.SAVED_POSTS -> {
                viewModelScope.launch { fetchSavedPostsPage(0, append = false, token = token, endRefresh = false) }
            }
            ProfileSegment.SAVED_KITCHENS -> Unit
        }
    }

    fun loadMore() {
        val state = _uiState.value
        val token = generation
        when (state.selectedSegment) {
            ProfileSegment.MY_POSTS -> {
                if (!state.myPostsHasNext || state.isLoadingMyPosts || state.isLoadingMoreMyPosts) return
                viewModelScope.launch {
                    fetchMyPostsPage(state.myPostsPage + 1, append = true, token = token, endRefresh = false)
                }
            }
            ProfileSegment.SAVED_POSTS -> {
                if (!state.savedPostsHasNext || state.isLoadingSavedPosts || state.isLoadingMoreSavedPosts) return
                viewModelScope.launch {
                    fetchSavedPostsPage(state.savedPostsPage + 1, append = true, token = token, endRefresh = false)
                }
            }
            ProfileSegment.SAVED_KITCHENS -> Unit
        }
    }

    fun togglePrivacy() {
        val state = _uiState.value
        val currentProfile = state.profile ?: return
        if (state.isUpdatingPrivacy) return
        val token = generation

        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingPrivacy = true, privacyError = null) }
            try {
                val updated = repository.updatePrivacy(!currentProfile.isPrivate)
                if (token != generation) return@launch
                _uiState.update { it.copy(profile = updated, isUpdatingPrivacy = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isUpdatingPrivacy = false,
                        privacyError = "Couldn't update privacy setting. Please try again."
                    )
                }
            }
        }
    }

    fun clearPrivacyError() {
        _uiState.update { it.copy(privacyError = null) }
    }

    fun clearAvatarError() {
        _uiState.update { it.copy(avatarError = null) }
    }

    fun applyUpdatedProfile(updated: UserProfileDto) {
        _uiState.update { it.copy(profile = updated, profileError = null) }
    }

    fun refreshProfileSilently() {
        val token = generation
        viewModelScope.launch {
            try {
                val refreshed = repository.getMyProfile()
                if (token != generation) return@launch
                _uiState.update { it.copy(profile = refreshed) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent refresh keeps existing UI intact on transient failure
            }
        }
    }

    fun refreshAfterPostCreated() {
        val state = _uiState.value
        if (state.profile == null) return
        if (state.selectedSegment == ProfileSegment.MY_POSTS) {
            loadProfileAndActiveSegment(isRefresh = false)
        } else {
            _uiState.update { it.copy(myPostsLoaded = false) }
            refreshProfileSilently()
        }
    }

    fun uploadAvatar(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        onSuccess: (UserProfileDto) -> Unit = {}
    ) {
        if (_uiState.value.isUploadingAvatar) return
        val token = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, avatarError = null) }
            try {
                val updated = repository.uploadAvatar(bytes = bytes, fileName = fileName, mimeType = mimeType)
                if (token != generation) return@launch
                _uiState.update { it.copy(profile = updated, isUploadingAvatar = false, avatarError = null) }
                onSuccess(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                if (token != generation) return@launch
                val serverMessage = extractHttpErrorMessage(e)
                _uiState.update {
                    it.copy(
                        isUploadingAvatar = false,
                        avatarError = serverMessage ?: "Couldn't upload your photo. Please try again."
                    )
                }
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isUploadingAvatar = false,
                        avatarError = "Couldn't upload your photo. Please try again."
                    )
                }
            }
        }
    }

    private fun extractHttpErrorMessage(ex: HttpException): String? {
        val rawBody = runCatching { ex.response()?.errorBody()?.string() }.getOrNull() ?: return null
        val json = runCatching { JsonParser.parseString(rawBody).asJsonObject }.getOrNull() ?: return null
        val message = json.get("message")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotEmpty() }
        if (message != null) return message
        return json.get("error")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun removeAvatar(onSuccess: (UserProfileDto) -> Unit = {}) {
        if (_uiState.value.isUploadingAvatar) return
        val token = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, avatarError = null) }
            try {
                val updated = repository.removeAvatar()
                if (token != generation) return@launch
                _uiState.update { it.copy(profile = updated, isUploadingAvatar = false, avatarError = null) }
                onSuccess(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (token != generation) return@launch
                _uiState.update {
                    it.copy(
                        isUploadingAvatar = false,
                        avatarError = "Couldn't remove your photo. Please try again."
                    )
                }
            }
        }
    }

    fun reset() {
        generation++
        _uiState.value = ProfileUiState()
    }

    private suspend fun fetchMyPostsPage(page: Int, append: Boolean, token: Long, endRefresh: Boolean) {
        if (token != generation) return
        _uiState.update {
            it.copy(
                isLoadingMyPosts = !append && !endRefresh,
                isLoadingMoreMyPosts = append,
                myPostsError = if (!append) null else it.myPostsError
            )
        }
        try {
            val response = repository.getMyPosts(page = page, size = PAGE_SIZE)
            if (token != generation) return
            _uiState.update {
                val merged = if (append) (it.myPosts + response.content).distinctBy { p -> p.id } else response.content
                it.copy(
                    myPosts = merged,
                    myPostsPage = response.page,
                    myPostsHasNext = response.hasNext,
                    isLoadingMyPosts = false,
                    isLoadingMoreMyPosts = false,
                    myPostsLoaded = true,
                    myPostsError = null,
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (token != generation) return
            _uiState.update {
                it.copy(
                    isLoadingMyPosts = false,
                    isLoadingMoreMyPosts = false,
                    myPostsError = if (append) "Couldn't load more posts." else "Couldn't load your posts.",
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        }
    }

    private suspend fun fetchSavedPostsPage(page: Int, append: Boolean, token: Long, endRefresh: Boolean) {
        if (token != generation) return
        _uiState.update {
            it.copy(
                isLoadingSavedPosts = !append && !endRefresh,
                isLoadingMoreSavedPosts = append,
                savedPostsError = if (!append) null else it.savedPostsError
            )
        }
        try {
            val response = repository.getMySavedPosts(page = page, size = PAGE_SIZE)
            if (token != generation) return
            _uiState.update {
                val merged = if (append) (it.savedPosts + response.content).distinctBy { p -> p.id } else response.content
                it.copy(
                    savedPosts = merged,
                    savedPostsPage = response.page,
                    savedPostsHasNext = response.hasNext,
                    isLoadingSavedPosts = false,
                    isLoadingMoreSavedPosts = false,
                    savedPostsLoaded = true,
                    savedPostsError = null,
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (token != generation) return
            _uiState.update {
                it.copy(
                    isLoadingSavedPosts = false,
                    isLoadingMoreSavedPosts = false,
                    savedPostsError = if (append) "Couldn't load more saved posts." else "Couldn't load saved posts.",
                    isRefreshing = if (endRefresh) false else it.isRefreshing
                )
            }
        }
    }
}
