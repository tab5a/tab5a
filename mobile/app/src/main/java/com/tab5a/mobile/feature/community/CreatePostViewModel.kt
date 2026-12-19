package com.tab5a.mobile.feature.community

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tab5a.mobile.core.network.CreatePostRequest
import com.tab5a.mobile.core.network.MentionSuggestionDto
import com.tab5a.mobile.core.network.PostImageInput
import com.tab5a.mobile.core.network.PostImageResponse
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.core.network.UpdatePostRequest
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
        placeholder = "Share your recipe, kitchen secret, or food review... Type @ to mention a user or kitchen"
    ),
    REVIEW(
        apiValue = "REVIEWS",
        emoji = "⭐",
        label = "Review",
        placeholder = "Share your honest review of a dish or cloud kitchen... Type @ to mention"
    ),
    KITCHEN_HACKS(
        apiValue = "KITCHEN_HACKS",
        emoji = "💡",
        label = "Kitchen Hacks",
        placeholder = "Share a clever cooking tip or kitchen hack... Type @ to mention"
    ),
    QA(
        apiValue = "QA",
        emoji = "❓",
        label = "Q&A",
        placeholder = "Ask the Tab5a food community a question... Type @ to mention"
    ),
    HEALTHY(
        apiValue = "HEALTHY",
        emoji = "🥗",
        label = "Healthy",
        placeholder = "Share a nutritious recipe or healthy eating tip... Type @ to mention"
    );

    companion object {
        fun fromApi(value: String?): PostCategoryOption =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: RECIPE
    }
}

data class CreatePostUiState(
    val editingPostId: Long? = null,
    val preservedTitle: String? = null,
    val preservedKitchenId: Long? = null,
    val selectedCategory: PostCategoryOption = PostCategoryOption.RECIPE,
    val isPublic: Boolean = true,
    val caption: String = "",
    val existingImages: List<PostImageResponse> = emptyList(),
    val selectedImageUris: List<Uri> = emptyList(),
    val prepTimeBadge: String = "",
    val isRecommended: Boolean? = null,
    val mentions: List<MentionDraft> = emptyList(),
    val activeMentionToken: ActiveMentionToken? = null,
    val mentionSuggestions: List<MentionSuggestionDto> = emptyList(),
    val isSearchingMentions: Boolean = false,
    val selectedMentionIndex: Int = 0,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
) {
    val isEditing: Boolean get() = editingPostId != null
    val totalImageCount: Int get() = existingImages.size + selectedImageUris.size
    val canSubmit: Boolean
        get() = !isSubmitting && (caption.isNotBlank() || !preservedTitle.isNullOrBlank() || totalImageCount > 0)
}

