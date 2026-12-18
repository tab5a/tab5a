package com.tab5a.mobile.feature.community

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.feature.community.components.CommentsBottomSheet
import com.tab5a.mobile.feature.community.components.PostCard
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityFeedScreen(
    onNewPostClick: () -> Unit = {},
    onEditPostClick: (PostResponse) -> Unit = {},
    onUserClick: (Long) -> Unit = {},
    onKitchenClick: (Long) -> Unit = {},
    currentUserId: Long? = null,
    viewModel: CommunityFeedViewModel = viewModel(),
    showTitleRow: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var postToDelete by remember { mutableStateOf<PostResponse?>(null) }
    var isMutatingPost by remember { mutableStateOf(false) }

    val isFabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40
        }
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadNextPage()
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
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewPostClick,
                expanded = isFabExpanded,
                containerColor = HarissaRed,
                contentColor = TahiniIvory,
                shape = CircleShape,
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "New Post",
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = "New Post",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CommunityTopHeader(
                selectedTab = uiState.selectedTab,
                onTabSelected = viewModel::selectTab,
                onSearchClick = viewModel::openSearch,
                showTitleRow = showTitleRow
            )

            // 2. Topics Quick Strip
            TopicsStrip(
                selectedTopic = uiState.selectedTopic,
                onTopicClick = viewModel::selectTopic
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize()
            ) {
                when {
                    uiState.isLoading && uiState.posts.isEmpty() -> {
                        CircularProgressIndicator(
                            color = HarissaRed,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    !uiState.isLoading && uiState.posts.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (uiState.selectedTab == FeedTab.FOLLOWING) {
                                    "No posts from people you follow yet"
                                } else {
                                    "No posts in this category yet"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = Tab5aTextPrimary
                            )
                            Text(
                                text = "Be the first to share a recipe or kitchen hack!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(uiState.posts, key = { it.id }) { post ->
                                PostCard(
                                    post = post,
                                    followStatus = uiState.followStatusByAuthorId[post.author.id],
                                    isOwnPost = post.author.id == currentUserId,
                                    onFollowClick = { viewModel.toggleFollow(post.author.id) },
                                    onLikeClick = { viewModel.toggleLike(post.id) },
                                    onCommentClick = { viewModel.openComments(post.id) },
                                    onBookmarkClick = { viewModel.toggleBookmark(post.id) },
                                    onShareClick = { sharePost(context, post) },
                                    onKitchenClick = onKitchenClick,
                                    onUserClick = onUserClick,
                                    onEditClick = { onEditPostClick(post) },
                                    onDeleteClick = { postToDelete = post }
                                )
                            }

                            if (uiState.isLoadingMore) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = HarissaRed,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.activeCommentsPostId != null) {
        CommentsBottomSheet(
            comments = uiState.comments,
            isLoading = uiState.isCommentsLoading,
            isSending = uiState.isSendingComment,
            onDismiss = viewModel::closeComments,
            onSendComment = viewModel::addComment
        )
    }

    if (uiState.isSearchOpen) {
        CommunitySearchOverlay(
            query = uiState.searchQuery,
            selectedType = uiState.searchType,
            results = uiState.searchResults,
            isSearching = uiState.isSearching,
            errorMessage = uiState.searchError,
            onQueryChange = viewModel::onSearchQueryChange,
            onTypeChange = viewModel::onSearchTypeChange,
            onResultClick = { result ->
                viewModel.closeSearch()
                if (result.type == "VENDOR") {
                    onKitchenClick(result.id)
                } else {
                    onUserClick(result.id)
                }
            },
            onDismiss = viewModel::closeSearch
        )
    }

    postToDelete?.let { targetPost ->
        AlertDialog(
            onDismissRequest = { if (!isMutatingPost) postToDelete = null },
            containerColor = Tab5aSurface,
            title = {
                Text(
                    text = "Delete Post?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Tab5aTextPrimary
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete this post? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Tab5aTextSecondary
                )
            },
            confirmButton = {
                Button(
                    enabled = !isMutatingPost,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = HarissaRed,
                        contentColor = Color.White
                    ),
                    onClick = {
                        isMutatingPost = true
                        viewModel.deletePost(targetPost.id) { success ->
                            isMutatingPost = false
                            if (success) postToDelete = null
                        }
                    }
                ) {
                    Text(if (isMutatingPost) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isMutatingPost,
                    onClick = { postToDelete = null }
                ) {
                    Text("Cancel", color = Tab5aTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CommunityTopHeader(
    selectedTab: FeedTab,
    onTabSelected: (FeedTab) -> Unit,
    onSearchClick: () -> Unit,
    showTitleRow: Boolean = true
) {
    Surface(
        color = Tab5aSurface,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showTitleRow) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_community_groups),
                            contentDescription = null,
                            tint = HarissaRed,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Food Community",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Tab5aTextPrimary
                        )
                    }

                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Tab5aFieldBackground)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = Tab5aTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Tab5aFieldBackground)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FeedTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (isSelected) HarissaRed else Tab5aFieldBackground)
                            .clickable { onTabSelected(tab) }
                            .padding(horizontal = 18.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) TahiniIvory else Tab5aTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicsStrip(
    selectedTopic: FeedTopic?,
    onTopicClick: (FeedTopic) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(FeedTopic.entries) { topic ->
            val isSelected = topic == selectedTopic
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isSelected) SteamCream else Tab5aSurface)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) HarissaRed.copy(alpha = 0.4f) else Tab5aBorder,
                        shape = CircleShape
                    )
                    .clickable { onTopicClick(topic) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(text = topic.emoji, fontSize = 13.sp)
                Text(
                    text = topic.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) PotBrown else Tab5aTextPrimary
                )
            }
        }
    }
}

private fun sharePost(context: Context, post: PostResponse) {
    val captionPart = post.caption?.takeIf { it.isNotBlank() }?.let { "\n\n$it" } ?: ""
    val shareText = "Check out ${post.author.name}'s post on Tab5a!$captionPart"

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Tab5a Community Post")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }

    val chooser = Intent.createChooser(sendIntent, "Share post via")
    context.startActivity(chooser)
}
