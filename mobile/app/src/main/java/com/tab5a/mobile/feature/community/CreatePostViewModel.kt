package com.tab5a.mobile.feature.community

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.CommunitySearchResultDto
import com.tab5a.mobile.core.network.CreatePostRequest
import com.tab5a.mobile.core.network.PostImageInput
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.data.repository.CommunityRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import com.tab5a.mobile.core.network.PostImageResponse
import com.tab5a.mobile.core.network.UpdatePostRequest


enum class PostCategoryOption(
    val apiValue: String,
    val emoji: String,
    val label: String,
    val placeholder: String
) {
    RECIPE(
        apiValue = "RECIPES",
        emoji = "🍝",
        label = "Recipe",
        placeholder = "Share your recipe, kitchen secret, or food review with the Alexandria community..."
    ),
    REVIEW(
        apiValue = "REVIEWS",
        emoji = "⭐",
        label = "Review",
        placeholder = "Share your honest review of a dish or cloud kitchen..."
    ),
    KITCHEN_HACKS(
        apiValue = "KITCHEN_HACKS",
        emoji = "💡",
        label = "Kitchen Hacks",
        placeholder = "Share a clever cooking tip or kitchen hack..."
    ),
    QA(
        apiValue = "QA",
        emoji = "❓",
        label = "Q&A",
        placeholder = "Ask the Alexandria food community a question..."
    ),
    HEALTHY(
        apiValue = "HEALTHY",
        emoji = "🥗",
        label = "Healthy",
        placeholder = "Share a nutritious recipe or healthy eating tip..."
    )
}

data class CreatePostUiState(
    val editingPostId: Long? = null,
    val selectedCategory: PostCategoryOption = PostCategoryOption.RECIPE,
    val isPublic: Boolean = true,
    val caption: String = "",
    val existingImages: List<PostImageResponse> = emptyList(),
    val selectedImageUris: List<Uri> = emptyList(),
    val prepTimeBadge: String = "",
    val isRecommended: Boolean? = null, // true = Recommended, false = Not Recommended
    val selectedMentions: List<CommunitySearchResultDto> = emptyList(),
    val isMentionSearchOpen: Boolean = false,
    val mentionSearchQuery: String = "",
    val mentionSearchType: String = "VENDOR",
    val mentionSearchResults: List<CommunitySearchResultDto> = emptyList(),
    val isSearchingMentions: Boolean = false,
    val mentionSearchError: String? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    val isEditMode: Boolean
        get() = editingPostId != null

    val totalImagesCount: Int
        get() = existingImages.size + selectedImageUris.size

    val requiresMention: Boolean
        get() = selectedCategory == PostCategoryOption.REVIEW && isRecommended != null

    val missingRequiredMention: Boolean
        get() = requiresMention && selectedMentions.isEmpty()

    val canSubmit: Boolean
        get() = !isSubmitting &&
                (caption.isNotBlank() || totalImagesCount > 0) &&
                !missingRequiredMention
}

