package com.tab5a.mobile.feature.community

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CommunityKitchenSearchItemDto
import com.tab5a.mobile.core.network.CommunityUserSearchItemDto
import com.tab5a.mobile.core.network.MediaUrlResolver
import com.tab5a.mobile.core.network.PostResponse
import com.tab5a.mobile.feature.community.components.PostCard
import com.tab5a.mobile.feature.community.components.ShareSheetTarget
import com.tab5a.mobile.feature.community.components.toShareTarget
import com.tab5a.mobile.ui.components.AnimatedTab5aLogo
import com.tab5a.mobile.ui.components.Tab5aCard
import com.tab5a.mobile.ui.components.Tab5aEmptyStateCard
import com.tab5a.mobile.ui.components.Tab5aErrorStateCard
import com.tab5a.mobile.ui.components.Tab5aFilterPill
import com.tab5a.mobile.ui.components.Tab5aMotion
import com.tab5a.mobile.ui.components.Tab5aSearchField
import com.tab5a.mobile.ui.components.Tab5aSegmentedControl
import com.tab5a.mobile.ui.components.Tab5aSkeletonBox
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.components.Tab5aTopBar
import com.tab5a.mobile.ui.components.rememberReducedMotion
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import java.util.Locale

@Composable
fun CommunityFeedScreen(
    onNewPostClick: () -> Unit = {},
    viewModel: CommunityFeedViewModel = viewModel(),
    showTitleRow: Boolean = true,
    currentUserId: Long? = null,
    onOpenKitchen: (Long) -> Unit = {},
    onOpenPost: (postId: Long, focusComposer: Boolean) -> Unit = { _, _ -> },
    onOpenUserProfile: (Long) -> Unit = {},
    onOpenAvatar: (displayName: String, imageUrl: String?, userId: Long) -> Unit = { _, _, _ -> },
    onOpenShareSheet: (ShareSheetTarget) -> Unit = {},
    onEditPost: (PostResponse) -> Unit = {},
    onDeletePost: (Long) -> Unit = {},
    onFollowStatusChanged: (authorId: Long, status: String?) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val reducedMotion = rememberReducedMotion()
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }

    val browseListState = rememberLazyListState()
    val searchListState = rememberLazyListState()

    val searchTransition = updateTransition(
        targetState = isSearchExpanded,
        label = "CommunitySearchChoreography"
    )
    val searchProgress by searchTransition.animateFloat(
        transitionSpec = {
            if (reducedMotion) {
                snap()
            } else {
                tween(
                    durationMillis = Tab5aMotion.SearchMorphDurationMs,
                    easing = Tab5aMotion.DecelerateEasing
                )
            }
        },
        label = "CommunitySearchProgress"
    ) { expanded -> if (expanded) 1f else 0f }

    val collapseSearch = {
        keyboardController?.hide()
        isSearchExpanded = false
        viewModel.clearSearch()
    }

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    BackHandler(enabled = isSearchExpanded) {
        collapseSearch()
    }

    LaunchedEffect(uiState.selectedTab) {
        browseListState.scrollToItem(0)
    }

    val isFabExpanded by remember {
        derivedStateOf {
            !isSearchExpanded &&
                browseListState.firstVisibleItemIndex == 0 &&
                browseListState.firstVisibleItemScrollOffset < 40
        }
    }

    val shouldLoadMoreFeed by remember(isSearchExpanded) {
        derivedStateOf {
            if (isSearchExpanded) return@derivedStateOf false
            val totalItems = browseListState.layoutInfo.totalItemsCount
            val lastVisible = browseListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    val shouldLoadMoreSearch by remember(isSearchExpanded) {
        derivedStateOf {
            if (!isSearchExpanded) return@derivedStateOf false
            val totalItems = searchListState.layoutInfo.totalItemsCount
            val lastVisible = searchListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 3
        }
    }

    LaunchedEffect(shouldLoadMoreFeed) {
        if (shouldLoadMoreFeed) viewModel.loadNextPage()
    }

    LaunchedEffect(shouldLoadMoreSearch) {
        if (shouldLoadMoreSearch) viewModel.loadMoreSearch()
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    Scaffold(
        containerColor = Tab5aBackground,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!isSearchExpanded) {
                ExtendedFloatingActionButton(
                    onClick = onNewPostClick,
                    expanded = isFabExpanded,
                    containerColor = HarissaRed,
                    contentColor = Tab5aSurface,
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
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CommunityDualModeHeader(
                browseTab = uiState.selectedTab,
                searchTab = uiState.searchTab,
                searchQuery = uiState.searchQuery,
                isSearchExpanded = isSearchExpanded,
                searchProgress = searchProgress,
                reducedMotion = reducedMotion,
                showTitleRow = showTitleRow,
                onExpandSearch = { isSearchExpanded = true },
                onCollapseSearch = collapseSearch,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                onBrowseTabSelected = viewModel::selectTab,
                onSearchTabSelected = viewModel::selectSearchTab
            )

            val morphMs = if (reducedMotion) 0 else Tab5aMotion.SearchMorphDurationMs
            AnimatedVisibility(
                visible = !isSearchExpanded,
                enter = fadeIn(tween(morphMs, easing = Tab5aMotion.DecelerateEasing)) +
                    expandVertically(tween(morphMs, easing = Tab5aMotion.DecelerateEasing)),
                exit = fadeOut(tween((morphMs * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)) +
                    shrinkVertically(tween(morphMs, easing = Tab5aMotion.DecelerateEasing))
            ) {
                TopicsStrip(
                    selectedTopic = uiState.selectedTopic,
                    onTopicClick = viewModel::selectTopic
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = isSearchExpanded,
                    transitionSpec = {
                        val dur = if (reducedMotion) Tab5aMotion.ReducedMotionFadeMs else Tab5aMotion.SearchMorphDurationMs
                        fadeIn(tween(dur, easing = Tab5aMotion.DecelerateEasing)) togetherWith
                            fadeOut(tween((dur * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing))
                    },
                    label = "CommunityModeContent"
                ) { searching ->
                    if (!searching) {
                        AnimatedContent(
                            targetState = uiState.selectedTab,
                            transitionSpec = {
                                val dur = if (reducedMotion) 0 else Tab5aMotion.TabSwitchDurationMs
                                val forward = targetState.ordinal > initialState.ordinal
                                val enterSlide = slideInHorizontally(tween(dur, easing = Tab5aMotion.DecelerateEasing)) { w ->
                                    if (reducedMotion) 0 else if (forward) w / 12 else -w / 12
                                }
                                val exitSlide = slideOutHorizontally(tween((dur * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)) { w ->
                                    if (reducedMotion) 0 else if (forward) -w / 12 else w / 12
                                }
                                (fadeIn(tween(dur, easing = Tab5aMotion.DecelerateEasing)) + enterSlide) togetherWith
                                    (fadeOut(tween((dur * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)) + exitSlide)
                            },
                            label = "CommunityBrowseTabContent"
                        ) { tab ->
                            val activeListState = if (tab == uiState.selectedTab) browseListState else rememberLazyListState()
                            when {
                                uiState.isLoading && uiState.posts.isEmpty() -> {
                                    LazyColumn(
                                        contentPadding = PaddingValues(
                                            start = Tab5aTokens.ScreenHorizontalPadding,
                                            end = Tab5aTokens.ScreenHorizontalPadding,
                                            top = 8.dp,
                                            bottom = Tab5aTokens.FabBottomClearance
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
                                    ) {
                                        items(3) { CommunityPostSkeleton() }
                                    }
                                }
                                uiState.feedLoadError != null && uiState.posts.isEmpty() -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Tab5aErrorStateCard(
                                            title = "Couldn't load community feed",
                                            message = uiState.feedLoadError!!,
                                            onRetry = viewModel::refresh
                                        )
                                    }
                                }
                                !uiState.isLoading && uiState.posts.isEmpty() -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Tab5aEmptyStateCard(
                                            iconRes = R.drawable.ic_community_groups,
                                            title = if (tab == FeedTab.FOLLOWING) {
                                                "No posts from people you follow yet"
                                            } else {
                                                "No posts yet"
                                            },
                                            subtitle = if (tab == FeedTab.FOLLOWING) {
                                                "Follow chefs, home kitchens, and food lovers to see their posts here."
                                            } else {
                                                "Be the first to share a recipe or kitchen hack!"
                                            },
                                            actionLabel = if (tab == FeedTab.FOLLOWING) "Find users & kitchens" else null,
                                            onAction = if (tab == FeedTab.FOLLOWING) {
                                                { isSearchExpanded = true }
                                            } else null
                                        )
                                    }
                                }
                                else -> {
                                    LazyColumn(
                                        state = activeListState,
                                        contentPadding = PaddingValues(
                                            start = Tab5aTokens.ScreenHorizontalPadding,
                                            end = Tab5aTokens.ScreenHorizontalPadding,
                                            top = 8.dp,
                                            bottom = Tab5aTokens.FabBottomClearance
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
                                    ) {
                                        items(uiState.posts, key = { it.stableKey }) { post ->
                                            val isOwnPost = currentUserId != null && post.author.id == currentUserId
                                            PostCard(
                                                post = post,
                                                followStatus = uiState.followStatusByAuthorId[post.author.id],
                                                isOwnPost = isOwnPost,
                                                isFollowPending = post.author.id in uiState.pendingFollowAuthorIds,
                                                isLikePending = post.id in uiState.pendingLikePostIds,
                                                isBookmarkPending = post.id in uiState.pendingBookmarkPostIds,
                                                onPostClick = { onOpenPost(post.id, false) },
                                                onAuthorClick = onOpenUserProfile,
                                                onAvatarClick = onOpenAvatar,
                                                onKitchenClick = onOpenKitchen,
                                                onQuotedPostClick = { quotedId -> onOpenPost(quotedId, false) },
                                                onRepostedByClick = onOpenUserProfile,
                                                onEditClick = if (isOwnPost) ({ onEditPost(post) }) else null,
                                                onDeleteClick = if (isOwnPost) ({ onDeletePost(post.id) }) else null,
                                                onFollowClick = {
                                                    viewModel.toggleFollow(
                                                        authorId = post.author.id,
                                                        currentUserId = currentUserId,
                                                        isPrivateHint = post.author.isPrivate,
                                                        onStatusChanged = onFollowStatusChanged
                                                    )
                                                },
                                                onLikeClick = { viewModel.toggleLike(post.id) },
                                                onCommentClick = { onOpenPost(post.id, true) },
                                                onShareClick = { onOpenShareSheet(post.toShareTarget()) },
                                                onBookmarkClick = { viewModel.toggleBookmark(post.id) }
                                            )
                                        }

                                        if (uiState.isLoadingMore) {
                                            item(key = "feed_loading_more") {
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
                    } else {
                        AnimatedContent(
                            targetState = uiState.searchTab,
                            transitionSpec = {
                                val dur = if (reducedMotion) 0 else Tab5aMotion.TabSwitchDurationMs
                                val forward = targetState.ordinal > initialState.ordinal
                                val enterSlide = slideInHorizontally(tween(dur, easing = Tab5aMotion.DecelerateEasing)) { w ->
                                    if (reducedMotion) 0 else if (forward) w / 12 else -w / 12
                                }
                                val exitSlide = slideOutHorizontally(tween((dur * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)) { w ->
                                    if (reducedMotion) 0 else if (forward) -w / 12 else w / 12
                                }
                                (fadeIn(tween(dur, easing = Tab5aMotion.DecelerateEasing)) + enterSlide) togetherWith
                                    (fadeOut(tween((dur * 0.6f).toInt(), easing = Tab5aMotion.DecelerateEasing)) + exitSlide)
                            },
                            label = "CommunitySearchTabContent"
                        ) { searchTab ->
                            val activeSearchState = if (searchTab == uiState.searchTab) searchListState else rememberLazyListState()
                            val hasQuery = uiState.searchQuery.isNotBlank()
                            val isEmptyResults = when (searchTab) {
                                CommunitySearchTab.USERS -> uiState.userResults.isEmpty()
                                CommunitySearchTab.KITCHENS -> uiState.kitchenResults.isEmpty()
                            }
                            when {
                                !hasQuery -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 28.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Tab5aEmptyStateCard(
                                            iconRes = if (searchTab == CommunitySearchTab.KITCHENS) {
                                                R.drawable.ic_storefront
                                            } else {
                                                R.drawable.ic_community_groups
                                            },
                                            title = if (searchTab == CommunitySearchTab.KITCHENS) {
                                                "Search home kitchens"
                                            } else {
                                                "Search Tab5a users"
                                            },
                                            subtitle = if (searchTab == CommunitySearchTab.KITCHENS) {
                                                "Type a kitchen name or neighborhood to discover and follow kitchens."
                                            } else {
                                                "Type a name or @handle to find chefs and food lovers."
                                            }
                                        )
                                    }
                                }
                                uiState.isSearching && isEmptyResults -> {
                                    LazyColumn(
                                        contentPadding = PaddingValues(
                                            horizontal = Tab5aTokens.ScreenHorizontalPadding,
                                            vertical = 12.dp
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(4) { SearchRowSkeleton() }
                                    }
                                }
                                uiState.searchError != null && isEmptyResults -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Tab5aErrorStateCard(
                                            title = "Search failed",
                                            message = uiState.searchError!!,
                                            onRetry = viewModel::retrySearch
                                        )
                                    }
                                }
                                !uiState.isSearching && isEmptyResults -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Tab5aEmptyStateCard(
                                            iconRes = if (searchTab == CommunitySearchTab.KITCHENS) {
                                                R.drawable.ic_storefront
                                            } else {
                                                R.drawable.ic_community_groups
                                            },
                                            title = if (searchTab == CommunitySearchTab.KITCHENS) {
                                                "No matching kitchens"
                                            } else {
                                                "No matching users"
                                            },
                                            subtitle = "Try another spelling or keyword.",
                                            actionLabel = "Clear search",
                                            onAction = viewModel::clearSearch
                                        )
                                    }
                                }
                                else -> {
                                    LazyColumn(
                                        state = activeSearchState,
                                        contentPadding = PaddingValues(
                                            start = Tab5aTokens.ScreenHorizontalPadding,
                                            end = Tab5aTokens.ScreenHorizontalPadding,
                                            top = 12.dp,
                                            bottom = Tab5aTokens.BottomNavClearance
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (searchTab == CommunitySearchTab.USERS) {
                                            items(uiState.userResults, key = { "u_${it.id}" }) { user ->
                                                val status = uiState.followStatusByAuthorId[user.id]
                                                UserSearchResultRow(
                                                    user = user,
                                                    followStatus = status,
                                                    isPending = user.id in uiState.pendingFollowAuthorIds,
                                                    onProfileClick = { onOpenUserProfile(user.id) },
                                                    onAvatarClick = { onOpenAvatar(user.name, user.profileImageUrl, user.id) },
                                                    onKitchenClick = onOpenKitchen,
                                                    onFollowClick = {
                                                        viewModel.toggleFollow(
                                                            authorId = user.id,
                                                            currentUserId = currentUserId,
                                                            isPrivateHint = user.isPrivate,
                                                            onStatusChanged = onFollowStatusChanged
                                                        )
                                                    }
                                                )
                                            }
                                        } else {
                                            items(uiState.kitchenResults, key = { "k_${it.id}" }) { kitchen ->
                                                val status = uiState.followStatusByAuthorId[kitchen.ownerUserId]
                                                KitchenSearchResultRow(
                                                    kitchen = kitchen,
                                                    followStatus = status,
                                                    isPending = kitchen.ownerUserId in uiState.pendingFollowAuthorIds,
                                                    onKitchenClick = { onOpenKitchen(kitchen.id) },
                                                    onFollowClick = {
                                                        viewModel.toggleFollow(
                                                            authorId = kitchen.ownerUserId,
                                                            currentUserId = currentUserId,
                                                            isPrivateHint = false,
                                                            onStatusChanged = onFollowStatusChanged
                                                        )
                                                    }
                                                )
                                            }
                                        }

                                        if (uiState.isLoadingMoreSearch) {
                                            item(key = "search_loading_more") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(16.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    CircularProgressIndicator(
                                                        color = HarissaRed,
                                                        modifier = Modifier.size(26.dp)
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
            }
        }
    }
}

@Composable
private fun CommunityDualModeHeader(
    browseTab: FeedTab,
    searchTab: CommunitySearchTab,
    searchQuery: String,
    isSearchExpanded: Boolean,
    searchProgress: Float,
    reducedMotion: Boolean,
    showTitleRow: Boolean,
    onExpandSearch: () -> Unit,
    onCollapseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onBrowseTabSelected: (FeedTab) -> Unit,
    onSearchTabSelected: (CommunitySearchTab) -> Unit
) {
    val density = LocalDensity.current
    val titleShiftPx = with(density) { 14.dp.toPx() }
    val isMorphing = searchProgress > 0.01f && searchProgress < 0.99f

    Tab5aTopBar(showBottomDivider = true) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showTitleRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Anchored logo — never jumps or moves during search expand/collapse
                    AnimatedTab5aLogo(
                        size = 34.dp,
                        isAnimating = false,
                        showCardFrame = false
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        val fullWidth = maxWidth
                        val titleAlpha = (1f - searchProgress * 1.45f).coerceIn(0f, 1f)
                        val searchAlpha = ((searchProgress - 0.1f) / 0.9f).coerceIn(0f, 1f)

                        if (titleAlpha > 0f) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = titleAlpha
                                        translationX = if (reducedMotion) 0f else -searchProgress * titleShiftPx
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Food Community",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Tab5aTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                IconButton(
                                    onClick = onExpandSearch,
                                    enabled = !isSearchExpanded,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Tab5aFieldBackground)
                                        .semantics {
                                            contentDescription = "Open search"
                                            stateDescription = "Collapsed"
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = Tab5aTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        if (searchProgress > 0.01f) {
                            val focusRequester = remember { FocusRequester() }
                            LaunchedEffect(isSearchExpanded) {
                                if (isSearchExpanded) {
                                    try {
                                        focusRequester.requestFocus()
                                    } catch (_: Exception) {
                                    }
                                }
                            }
                            val clippedWidth = (fullWidth * searchProgress).coerceAtLeast(1.dp)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(if (reducedMotion) fullWidth else clippedWidth)
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .graphicsLayer { alpha = searchAlpha },
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Row(
                                    modifier = Modifier
                                        .requiredWidth(fullWidth)
                                        .fillMaxHeight(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Tab5aSearchField(
                                        value = searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        placeholder = if (searchTab == CommunitySearchTab.KITCHENS) {
                                            "Search kitchens..."
                                        } else {
                                            "Search users..."
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .focusRequester(focusRequester)
                                            .onPreviewKeyEvent { event ->
                                                if (event.type == KeyEventType.KeyUp && event.key == Key.Escape) {
                                                    onCollapseSearch()
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                    )
                                    IconButton(
                                        onClick = onCollapseSearch,
                                        enabled = isSearchExpanded,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Tab5aFieldBackground)
                                            .semantics {
                                                contentDescription = "Close search"
                                                stateDescription = "Expanded"
                                            }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = null,
                                            tint = Tab5aTextPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Tab5aSegmentedControl(
                labels = FeedTab.entries.map { it.label },
                secondaryLabels = CommunitySearchTab.entries.map { it.label },
                morphProgress = searchProgress,
                selectedIndex = if (isSearchExpanded) searchTab.ordinal else browseTab.ordinal,
                indicatorDurationMs = if (
                    isMorphing ||
                    (isSearchExpanded && searchProgress < 0.99f) ||
                    (!isSearchExpanded && searchProgress > 0.01f)
                ) {
                    Tab5aMotion.SearchMorphDurationMs
                } else {
                    Tab5aMotion.TabSwitchDurationMs
                },
                onSelect = { index ->
                    if (isSearchExpanded) {
                        onSearchTabSelected(CommunitySearchTab.entries[index])
                    } else {
                        onBrowseTabSelected(FeedTab.entries[index])
                    }
                }
            )
        }
    }
}

@Composable
private fun UserSearchResultRow(
    user: CommunityUserSearchItemDto,
    followStatus: String?,
    isPending: Boolean,
    onProfileClick: () -> Unit,
    onAvatarClick: () -> Unit,
    onKitchenClick: (Long) -> Unit,
    onFollowClick: () -> Unit
) {
    val avatarUrl = remember(user.profileImageUrl) { MediaUrlResolver.resolve(user.profileImageUrl) }
    val kitchen = user.ownedKitchen?.takeIf { it.name.isNotBlank() }

    Tab5aCard(
        contentPadding = PaddingValues(12.dp),
        onClick = onProfileClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(SteamCream)
                    .clickable(onClick = onAvatarClick),
                contentAlignment = Alignment.Center
            ) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = user.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = user.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = PotBrown
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = user.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (user.isVerified) {
                        Icon(
                            painter = painterResource(R.drawable.ic_verified),
                            contentDescription = "Verified",
                            tint = HarissaRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (!user.handle.isNullOrBlank()) {
                    Text(
                        text = "@${user.handle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (kitchen != null) {
                    val kid = kitchen.id
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = if (kid != null) Modifier.clickable { onKitchenClick(kid) } else Modifier
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_storefront),
                            contentDescription = null,
                            tint = PomegranateRuby,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = kitchen.name,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PomegranateRuby,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!user.bio.isNullOrBlank()) {
                    Text(
                        text = user.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!user.isMe) {
                CompactFollowPill(
                    followStatus = followStatus,
                    isPrivate = user.isPrivate,
                    isPending = isPending,
                    onClick = onFollowClick
                )
            }
        }
    }
}

@Composable
private fun KitchenSearchResultRow(
    kitchen: CommunityKitchenSearchItemDto,
    followStatus: String?,
    isPending: Boolean,
    onKitchenClick: () -> Unit,
    onFollowClick: () -> Unit
) {
    val imageUrl = remember(kitchen.imageUrl) { MediaUrlResolver.resolve(kitchen.imageUrl) }

    Tab5aCard(
        contentPadding = PaddingValues(12.dp),
        onClick = onKitchenClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SteamCream),
                contentAlignment = Alignment.Center
            ) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = kitchen.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_storefront),
                        contentDescription = null,
                        tint = HarissaRed,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = kitchen.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (kitchen.isVerified) {
                        Icon(
                            painter = painterResource(R.drawable.ic_verified),
                            contentDescription = "Verified",
                            tint = HarissaRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (kitchen.neighborhoodArea.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Tab5aTextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = kitchen.neighborhoodArea,
                                style = MaterialTheme.typography.bodySmall,
                                color = Tab5aTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = SaffronGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", kitchen.rating),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Tab5aTextPrimary
                        )
                    }
                }
            }

            if (!kitchen.isOwnKitchen) {
                CompactFollowPill(
                    followStatus = followStatus,
                    isPrivate = false,
                    isPending = isPending,
                    onClick = onFollowClick
                )
            }
        }
    }
}

@Composable
private fun CompactFollowPill(
    followStatus: String?,
    isPrivate: Boolean,
    isPending: Boolean,
    onClick: () -> Unit
) {
    val (label, bg, fg) = when {
        followStatus == "ACCEPTED" -> Triple("Following", Tab5aFieldBackground, Tab5aTextPrimary)
        followStatus == "PENDING" -> Triple("Requested", Tab5aFieldBackground, Tab5aTextSecondary)
        isPrivate -> Triple("Request", Tab5aFieldBackground, Tab5aTextPrimary)
        else -> Triple("Follow", HarissaRed, TahiniIvory)
    }
    TextButton(
        onClick = onClick,
        enabled = !isPending,
        shape = CircleShape,
        colors = ButtonDefaults.textButtonColors(containerColor = bg, contentColor = fg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = Modifier.heightIn(min = 38.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CommunityPostSkeleton() {
    Tab5aCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.size(40.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tab5aSkeletonBox(modifier = Modifier.width(120.dp).height(14.dp))
                Tab5aSkeletonBox(modifier = Modifier.width(76.dp).height(11.dp))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth().height(14.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.7f).height(14.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Tab5aSkeletonBox(
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(160.dp)
        )
    }
}

@Composable
private fun SearchRowSkeleton() {
    Tab5aCard(contentPadding = PaddingValues(12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.size(46.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tab5aSkeletonBox(modifier = Modifier.width(130.dp).height(14.dp))
                Tab5aSkeletonBox(modifier = Modifier.width(90.dp).height(11.dp))
            }
            Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.width(72.dp).height(34.dp))
        }
    }
}

@Composable
private fun TopicsStrip(
    selectedTopic: FeedTopic?,
    onTopicClick: (FeedTopic) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = Tab5aTokens.ScreenHorizontalPadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(FeedTopic.entries) { topic ->
            Tab5aFilterPill(
                label = topic.label,
                selected = topic == selectedTopic,
                onClick = { onTopicClick(topic) },
                leadingContent = { Text(text = topic.emoji, fontSize = 13.sp) }
            )
        }
    }
}
