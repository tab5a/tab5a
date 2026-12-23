package com.tab5a.mobile.feature.profile.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.PublicProfileDto
import com.tab5a.mobile.feature.profile.FollowListTab
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.feature.profile.PublicProfileViewModel
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicProfileScreen(
    userId: Long,
    viewModel: PublicProfileViewModel,
    onIsMeDetected: () -> Unit,
    onOpenFollowList: (PublicProfileDto, FollowListTab) -> Unit,
    onOpenKitchenDetails: (Long) -> Unit,
    onNavigateBack: (hasMutated: Boolean) -> Unit,
    onOpenPost: (postId: Long, focusComposer: Boolean) -> Unit = { _, _ -> },
    onOpenUserProfile: (Long) -> Unit = {},
    onLikePost: (CommunityPostDto) -> Unit = {},
    onBookmarkPost: (CommunityPostDto) -> Unit = {},
    onSharePost: (CommunityPostDto) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showAvatarViewer by remember { mutableStateOf(false) }

    BackHandler { onNavigateBack(uiState.hasMutated) }

    LaunchedEffect(userId) {
        viewModel.loadIfNeeded(userId)
    }

    LaunchedEffect(uiState.profile?.isMe) {
        if (uiState.profile?.isMe == true) {
            onIsMeDetected()
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        uiState.actionMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearActionMessage()
        }
    }

    val showComingSoon: (String) -> Unit = { feature ->
        Toast.makeText(context, "$feature is coming soon.", Toast.LENGTH_SHORT).show()
    }

    val profile = uiState.profile

    Scaffold(
        containerColor = Tab5aBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Tab5aSurface),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(onClick = { onNavigateBack(uiState.hasMutated) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = profile?.name?.ifBlank { "Profile" } ?: "Profile",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            profile?.handle?.takeIf { it.isNotBlank() }?.let { handle ->
                                Text(
                                    text = "@$handle",
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        if (profile != null) {
                            IconButton(
                                onClick = {
                                    context.startActivity(ProfileFormatters.buildShareProfileIntent(profile))
                                }
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_share),
                                    contentDescription = "Share profile",
                                    tint = Tab5aTextPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                )
                HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f))
            }
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.load(userId, isRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading && profile == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = PomegranateRuby)
                    }
                }

                uiState.error != null && profile == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PostsInlineError(
                            message = uiState.error ?: "Couldn't load this profile.",
                            onRetry = { viewModel.load(userId, isRefresh = false) }
                        )
                    }
                }

                profile != null -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "public_identity") {
                            ProfileIdentityCard(
                                displayName = profile.name.ifBlank { "tab5a member" },
                                handle = profile.handle,
                                role = profile.role,
                                bio = profile.bio,
                                location = profile.location,
                                profileImageUrl = profile.profileImageUrl,
                                isVerified = profile.isVerified,
                                postsCount = profile.postsCount,
                                followersCount = profile.followersCount,
                                followingCount = profile.followingCount,
                                ownedKitchen = profile.ownedKitchen,
                                showAddPhotoBadge = false,
                                followsYouBadge = profile.followsMe,
                                onAvatarClick = { showAvatarViewer = true },
                                onOwnKitchenClick = {
                                    profile.ownedKitchen?.id?.let(onOpenKitchenDetails)
                                },
                                onFollowersClick = { onOpenFollowList(profile, FollowListTab.FOLLOWERS) },
                                onFollowingClick = { onOpenFollowList(profile, FollowListTab.FOLLOWING) }
                            ) {
                                val status = profile.followStatusByMe
                                val (bg, fg, border, label) = when (status) {
                                    "ACCEPTED" -> Quad(Tab5aFieldBackground, Tab5aTextPrimary, Tab5aBorder, "Following")
                                    "PENDING" -> Quad(Tab5aFieldBackground, Tab5aTextSecondary, Tab5aBorder, "Requested")
                                    else -> Quad(PomegranateRuby, Tab5aSurface, null, if (profile.followsMe) "Follow back" else "Follow")
                                }
                                Surface(
                                    color = bg,
                                    shape = CircleShape,
                                    border = border?.let { BorderStroke(1.dp, it) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !uiState.isUpdatingFollow, onClick = viewModel::toggleFollow)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = fg
                                        )
                                    }
                                }

                                Surface(
                                    color = RosewaterWash,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            context.startActivity(ProfileFormatters.buildShareProfileIntent(profile))
                                        }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 18.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_share),
                                            contentDescription = null,
                                            tint = PomegranateRuby,
                                            modifier = Modifier.size(17.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Share",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PomegranateRuby
                                        )
                                    }
                                }
                            }
                        }

                        if (!profile.canViewContent || uiState.isPrivateLocked) {
                            item(key = "private_lock") {
                                PrivateAccountLockCard(
                                    title = "This account is private",
                                    subtitle = "Follow ${profile.name.ifBlank { "this user" }} to see their posts, followers, and following."
                                )
                            }
                        } else {
                            item(key = "posts_header") {
                                Text(
                                    text = "Posts",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }

                            when {
                                uiState.isLoadingPosts && uiState.posts.isEmpty() -> {
                                    repeat(2) { idx ->
                                        item(key = "pub_post_skel_$idx") { PostCardSkeleton() }
                                    }
                                }

                                uiState.postsError != null && uiState.posts.isEmpty() -> {
                                    item(key = "pub_post_err") {
                                        PostsInlineError(
                                            message = uiState.postsError ?: "Couldn't load posts.",
                                            onRetry = viewModel::retryPosts
                                        )
                                    }
                                }

                                uiState.posts.isEmpty() -> {
                                    item(key = "pub_post_empty") {
                                        ProfileEmptyCard(
                                            iconRes = R.drawable.ic_photo_library,
                                            title = "No posts yet",
                                            subtitle = "When ${profile.name.ifBlank { "they" }} share recipes or stories, they'll appear here."
                                        )
                                    }
                                }

                                else -> {
                                    itemsIndexed(
                                        items = uiState.posts,
                                        key = { _, post -> "pub_${post.stableKey}" }
                                    ) { index, post ->
                                        if (index >= uiState.posts.lastIndex - 1 &&
                                            uiState.postsHasNext &&
                                            !uiState.isLoadingMorePosts &&
                                            uiState.postsError == null
                                        ) {
                                            LaunchedEffect(uiState.posts.size) {
                                                viewModel.loadMorePosts()
                                            }
                                        }
                                        ProfilePostCard(
                                            post = post,
                                            showAuthorHeader = false,
                                            onLikeClick = { onLikePost(post) },
                                            onCommentClick = { onOpenPost(post.id, true) },
                                            onBookmarkClick = { onBookmarkPost(post) },
                                            onShareClick = { onSharePost(post) },
                                            onPostClick = { onOpenPost(post.id, false) },
                                            onAuthorClick = { authorId ->
                                                if (authorId != userId) onOpenUserProfile(authorId)
                                            },
                                            onQuotedPostClick = { quotedId -> onOpenPost(quotedId, false) },
                                            onRepostedByClick = { reposterId ->
                                                if (reposterId != userId) onOpenUserProfile(reposterId)
                                            },
                                            onKitchenClick = onOpenKitchenDetails
                                        )
                                    }
                                    if (uiState.isLoadingMorePosts) {
                                        item(key = "pub_loading_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    color = PomegranateRuby,
                                                    modifier = Modifier.size(24.dp),
                                                    strokeWidth = 2.5.dp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "public_footer") {
                            ProfileBrandFooter()
                        }
                    }
                }
            }
        }
    }

    if (showAvatarViewer && profile != null) {
        AvatarViewerDialog(
            displayName = profile.name.ifBlank { "tab5a member" },
            imageUrl = profile.profileImageUrl,
            pendingAvatar = null,
            isOwnProfile = false,
            isUploading = false,
            onDismiss = { showAvatarViewer = false },
            onChangePhotoClick = {},
            onConfirmPending = {},
            onCancelPending = {},
            onRemovePhotoClick = {}
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
