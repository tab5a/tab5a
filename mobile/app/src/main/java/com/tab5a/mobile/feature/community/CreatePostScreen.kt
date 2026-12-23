package com.tab5a.mobile.feature.community

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.feature.community.components.MentionAutocompletePanel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory

@Composable
fun CreatePostScreen(
    authorName: String,
    authorAvatarUrl: String?,
    onClose: () -> Unit,
    onPostCreated: (PostResponse) -> Unit,
    editingPost: PostResponse? = null,
    viewModel: CreatePostViewModel = remember(editingPost?.id) { CreatePostViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    var captionField by remember(editingPost?.id) {
        val initial = editingPost?.caption.orEmpty()
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }

    LaunchedEffect(editingPost?.id) {
        if (editingPost != null) {
            viewModel.startEditing(editingPost)
            val initial = editingPost.caption.orEmpty()
            captionField = TextFieldValue(initial, TextRange(initial.length))
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addImages(uris)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    Scaffold(
        containerColor = Tab5aBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        topBar = {
            Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            viewModel.reset()
                            onClose()
                        },
                        enabled = !uiState.isSubmitting
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = Tab5aTextPrimary
                        )
                    }

                    Text(
                        text = if (uiState.isEditing) "Edit Post" else "New Post",
                        style = MaterialTheme.typography.titleMedium,
                        color = Tab5aTextPrimary
                    )

                    Button(
                        onClick = {
                            viewModel.submitPost(
                                contentResolver = context.contentResolver,
                                onSuccess = onPostCreated
                            )
                        },
                        enabled = uiState.canSubmit,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarissaRed,
                            contentColor = TahiniIvory,
                            disabledContainerColor = Tab5aFieldBackground,
                            disabledContentColor = Tab5aTextSecondary
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        if (uiState.isSubmitting) {
                            CircularProgressIndicator(
                                color = TahiniIvory,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = if (uiState.isEditing) "Save" else "Post",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. Author & Privacy Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SteamCream),
                    contentAlignment = Alignment.Center
                ) {
                    if (!authorAvatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = authorAvatarUrl,
                            contentDescription = authorName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = authorName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = PotBrown
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = "Egypt",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tab5aTextSecondary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (uiState.isPublic) SteamCream else Tab5aFieldBackground)
                            .clickable(onClick = viewModel::togglePrivacy)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (uiState.isPublic) "Public (For You)" else "Followers Only",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (uiState.isPublic) PotBrown else Tab5aTextSecondary
                        )
                    }
                }
            }

            // 2. Category Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = Tab5aTextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PostCategoryOption.entries) { option ->
                        val selected = option == uiState.selectedCategory
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) SteamCream else Tab5aFieldBackground)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) HarissaRed else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.selectCategory(option) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = option.emoji, fontSize = 13.sp)
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) PotBrown else Tab5aTextSecondary
                            )
                        }
                    }
                }
            }

            // 3. Caption Box + Counter + @Mention Autocomplete
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Tab5aBorder, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = Tab5aSurface
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        OutlinedTextField(
                            value = captionField,
                            onValueChange = { next ->
                                if (next.text.length <= 1000) {
                                    val textChanged = next.text != captionField.text
                                    captionField = next
                                    if (textChanged) {
                                        viewModel.updateCaption(next.text, next.selection.end)
                                    } else {
                                        viewModel.onMentionCursorMoved(next.selection.end)
                                    }
                                }
                            },
                            placeholder = {
                                Text(
                                    text = uiState.selectedCategory.placeholder,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Tab5aTextSecondary.copy(alpha = 0.75f)
                                )
                            },
                            enabled = !uiState.isSubmitting,
                            minLines = 4,
                            maxLines = 8,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown || uiState.activeMentionToken == null) {
                                        false
                                    } else when (event.key) {
                                        Key.DirectionDown -> {
                                            viewModel.moveMentionSelection(1)
                                            true
                                        }
                                        Key.DirectionUp -> {
                                            viewModel.moveMentionSelection(-1)
                                            true
                                        }
                                        Key.Enter -> {
                                            val chosen = uiState.mentionSuggestions.getOrNull(uiState.selectedMentionIndex)
                                            if (chosen != null) {
                                                viewModel.applyMention(chosen)?.let { (newText, newCursor) ->
                                                    captionField = TextFieldValue(newText, TextRange(newCursor))
                                                }
                                                true
                                            } else false
                                        }
                                        Key.Escape -> {
                                            viewModel.dismissMentions()
                                            true
                                        }
                                        else -> false
                                    }
                                }
                        )
                        Text(
                            text = "${captionField.text.length}/1000",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tab5aTextSecondary,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }

                if (uiState.activeMentionToken != null) {
                    MentionAutocompletePanel(
                        suggestions = uiState.mentionSuggestions,
                        isLoading = uiState.isSearchingMentions,
                        selectedIndex = uiState.selectedMentionIndex,
                        onSelect = { suggestion ->
                            viewModel.applyMention(suggestion)?.let { (newText, newCursor) ->
                                captionField = TextFieldValue(newText, TextRange(newCursor))
                            }
                        }
                    )
                }
            }

            // 4. Photo Picker Strip (existing + newly picked)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.existingImages, key = { "existing_${it.id}_${it.imageKey}" }) { img ->
                    val resolved = remember(img.imageUrl, img.thumbnailUrl) {
                        MediaUrlResolver.resolve(img.thumbnailUrl?.takeIf { it.isNotBlank() } ?: img.imageUrl)
                    }
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Tab5aFieldBackground)
                    ) {
                        if (!resolved.isNullOrBlank()) {
                            AsyncImage(
                                model = resolved,
                                contentDescription = "Existing photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable(enabled = !uiState.isSubmitting) {
                                    viewModel.removeExistingImage(img.id, img.imageKey)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                items(uiState.selectedImageUris, key = { it.toString() }) { uri ->
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Tab5aFieldBackground)
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable { viewModel.removeImage(uri) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove photo",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (uiState.totalImageCount < 5) {
                    item {
                        Column(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Tab5aFieldBackground)
                                .border(1.5.dp, Tab5aBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add_a_photo),
                                contentDescription = "Add Photo",
                                tint = HarissaRed,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "+ Add Photo",
                                style = MaterialTheme.typography.labelMedium,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                }
            }

            // 5. Conditional Optional Field (Prep Time for Recipe / Verdict for Review)
            if (uiState.selectedCategory == PostCategoryOption.RECIPE ||
                uiState.selectedCategory == PostCategoryOption.REVIEW
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(1.dp, Tab5aBorder, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = Tab5aSurface
                ) {
                    if (uiState.selectedCategory == PostCategoryOption.RECIPE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Prep / Cook Time",
                                style = MaterialTheme.typography.labelLarge,
                                color = Tab5aTextPrimary
                            )
                            OutlinedTextField(
                                value = uiState.prepTimeBadge,
                                onValueChange = viewModel::updatePrepTime,
                                placeholder = {
                                    Text(
                                        text = "e.g., 3.5h simmer",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Tab5aTextSecondary
                                    )
                                },
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier.width(160.dp)
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Your Verdict",
                                style = MaterialTheme.typography.labelLarge,
                                color = Tab5aTextPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                VerdictOptionButton(
                                    label = "Recommended",
                                    selected = uiState.isRecommended == true,
                                    onClick = { viewModel.selectVerdict(true) },
                                    modifier = Modifier.weight(1f)
                                )
                                VerdictOptionButton(
                                    label = "Not Recommended",
                                    selected = uiState.isRecommended == false,
                                    onClick = { viewModel.selectVerdict(false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                color = Tab5aBorder.copy(alpha = 0.5f),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun VerdictOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) SteamCream else Tab5aFieldBackground)
            .border(
                width = 1.dp,
                color = if (selected) HarissaRed else Tab5aBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) PotBrown else Tab5aTextSecondary
        )
    }
}
