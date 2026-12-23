package com.tab5a.mobile.feature.community

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.CreatePostRequest
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.MentionSuggestionDto
import com.tab5a.mobile.data.repository.CommunityRepository
import com.tab5a.mobile.feature.community.components.MentionAutocompletePanel
import com.tab5a.mobile.feature.community.components.QuotedPostPreview
import com.tab5a.mobile.feature.community.components.ShareSheetTarget
import kotlinx.coroutines.delay
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import kotlinx.coroutines.launch

private val QuoteCategories = listOf(
    "RECIPES" to "Recipe",
    "KITCHEN_HACKS" to "Kitchen Hack",
    "REVIEWS" to "Review",
    "QA" to "Q&A",
    "HEALTHY" to "Healthy"
)

@Composable
fun QuotePostScreen(
    target: ShareSheetTarget,
    authorName: String,
    authorAvatarUrl: String?,
    repository: CommunityRepository = remember { CommunityRepository() },
    onClose: () -> Unit,
    onQuoted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val defaultCategory = remember(target.category) {
        QuoteCategories.firstOrNull { it.first.equals(target.category, ignoreCase = true) }?.first ?: "RECIPES"
    }
    var selectedCategory by rememberSaveable(target.postId) { mutableStateOf(defaultCategory) }
    var captionField by remember(target.postId) { mutableStateOf(TextFieldValue("")) }
    var mentions by remember(target.postId) { mutableStateOf<List<MentionDraft>>(emptyList()) }
    var activeToken by remember(target.postId) { mutableStateOf<ActiveMentionToken?>(null) }
    var suggestions by remember(target.postId) { mutableStateOf<List<MentionSuggestionDto>>(emptyList()) }
    var isSearchingMentions by remember(target.postId) { mutableStateOf(false) }
    var selectedMentionIdx by remember(target.postId) { mutableIntStateOf(0) }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(activeToken?.query, activeToken?.startIndex) {
        val token = activeToken
        if (token == null) {
            suggestions = emptyList()
            isSearchingMentions = false
            return@LaunchedEffect
        }
        delay(250L)
        isSearchingMentions = true
        repository.searchMentions(token.query, limit = 8)
            .onSuccess {
                suggestions = it
                selectedMentionIdx = 0
                isSearchingMentions = false
            }
            .onFailure {
                suggestions = emptyList()
                isSearchingMentions = false
            }
    }

    val applySuggestion: (MentionSuggestionDto) -> Unit = { suggestion ->
        activeToken?.let { token ->
            val label = suggestion.insertLabel.trim().removePrefix("@").ifEmpty { suggestion.displayName.trim() }
            val (nextText, nextCursor) = insertMentionToken(captionField.text, token, label)
            if (nextText.length <= 1000) {
                captionField = TextFieldValue(nextText, TextRange(nextCursor))
                val draft = MentionDraft(suggestion.targetType.uppercase(), suggestion.targetId, label)
                mentions = mentions.filterNot {
                    it.targetType.equals(draft.targetType, ignoreCase = true) && it.targetId == draft.targetId
                } + draft
                activeToken = null
                suggestions = emptyList()
                selectedMentionIdx = 0
            }
        }
    }

    BackHandler(enabled = !isSubmitting, onBack = onClose)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onClose, enabled = !isSubmitting, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel",
                            tint = Tab5aTextPrimary
                        )
                    }
                    Text(
                        text = "Quote Post",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary
                    )
                    Button(
                        onClick = {
                            val clean = captionField.text.trim()
                            if (clean.isEmpty() || isSubmitting) return@Button
                            val activeMentions = pruneMentionsForText(clean, mentions)
                            isSubmitting = true
                            scope.launch {
                                repository.createPost(
                                    CreatePostRequest(
                                        category = selectedCategory,
                                        caption = clean,
                                        mentionedUserIds = activeMentions.filter { it.targetType == "USER" }.map { it.targetId },
                                        mentionedKitchenIds = activeMentions.filter { it.targetType == "KITCHEN" }.map { it.targetId },
                                        mentions = activeMentions.map { it.toRequest() },
                                        quotedPostId = target.postId
                                    )
                                ).onSuccess {
                                    isSubmitting = false
                                    CommunityPostSync.emit(
                                        PostSyncEvent.InteractionUpdated(
                                            postId = target.postId,
                                            quotesCount = target.quotesCount + 1
                                        )
                                    )
                                    CommunityPostSync.emit(PostSyncEvent.PostCreated)
                                    Toast.makeText(context, "Quote published!", Toast.LENGTH_SHORT).show()
                                    onQuoted()
                                }.onFailure { error ->
                                    isSubmitting = false
                                    Toast.makeText(
                                        context,
                                        error.message ?: "Couldn't publish quote.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        enabled = captionField.text.trim().isNotEmpty() && !isSubmitting,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarissaRed,
                            contentColor = TahiniIvory
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        modifier = Modifier.height(40.dp)
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = TahiniIvory,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text("Post", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                HorizontalDivider(color = Tab5aBorder, thickness = 1.dp)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val resolvedAvatar = remember(authorAvatarUrl) { MediaUrlResolver.resolve(authorAvatarUrl) }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SteamCream),
                    contentAlignment = Alignment.Center
                ) {
                    if (!resolvedAvatar.isNullOrBlank()) {
                        AsyncImage(
                            model = resolvedAvatar,
                            contentDescription = authorName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = authorName.ifBlank { "U" }.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            color = PotBrown
                        )
                    }
                }
                Text(
                    text = authorName.ifBlank { "tabخa User" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Tab5aTextPrimary
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuoteCategories.forEach { (key, label) ->
                    val selected = key == selectedCategory
                    Surface(
                        color = if (selected) SteamCream else Tab5aSurface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, if (selected) HarissaRed else Tab5aBorder),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = !isSubmitting) { selectedCategory = key }
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) PotBrown else Tab5aTextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Tab5aSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = captionField,
                            onValueChange = { next ->
                                if (next.text.length <= 1000) {
                                    captionField = next
                                    activeToken = findActiveMentionToken(next.text, next.selection.end)
                                }
                            },
                            placeholder = { Text("Add a comment... Type @ to mention", color = Tab5aTextSecondary) },
                            enabled = !isSubmitting,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedTextColor = Tab5aTextPrimary,
                                unfocusedTextColor = Tab5aTextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 110.dp)
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown || activeToken == null) false
                                    else when (event.key) {
                                        Key.DirectionDown -> {
                                            if (suggestions.isNotEmpty()) selectedMentionIdx = (selectedMentionIdx + 1) % suggestions.size
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            if (suggestions.isNotEmpty()) selectedMentionIdx = (selectedMentionIdx - 1 + suggestions.size) % suggestions.size
                                            true
                                        }
                                        Key.Enter -> {
                                            val chosen = suggestions.getOrNull(selectedMentionIdx)
                                            if (chosen != null) {
                                                applySuggestion(chosen)
                                                true
                                            } else false
                                        }
                                        Key.Escape -> {
                                            activeToken = null
                                            suggestions = emptyList()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                        )
                        Text(
                            text = "${captionField.text.length}/1000",
                            fontSize = 11.sp,
                            color = Tab5aTextSecondary,
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(end = 12.dp, bottom = 8.dp)
                        )
                    }
                }
                if (activeToken != null) {
                    MentionAutocompletePanel(
                        suggestions = suggestions,
                        isLoading = isSearchingMentions,
                        selectedIndex = selectedMentionIdx,
                        onSelect = applySuggestion
                    )
                }
            }

            QuotedPostPreview(quoted = target.quotedSummary)

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