class CreatePostViewModel(
    private val repository: CommunityRepository = CommunityRepository(),
    private val mentionDebounceMs: Long = 250L
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreatePostUiState())
    val uiState: StateFlow<CreatePostUiState> = _uiState.asStateFlow()

    private var mentionSearchJob: Job? = null

    fun startEditing(post: PostResponse) {
        mentionSearchJob?.cancel()
        val initialMentions = post.mentions.mapNotNull { m ->
            val label = m.label.trim().removePrefix("@")
            if (label.isEmpty()) null else MentionDraft(m.targetType, m.targetId, label)
        }
        _uiState.value = CreatePostUiState(
            editingPostId = post.id,
            preservedTitle = post.title,
            preservedKitchenId = post.kitchenId,
            selectedCategory = PostCategoryOption.fromApi(post.category),
            isPublic = post.isPublic,
            caption = post.caption.orEmpty(),
            existingImages = post.images.sortedBy { it.displayOrder },
            selectedImageUris = emptyList(),
            prepTimeBadge = post.prepTimeBadge.orEmpty(),
            isRecommended = post.isRecommended,
            mentions = initialMentions
        )
    }

    fun selectCategory(category: PostCategoryOption) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun togglePrivacy() {
        _uiState.update { it.copy(isPublic = !it.isPublic) }
    }

    fun updateCaption(text: String, cursor: Int = text.length) {
        if (text.length > 1000) return
        val token = findActiveMentionToken(text, cursor)
        _uiState.update { state ->
            state.copy(
                caption = text,
                activeMentionToken = token,
                mentionSuggestions = if (token == null) emptyList() else state.mentionSuggestions,
                isSearchingMentions = if (token == null) false else state.isSearchingMentions,
                selectedMentionIndex = 0
            )
        }
        if (token == null) {
            mentionSearchJob?.cancel()
        } else {
            scheduleMentionSearch(token.query)
        }
    }

    fun onMentionCursorMoved(cursor: Int) {
        val text = _uiState.value.caption
        val token = findActiveMentionToken(text, cursor)
        val prev = _uiState.value.activeMentionToken
        if (token == prev) return
        _uiState.update {
            it.copy(
                activeMentionToken = token,
                mentionSuggestions = if (token == null) emptyList() else it.mentionSuggestions,
                isSearchingMentions = if (token == null) false else it.isSearchingMentions,
                selectedMentionIndex = 0
            )
        }
        if (token == null) {
            mentionSearchJob?.cancel()
        } else {
            scheduleMentionSearch(token.query)
        }
    }

    private fun scheduleMentionSearch(query: String) {
        mentionSearchJob?.cancel()
        mentionSearchJob = viewModelScope.launch {
            if (mentionDebounceMs > 0L) delay(mentionDebounceMs)
            _uiState.update { it.copy(isSearchingMentions = true) }
            repository.searchMentions(query = query, limit = 8)
                .onSuccess { results ->
                    _uiState.update { state ->
                        if (state.activeMentionToken == null) state
                        else state.copy(
                            mentionSuggestions = results,
                            isSearchingMentions = false,
                            selectedMentionIndex = 0
                        )
                    }
                }
                .onFailure {
                    _uiState.update { it.copy(isSearchingMentions = false, mentionSuggestions = emptyList()) }
                }
        }
    }

    fun moveMentionSelection(delta: Int) {
        _uiState.update { state ->
            val size = state.mentionSuggestions.size
            if (size == 0) state else {
                val next = ((state.selectedMentionIndex + delta) % size + size) % size
                state.copy(selectedMentionIndex = next)
            }
        }
    }

    fun dismissMentions() {
        mentionSearchJob?.cancel()
        _uiState.update {
            it.copy(activeMentionToken = null, mentionSuggestions = emptyList(), isSearchingMentions = false, selectedMentionIndex = 0)
        }
    }

    /**
     * Applies [suggestion] to the active `@query` token and returns the updated `(text, cursor)`
     * so the composable can update its `TextFieldValue` without cursor flicker.
     */
    fun applyMention(suggestion: MentionSuggestionDto): Pair<String, Int>? {
        val state = _uiState.value
        val token = state.activeMentionToken ?: return null
        val label = suggestion.insertLabel.trim().removePrefix("@").ifEmpty { suggestion.displayName.trim() }
        val (newText, newCursor) = insertMentionToken(state.caption, token, label)
        if (newText.length > 1000) return null
        mentionSearchJob?.cancel()
        val draft = MentionDraft(
            targetType = suggestion.targetType.uppercase(),
            targetId = suggestion.targetId,
            label = label
        )
        val updatedMentions = (state.mentions.filterNot {
            it.targetType.equals(draft.targetType, ignoreCase = true) && it.targetId == draft.targetId
        } + draft)
        _uiState.update {
            it.copy(
                caption = newText,
                mentions = updatedMentions,
                activeMentionToken = null,
                mentionSuggestions = emptyList(),
                isSearchingMentions = false,
                selectedMentionIndex = 0
            )
        }
        return newText to newCursor
    }

    fun addImages(uris: List<Uri>) {
        _uiState.update { state ->
            val remaining = (5 - state.existingImages.size).coerceAtLeast(0)
            val combined = (state.selectedImageUris + uris).distinct().take(remaining)
            state.copy(selectedImageUris = combined)
        }
    }

    fun removeExistingImage(imageId: Long, imageKey: String) {
        _uiState.update { state ->
            state.copy(existingImages = state.existingImages.filterNot { it.id == imageId && it.imageKey == imageKey })
        }
    }

    fun removeImage(uri: Uri) {
        _uiState.update { state ->
            state.copy(selectedImageUris = state.selectedImageUris.filterNot { it == uri })
        }
    }

    fun updatePrepTime(value: String) {
        _uiState.update { it.copy(prepTimeBadge = value) }
    }

    fun selectVerdict(recommended: Boolean) {
        _uiState.update { it.copy(isRecommended = recommended) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun reset() {
        mentionSearchJob?.cancel()
        _uiState.value = CreatePostUiState()
    }

    fun submitPost(
        contentResolver: ContentResolver?,
        onSuccess: (PostResponse) -> Unit
    ) {
        val state = _uiState.value
        if (!state.canSubmit) return

        val trimmedCaption = state.caption.trim()
        val combinedTextForMentions = listOfNotNull(state.preservedTitle, trimmedCaption).joinToString(" ")
        val activeMentions = pruneMentionsForText(combinedTextForMentions, state.mentions)

        _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val uploadedImages = if (state.selectedImageUris.isNotEmpty() && contentResolver != null) {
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

                val keptImages = state.existingImages.map {
                    PostImageInput(imageKey = it.imageKey, thumbnailKey = it.thumbnailKey)
                }
                val allImages = keptImages + uploadedImages
                val mentionRequests = activeMentions.map { it.toRequest() }
                val userIds = activeMentions.filter { it.targetType == "USER" }.map { it.targetId }
                val kitchenIds = activeMentions.filter { it.targetType == "KITCHEN" }.map { it.targetId }
                val prepTime = if (state.selectedCategory == PostCategoryOption.RECIPE) {
                    state.prepTimeBadge.trim().ifBlank { null }
                } else null
                val verdict = if (state.selectedCategory == PostCategoryOption.REVIEW) {
                    state.isRecommended
                } else null

                val editId = state.editingPostId
                if (editId != null) {
                    val request = UpdatePostRequest(
                        category = state.selectedCategory.apiValue,
                        title = state.preservedTitle,
                        caption = trimmedCaption.ifBlank { null },
                        isPublic = state.isPublic,
                        prepTimeBadge = prepTime,
                        kitchenId = if (state.selectedCategory == PostCategoryOption.REVIEW) state.preservedKitchenId else null,
                        isRecommended = verdict,
                        images = allImages,
                        mentionedUserIds = userIds,
                        mentionedKitchenIds = kitchenIds,
                        mentions = mentionRequests
                    )
                    repository.updatePost(editId, request)
                        .onSuccess { updated ->
                            CommunityPostSync.emit(PostSyncEvent.PostUpdated(updated))
                            reset()
                            onSuccess(updated)
                        }
                        .onFailure { error ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorMessage = error.message ?: "Failed to save changes"
                                )
                            }
                        }
                } else {
                    val request = CreatePostRequest(
                        category = state.selectedCategory.apiValue,
                        title = state.preservedTitle,
                        caption = trimmedCaption.ifBlank { null },
                        isPublic = state.isPublic,
                        prepTimeBadge = prepTime,
                        isRecommended = verdict,
                        images = allImages,
                        mentionedUserIds = userIds,
                        mentionedKitchenIds = kitchenIds,
                        mentions = mentionRequests
                    )
                    repository.createPost(request)
                        .onSuccess { createdPost ->
                            reset()
                            onSuccess(createdPost)
                        }
                        .onFailure { error ->
                            _uiState.update {
                                it.copy(
                                    isSubmitting = false,
                                    errorMessage = error.message ?: "Failed to publish post"
                                )
                            }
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