class CreatePostViewModel(
    private val repository: CommunityRepository = CommunityRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private var mentionSearchJob: Job? = null

    fun selectCategory(category: PostCategoryOption) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun togglePrivacy() {
        _uiState.update { it.copy(isPublic = !it.isPublic) }
    }

    fun updateCaption(text: String) {
        if (text.length <= 1000) {
            _uiState.update { it.copy(caption = text) }
        }
    }

    fun addImages(uris: List<Uri>) {
        _uiState.update { state ->
            val maxNew = (5 - state.existingImages.size).coerceAtLeast(0)
            val combined = (state.selectedImageUris + uris).distinct().take(maxNew)
            state.copy(selectedImageUris = combined)
        }
    }

    fun removeImage(uri: Uri) {
        _uiState.update { state ->
            state.copy(selectedImageUris = state.selectedImageUris.filterNot { it == uri })
        }
    }

    fun loadPostForEdit(post: PostResponse) {
        mentionSearchJob?.cancel()
        val categoryOption = PostCategoryOption.entries.firstOrNull { it.apiValue == post.category }
            ?: PostCategoryOption.RECIPE

        val kitchenMentions = if (post.mentionedKitchens.isNotEmpty()) {
            post.mentionedKitchens.map {
                CommunitySearchResultDto(id = it.id, name = it.name, avatarUrl = null, type = "VENDOR")
            }
        } else {
            post.mentionedKitchenIds.map {
                CommunitySearchResultDto(id = it, name = "Kitchen #$it", avatarUrl = null, type = "VENDOR")
            }
        }

        val userMentions = if (post.mentionedUsers.isNotEmpty()) {
            post.mentionedUsers.map {
                CommunitySearchResultDto(id = it.id, name = it.name, avatarUrl = null, type = "USER")
            }
        } else {
            post.mentionedUserIds.map {
                CommunitySearchResultDto(id = it, name = "User #$it", avatarUrl = null, type = "USER")
            }
        }

        _uiState.value = CreatePostUiState(
            editingPostId = post.id,
            selectedCategory = categoryOption,
            isPublic = post.isPublic,
            caption = post.caption.orEmpty(),
            existingImages = post.images,
            selectedImageUris = emptyList(),
            prepTimeBadge = post.prepTimeBadge.orEmpty(),
            isRecommended = post.isRecommended,
            selectedMentions = (kitchenMentions + userMentions).distinctBy { "${it.type}_${it.id}" }
        )
    }

    fun removeExistingImage(imageId: Long) {
        _uiState.update { state ->
            state.copy(existingImages = state.existingImages.filterNot { it.id == imageId })
        }
    }

    fun updatePrepTime(value: String) {
        _uiState.update { it.copy(prepTimeBadge = value) }
    }

    fun selectVerdict(recommended: Boolean) {
        _uiState.update { state ->
            state.copy(isRecommended = if (state.isRecommended == recommended) null else recommended)
        }
    }

    fun openMentionSearch() {
        _uiState.update {
            it.copy(
                isMentionSearchOpen = true,
                mentionSearchQuery = "",
                mentionSearchResults = emptyList(),
                mentionSearchError = null
            )
        }
    }

    fun closeMentionSearch() {
        mentionSearchJob?.cancel()
        _uiState.update {
            it.copy(
                isMentionSearchOpen = false,
                isSearchingMentions = false
            )
        }
    }

    fun onMentionQueryChange(query: String) {
        _uiState.update { it.copy(mentionSearchQuery = query, mentionSearchError = null) }
        triggerMentionSearch()
    }

    fun onMentionTypeChange(type: String) {
        if (_uiState.value.mentionSearchType == type) return
        _uiState.update {
            it.copy(
                mentionSearchType = type,
                mentionSearchResults = emptyList(),
                mentionSearchError = null
            )
        }
        triggerMentionSearch()
    }

    private fun triggerMentionSearch() {
        mentionSearchJob?.cancel()
        val query = _uiState.value.mentionSearchQuery.trim()
        val type = _uiState.value.mentionSearchType
        if (query.isBlank()) {
            _uiState.update { it.copy(mentionSearchResults = emptyList(), isSearchingMentions = false) }
            return
        }

        mentionSearchJob = viewModelScope.launch {
            delay(300)
            _uiState.update { it.copy(isSearchingMentions = true, mentionSearchError = null) }
            repository.searchCommunity(query = query, type = type)
                .onSuccess { results ->
                    _uiState.update { it.copy(mentionSearchResults = results, isSearchingMentions = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isSearchingMentions = false,
                            mentionSearchError = error.message ?: "Search failed"
                        )
                    }
                }
        }
    }

    fun addMention(item: CommunitySearchResultDto) {
        _uiState.update { state ->
            val alreadyAdded = state.selectedMentions.any { it.id == item.id && it.type == item.type }
            val updated = if (alreadyAdded) state.selectedMentions else state.selectedMentions + item
            state.copy(
                selectedMentions = updated,
                isMentionSearchOpen = false,
                mentionSearchQuery = "",
                mentionSearchResults = emptyList()
            )
        }
    }

    fun removeMention(item: CommunitySearchResultDto) {
        _uiState.update { state ->
            state.copy(
                selectedMentions = state.selectedMentions.filterNot { it.id == item.id && it.type == item.type }
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun reset() {
        mentionSearchJob?.cancel()
        _uiState.value = CreatePostUiState()
    }

    fun submitPost(
        contentResolver: ContentResolver,
        onSuccess: (PostResponse) -> Unit
    ) {
        val state = _uiState.value
        if (!state.canSubmit) return

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                // 1. Upload images first if any
                val uploadedImages = if (state.selectedImageUris.isNotEmpty()) {
                    val parts = withContext(Dispatchers.IO) {
                        state.selectedImageUris.mapIndexedNotNull { index, uri ->
                            uriToMultipartPart(contentResolver, uri, index)
                        }
                    }
                    val uploadResult = repository.uploadPostImages(parts)
                    if (uploadResult.isFailure) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = uploadResult.exceptionOrNull()?.message
                                    ?: "Failed to upload images"
                            )
                        }
                        return@launch
                    }
                    uploadResult.getOrDefault(emptyList()).map {
                        PostImageInput(imageKey = it.imageKey, thumbnailKey = it.thumbnailKey)
                    }
                } else {
                    emptyList()
                }

                // 2. Combine existing images + newly uploaded images
                val allImages = state.existingImages.map {
                    PostImageInput(imageKey = it.imageKey, thumbnailKey = it.thumbnailKey)
                } + uploadedImages

                val mentionedUserIds = state.selectedMentions
                    .filter { it.type == "USER" }
                    .map { it.id }

                val mentionedKitchenIds = state.selectedMentions
                    .filter { it.type == "VENDOR" }
                    .map { it.id }

                val prepTime = if (state.selectedCategory == PostCategoryOption.RECIPE) {
                    state.prepTimeBadge.trim().ifBlank { null }
                } else null

                val kitchenId = if (state.selectedCategory == PostCategoryOption.REVIEW && state.isRecommended != null) {
                    mentionedKitchenIds.firstOrNull()
                } else null

                val verdict = if (state.selectedCategory == PostCategoryOption.REVIEW) {
                    state.isRecommended
                } else null

                val result = if (state.editingPostId != null) {
                    repository.updatePost(
                        postId = state.editingPostId,
                        request = UpdatePostRequest(
                            category = state.selectedCategory.apiValue,
                            caption = state.caption.trim().ifBlank { null },
                            isPublic = state.isPublic,
                            prepTimeBadge = prepTime,
                            kitchenId = kitchenId,
                            isRecommended = verdict,
                            images = allImages,
                            mentionedUserIds = mentionedUserIds,
                            mentionedKitchenIds = mentionedKitchenIds
                        )
                    )
                } else {
                    repository.createPost(
                        CreatePostRequest(
                            category = state.selectedCategory.apiValue,
                            caption = state.caption.trim().ifBlank { null },
                            isPublic = state.isPublic,
                            prepTimeBadge = prepTime,
                            kitchenId = kitchenId,
                            isRecommended = verdict,
                            images = allImages,
                            mentionedUserIds = mentionedUserIds,
                            mentionedKitchenIds = mentionedKitchenIds
                        )
                    )
                }

                result
                    .onSuccess { savedPost ->
                        reset()
                        onSuccess(savedPost)
                    }
                    .onFailure { error ->
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                errorMessage = error.message
                                    ?: if (state.isEditMode) "Failed to update post" else "Failed to publish post"
                            )
                        }
                    }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = e.message ?: "Unexpected error"
                    )
                }
            }
        }
    }

    private fun uriToMultipartPart(
        contentResolver: ContentResolver,
        uri: Uri,
        index: Int
    ): MultipartBody.Part? {
        val mimeType = contentResolver.getType(uri) ?: "image/jpeg"
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val ext = if (mimeType.contains("png")) "png" else "jpg"
        val requestBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        return MultipartBody.Part.createFormData("files", "post_image_$index.$ext", requestBody)
    }
}
