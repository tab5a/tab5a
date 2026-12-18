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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.PostResponse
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
    initialPost: PostResponse? = null,
    viewModel: CreatePostViewModel = remember { CreatePostViewModel() }
) {
    LaunchedEffect(initialPost?.id) {
        if (initialPost != null) {
            viewModel.loadPostForEdit(initialPost)
        } else {
            viewModel.reset()
        }
    }

    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()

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
                        text = if (uiState.isEditMode) "Edit Post" else "New Post",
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
                                text = if (uiState.isEditMode) "Save" else "Post",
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
                        text = "Alexandria, Egypt",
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

            // 3. Caption Box + Counter
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(1.dp, Tab5aBorder, RoundedCornerShape(14.dp)),
                shape = RoundedCornerShape(14.dp),
                color = Tab5aSurface
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = uiState.caption,
                        onValueChange = viewModel::updateCaption,
                        placeholder = {
                            Text(
                                text = uiState.selectedCategory.placeholder,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Tab5aTextSecondary.copy(alpha = 0.75f)
                            )
                        },
                        minLines = 4,
                        maxLines = 8,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${uiState.caption.length}/1000",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tab5aTextSecondary,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }

            // 4. Photo Picker Strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.existingImages, key = { "existing_${it.id}" }) { img ->
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Tab5aFieldBackground)
                    ) {
                        AsyncImage(
                            model = img.imageUrl ?: img.thumbnailUrl,
                            contentDescription = "Existing photo",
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
                                .clickable { viewModel.removeExistingImage(img.id) },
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

                if (uiState.totalImagesCount < 5) {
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

            // 6. Mentions Card (Available in all categories)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .border(
                        width = 1.dp,
                        color = if (uiState.missingRequiredMention) HarissaRed else Tab5aBorder,
                        shape = RoundedCornerShape(14.dp)
                    ),
                shape = RoundedCornerShape(14.dp),
                color = Tab5aSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = viewModel::openMentionSearch),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (uiState.requiresMention) "Tag a Kitchen or User *" else "Tag a Kitchen or User",
                                style = MaterialTheme.typography.labelLarge,
                                color = Tab5aTextPrimary
                            )
                            if (uiState.missingRequiredMention) {
                                Text(
                                    text = "Required when you select Recommended or Not Recommended",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = HarissaRed
                                )
                            }
                        }
                        Text(
                            text = "+ Add",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = HarissaRed
                        )
                    }

                    if (uiState.selectedMentions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                items = uiState.selectedMentions,
                                key = { "${it.type}_${it.id}" }
                            ) { mention ->
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(SteamCream)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (mention.type == "VENDOR") "🍳 @${mention.name}" else "@${mention.name}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PotBrown
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove mention",
                                        tint = PotBrown,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable { viewModel.removeMention(mention) }
                                    )
                                }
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

    if (uiState.isMentionSearchOpen) {
        CommunitySearchOverlay(
            query = uiState.mentionSearchQuery,
            selectedType = uiState.mentionSearchType,
            results = uiState.mentionSearchResults,
            isSearching = uiState.isSearchingMentions,
            errorMessage = uiState.mentionSearchError,
            onQueryChange = viewModel::onMentionQueryChange,
            onTypeChange = viewModel::onMentionTypeChange,
            onResultClick = viewModel::addMention,
            onDismiss = viewModel::closeMentionSearch
        )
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
