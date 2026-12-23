package com.tab5a.mobile.feature.profile.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.core.network.OwnedKitchenSummaryDto
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.feature.onboarding.VendorOnboardingUiState
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.onboarding.ui.VendorDecisionBanner
import com.tab5a.mobile.feature.profile.FollowListTab
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.feature.profile.ProfileSegment
import com.tab5a.mobile.feature.profile.ProfileUiState
import com.tab5a.mobile.feature.profile.ProfileViewModel
import com.tab5a.mobile.feature.profile.VendorEarningsViewModel
import com.tab5a.mobile.ui.components.Tab5aFilterPill
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.ui.theme.ToastedPistachio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profileViewModel: ProfileViewModel,
    isVendor: Boolean,
    fallbackName: String,
    authWarningMessage: String?,
    onboardingViewModel: VendorOnboardingViewModel?,
    showSettingsSheet: Boolean,
    onOpenSettingsSheet: () -> Unit = {},
    onDismissSettingsSheet: () -> Unit,
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onOpenOwnKitchen: () -> Unit,
    onOpenKitchenSettings: () -> Unit,
    onOpenKitchenDetails: (Long) -> Unit,
    onLogout: () -> Unit,
    onEditProfileClick: () -> Unit = {},
    onOpenFollowList: (FollowListTab) -> Unit = {},
    onNewPostClick: () -> Unit = {},
    onOpenPersonalOrders: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onOpenPost: (postId: Long, focusComposer: Boolean) -> Unit = { _, _ -> },
    onOpenUserProfile: (Long) -> Unit = {},
    onLikePost: (CommunityPostDto) -> Unit = {},
    onBookmarkPost: (CommunityPostDto) -> Unit = {},
    onSharePost: (CommunityPostDto) -> Unit = {},
    onEditPost: (CommunityPostDto) -> Unit = {},
    onDeletePost: (CommunityPostDto) -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by profileViewModel.uiState.collectAsState()
    val onboardingState = onboardingViewModel?.uiState?.collectAsState()?.value
        ?: VendorOnboardingUiState()
    var showAvatarDialog by remember { mutableStateOf(false) }
    var pendingAvatar by remember { mutableStateOf<PickedAvatarData?>(null) }
    var showEarningsSheet by remember { mutableStateOf(false) }
    val earningsViewModel = remember { VendorEarningsViewModel() }

    val launchAvatarPicker = rememberGalleryAvatarPicker(
        onPicked = { picked ->
            pendingAvatar = picked
            showAvatarDialog = true
        },
        onError = { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    )

    LaunchedEffect(Unit) {
        profileViewModel.loadIfNeeded()
    }

    LaunchedEffect(isVendor) {
        if (!isVendor) {
            onboardingViewModel?.loadLatestApplication(silent = true)
        }
    }

    LaunchedEffect(uiState.privacyError) {
        uiState.privacyError?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            profileViewModel.clearPrivacyError()
        }
    }

    val showComingSoon: (String) -> Unit = { feature ->
        Toast.makeText(context, "$feature is coming soon.", Toast.LENGTH_SHORT).show()
    }

    val latestApp = if (!isVendor) onboardingState.latestApplication else null
    val decisionBannerApp = latestApp?.takeIf { app ->
        onboardingState.dismissedBannerAppId != app.applicationId &&
            (app.status.equals(VendorApplicationStatuses.APPROVED, ignoreCase = true) ||
                app.status.equals(VendorApplicationStatuses.REJECTED, ignoreCase = true))
    }
    val pendingApp = latestApp?.takeIf {
        it.status.equals(VendorApplicationStatuses.PENDING, ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { profileViewModel.loadProfileAndActiveSegment(isRefresh = true) },
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                uiState.isLoadingProfile && uiState.profile == null -> {
                    ProfileLoadingSkeleton()
                }

                uiState.profileError != null && uiState.profile == null -> {
                    ProfileErrorState(
                        message = uiState.profileError ?: "Couldn't load your profile.",
                        onRetry = { profileViewModel.loadProfileAndActiveSegment(isRefresh = false) }
                    )
                }

                else -> {
                    val profile = uiState.profile
                    val activePosts = when (uiState.selectedSegment) {
                        ProfileSegment.MY_POSTS -> uiState.myPosts
                        ProfileSegment.SAVED_POSTS -> uiState.savedPosts
                        ProfileSegment.SAVED_KITCHENS -> emptyList()
                    }
                    val isLoadingPosts = when (uiState.selectedSegment) {
                        ProfileSegment.MY_POSTS -> uiState.isLoadingMyPosts
                        ProfileSegment.SAVED_POSTS -> uiState.isLoadingSavedPosts
                        ProfileSegment.SAVED_KITCHENS -> false
                    }
                    val isLoadingMore = when (uiState.selectedSegment) {
                        ProfileSegment.MY_POSTS -> uiState.isLoadingMoreMyPosts
                        ProfileSegment.SAVED_POSTS -> uiState.isLoadingMoreSavedPosts
                        ProfileSegment.SAVED_KITCHENS -> false
                    }
                    val hasNext = when (uiState.selectedSegment) {
                        ProfileSegment.MY_POSTS -> uiState.myPostsHasNext
                        ProfileSegment.SAVED_POSTS -> uiState.savedPostsHasNext
                        ProfileSegment.SAVED_KITCHENS -> false
                    }
                    val postsError = when (uiState.selectedSegment) {
                        ProfileSegment.MY_POSTS -> uiState.myPostsError
                        ProfileSegment.SAVED_POSTS -> uiState.savedPostsError
                        ProfileSegment.SAVED_KITCHENS -> null
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = Tab5aTokens.ScreenHorizontalPadding,
                            end = Tab5aTokens.ScreenHorizontalPadding,
                            top = 12.dp,
                            bottom = Tab5aTokens.FabBottomClearance
                        ),
                        verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
                    ) {
                        if (!authWarningMessage.isNullOrBlank()) {
                            item(key = "auth_warning") {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = SteamCream),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = authWarningMessage,
                                        color = PotBrown,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }

                        if (decisionBannerApp != null) {
                            item(key = "vendor_decision_banner") {
                                VendorDecisionBanner(
                                    application = decisionBannerApp,
                                    onEnterVendorMode = onEnterVendorMode,
                                    onReapplyClick = {
                                        onboardingViewModel?.startReapply()
                                        onBecomeVendorClick()
                                    },
                                    onDismiss = {
                                        onboardingViewModel?.dismissDecisionBanner(decisionBannerApp.applicationId)
                                    }
                                )
                            }
                        }

                        if (pendingApp != null) {
                            item(key = "pending_vendor_app") {
                                Surface(
                                    color = TahiniIvory,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, PotBrown.copy(alpha = 0.12f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onBecomeVendorClick)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_storefront),
                                            contentDescription = null,
                                            tint = PotBrown,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Application pending: ${pendingApp.kitchenName}",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PotBrown,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = "Track application",
                                            tint = PotBrown,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        val effectiveIsVendor = isVendor || profile?.role.equals("VENDOR", ignoreCase = true)

                        item(key = "profile_subheader") {
                            ProfileSubHeaderRow(
                                isVendor = effectiveIsVendor,
                                hasOwnedKitchen = profile?.ownedKitchen != null,
                                canShare = profile != null,
                                onShareClick = {
                                    profile?.let {
                                        context.startActivity(ProfileFormatters.buildShareProfileIntent(it))
                                    }
                                },
                                onSettingsClick = onOpenSettingsSheet
                            )
                        }

                        if (profile != null) {
                            val displayName = profile.name.ifBlank { fallbackName.ifBlank { "Tab5a Foodie" } }
                            item(key = "profile_identity_card") {
                                ProfileIdentityCard(
                                    displayName = displayName,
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
                                    showAddPhotoBadge = profile.profileImageUrl.isNullOrBlank(),
                                    onAvatarClick = {
                                        if (profile.profileImageUrl.isNullOrBlank()) {
                                            launchAvatarPicker()
                                        } else {
                                            showAvatarDialog = true
                                        }
                                    },
                                    onOwnKitchenClick = onOpenOwnKitchen,
                                    onFollowersClick = { onOpenFollowList(FollowListTab.FOLLOWERS) },
                                    onFollowingClick = { onOpenFollowList(FollowListTab.FOLLOWING) }
                                ) {
                                    Surface(
                                        color = Tab5aFieldBackground,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clip(CircleShape)
                                            .clickable(onClick = onEditProfileClick)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                tint = Tab5aTextPrimary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Edit Profile",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Tab5aTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    ProfileSecondaryCta(
                                        isVendor = effectiveIsVendor,
                                        applicationStatus = latestApp?.status,
                                        onEarnWithUsClick = onBecomeVendorClick,
                                        onReapplyClick = {
                                            onboardingViewModel?.startReapply()
                                            onBecomeVendorClick()
                                        },
                                        onMyEarningsClick = { showEarningsSheet = true }
                                    )
                                }
                            }
                        }

                        item(key = "segment_switcher") {
                            ProfileSegmentSwitcher(
                                uiState = uiState,
                                onSelectSegment = profileViewModel::selectSegment
                            )
                        }

                        item(key = "section_title") {
                            val title = when (uiState.selectedSegment) {
                                ProfileSegment.MY_POSTS -> "Culinary Stories & Recipes"
                                ProfileSegment.SAVED_POSTS -> "Saved Posts"
                                ProfileSegment.SAVED_KITCHENS -> "Saved Kitchens"
                            }
                            Text(
                                text = title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        when {
                            uiState.selectedSegment == ProfileSegment.SAVED_KITCHENS -> {
                                item(key = "saved_kitchens_coming_soon") {
                                    ProfileEmptyCard(
                                        iconRes = R.drawable.ic_storefront,
                                        title = "Saved kitchens coming soon",
                                        subtitle = "Bookmark your favorite home kitchens here once saved kitchens launch."
                                    )
                                }
                            }

                            isLoadingPosts && activePosts.isEmpty() -> {
                                repeat(2) { idx ->
                                    item(key = "post_skeleton_$idx") {
                                        PostCardSkeleton()
                                    }
                                }
                            }

                            postsError != null && activePosts.isEmpty() -> {
                                item(key = "posts_error") {
                                    PostsInlineError(
                                        message = postsError,
                                        onRetry = profileViewModel::retryPosts
                                    )
                                }
                            }

                            activePosts.isEmpty() -> {
                                item(key = "posts_empty") {
                                    if (uiState.selectedSegment == ProfileSegment.MY_POSTS) {
                                        ProfileEmptyCard(
                                            iconRes = R.drawable.ic_photo_library,
                                            title = "No posts yet",
                                            subtitle = "Share your favorite homemade recipes, reviews, and kitchen stories with Tab5a."
                                        )
                                    } else {
                                        ProfileEmptyCard(
                                            iconRes = R.drawable.ic_bookmark_border,
                                            title = "No saved posts yet",
                                            subtitle = "Bookmark community recipes and stories to revisit them anytime."
                                        )
                                    }
                                }
                            }

                            else -> {
                                itemsIndexed(
                                    items = activePosts,
                                    key = { _, post -> "${uiState.selectedSegment.name}_${post.stableKey}" }
                                ) { index, post ->
                                    if (index >= activePosts.lastIndex - 1 && hasNext && !isLoadingMore && postsError == null) {
                                        LaunchedEffect(uiState.selectedSegment, activePosts.size) {
                                            profileViewModel.loadMore()
                                        }
                                    }
                                    val isOwnOriginalPost = profile?.id != null &&
                                        (post.author?.id ?: post.authorId) == profile.id &&
                                        post.repostedBy == null
                                    ProfilePostCard(
                                        post = post,
                                        showAuthorHeader = uiState.selectedSegment == ProfileSegment.SAVED_POSTS,
                                        onLikeClick = { onLikePost(post) },
                                        onCommentClick = { onOpenPost(post.id, true) },
                                        onBookmarkClick = { onBookmarkPost(post) },
                                        onShareClick = { onSharePost(post) },
                                        onPostClick = { onOpenPost(post.id, false) },
                                        onAuthorClick = { authorId ->
                                            if (profile?.id != authorId) onOpenUserProfile(authorId)
                                        },
                                        onQuotedPostClick = { quotedId -> onOpenPost(quotedId, false) },
                                        onRepostedByClick = { reposterId ->
                                            if (profile?.id != reposterId) onOpenUserProfile(reposterId)
                                        },
                                        onKitchenClick = { kitchenId ->
                                            if (profile?.ownedKitchen?.id == kitchenId) {
                                                onOpenOwnKitchen()
                                            } else {
                                                onOpenKitchenDetails(kitchenId)
                                            }
                                        },
                                        onEditClick = if (isOwnOriginalPost) ({ onEditPost(post) }) else null,
                                        onDeleteClick = if (isOwnOriginalPost) ({ onDeletePost(post) }) else null
                                    )
                                }

                                if (isLoadingMore) {
                                    item(key = "posts_loading_more") {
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
                                } else if (postsError != null) {
                                    item(key = "posts_load_more_error") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = postsError,
                                                fontSize = 12.5.sp,
                                                color = Tab5aTextSecondary
                                            )
                                            TextButton(onClick = profileViewModel::loadMore) {
                                                Text(
                                                    text = "Retry",
                                                    color = PomegranateRuby,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "profile_footnote") {
                            ProfileBrandFooter()
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNewPostClick,
            shape = CircleShape,
            containerColor = PomegranateRuby,
            contentColor = Tab5aSurface,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 6.dp,
                pressedElevation = 8.dp
            ),
            icon = {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            text = {
                Text(
                    text = "New Post",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
        )
    }

    if (showSettingsSheet) {
        ProfileSettingsSheet(
            isPrivate = uiState.profile?.isPrivate ?: false,
            isUpdatingPrivacy = uiState.isUpdatingPrivacy,
            privacyAvailable = uiState.profile != null,
            isVendor = isVendor,
            latestApplication = latestApp,
            onTogglePrivacy = profileViewModel::togglePrivacy,
            onBecomeVendorClick = onBecomeVendorClick,
            onOpenKitchenSettings = onOpenKitchenSettings,
            onOpenPersonalOrders = onOpenPersonalOrders,
            onOpenSupport = onOpenSupport,
            onLogout = onLogout,
            onDismiss = onDismissSettingsSheet
        )
    }

    if (showEarningsSheet) {
        VendorEarningsSheet(
            viewModel = earningsViewModel,
            onDismiss = { showEarningsSheet = false }
        )
    }

    val currentProfile = uiState.profile
    if (showAvatarDialog && currentProfile != null) {
        AvatarViewerDialog(
            displayName = currentProfile.name.ifBlank { fallbackName.ifBlank { "Tab5a Foodie" } },
            imageUrl = currentProfile.profileImageUrl,
            pendingAvatar = pendingAvatar,
            isOwnProfile = true,
            isUploading = uiState.isUploadingAvatar,
            onDismiss = {
                pendingAvatar = null
                showAvatarDialog = false
            },
            onChangePhotoClick = launchAvatarPicker,
            onConfirmPending = { picked ->
                profileViewModel.uploadAvatar(
                    bytes = picked.bytes,
                    fileName = picked.fileName,
                    mimeType = picked.mimeType,
                    onSuccess = {
                        pendingAvatar = null
                        showAvatarDialog = false
                    }
                )
            },
            onCancelPending = {
                pendingAvatar = null
                if (currentProfile.profileImageUrl.isNullOrBlank()) {
                    showAvatarDialog = false
                }
            },
            onRemovePhotoClick = {
                profileViewModel.removeAvatar(
                    onSuccess = {
                        pendingAvatar = null
                        showAvatarDialog = false
                    }
                )
            }
        )
    }
}

@Composable
private fun ProfileSubHeaderRow(
    isVendor: Boolean,
    hasOwnedKitchen: Boolean,
    canShare: Boolean,
    onShareClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val (badgeLabel, badgeBg, badgeFg) = when {
        hasOwnedKitchen -> Triple("Kitchen Owner", PistachioWash, ToastedPistachio)
        isVendor -> Triple("Vendor", PistachioWash, ToastedPistachio)
        else -> Triple("Customer", TahiniIvory, PotBrown)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = "My Profile",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                Text(
                    text = badgeLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = Tab5aFieldBackground,
                shape = CircleShape,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canShare, onClick = onShareClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_share),
                        contentDescription = "Share profile",
                        tint = if (canShare) Tab5aTextPrimary else Tab5aTextSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Surface(
                color = Tab5aFieldBackground,
                shape = CircleShape,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onSettingsClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Tab5aTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileSecondaryCta(
    isVendor: Boolean,
    applicationStatus: String?,
    onEarnWithUsClick: () -> Unit,
    onReapplyClick: () -> Unit,
    onMyEarningsClick: () -> Unit
) {
    val isPending = !isVendor && applicationStatus.equals(VendorApplicationStatuses.PENDING, ignoreCase = true)
    val isRejected = !isVendor && applicationStatus.equals(VendorApplicationStatuses.REJECTED, ignoreCase = true)

    val (bg, fg, iconRes, label, onClick) = when {
        isVendor -> CtaSpec(PistachioWash, ToastedPistachio, R.drawable.ic_trending_up, "My earnings", onMyEarningsClick)
        isPending -> CtaSpec(TahiniIvory, PotBrown, R.drawable.ic_schedule, "Pending", onEarnWithUsClick)
        isRejected -> CtaSpec(RosewaterWash, PomegranateRuby, R.drawable.ic_storefront, "Reapply", onReapplyClick)
        else -> CtaSpec(RosewaterWash, PomegranateRuby, R.drawable.ic_storefront, "Earn with us", onEarnWithUsClick)
    }

    Surface(
        color = bg,
        shape = CircleShape,
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

private data class CtaSpec(
    val bg: Color,
    val fg: Color,
    val iconRes: Int,
    val label: String,
    val onClick: () -> Unit
)

@Composable
internal fun ProfileBrandFooter(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 84.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "tab5a. made with ",
            fontSize = 11.5.sp,
            color = Tab5aTextSecondary.copy(alpha = 0.78f)
        )
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = "love",
            tint = PomegranateRuby,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = " for home chefs",
            fontSize = 11.5.sp,
            color = Tab5aTextSecondary.copy(alpha = 0.78f)
        )
    }
}

@Composable
internal fun ProfileIdentityCard(
    displayName: String,
    handle: String?,
    role: String,
    bio: String?,
    location: String?,
    profileImageUrl: String?,
    isVerified: Boolean,
    postsCount: Long,
    followersCount: Int,
    followingCount: Int,
    ownedKitchen: OwnedKitchenSummaryDto?,
    showAddPhotoBadge: Boolean,
    followsYouBadge: Boolean = false,
    onAvatarClick: (() -> Unit)?,
    onOwnKitchenClick: () -> Unit,
    onFollowersClick: () -> Unit,
    onFollowingClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    val cleanHandle = handle?.trim()?.takeIf { it.isNotEmpty() }
    val locationText = location?.trim()?.takeIf { it.isNotEmpty() }
    val bioText = bio?.trim()?.takeIf { it.isNotEmpty() }
    val hasVendorBadge = ownedKitchen != null || role.equals("VENDOR", ignoreCase = true)

    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = Tab5aTokens.CardElevation),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Subtle ambient decorative glow matching Stitch card corner
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 36.dp, y = (-36).dp)
                    .size(132.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                RosewaterWash.copy(alpha = 0.85f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .then(if (onAvatarClick != null) Modifier.clickable(onClick = onAvatarClick) else Modifier)
                    ) {
                        UserAvatar(
                            name = displayName,
                            imageUrl = profileImageUrl,
                            size = 80.dp,
                            ringPadding = 3.dp,
                            showVendorBadge = hasVendorBadge
                        )
                        if (showAddPhotoBadge) {
                            Box(
                                modifier = Modifier
                                    .align(if (hasVendorBadge) Alignment.BottomStart else Alignment.BottomEnd)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(PomegranateRuby)
                                    .border(2.dp, Tab5aSurface, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_camera_alt),
                                    contentDescription = "Add profile photo",
                                    tint = Tab5aSurface,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = displayName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isVerified) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_verified),
                                    contentDescription = "Verified",
                                    tint = ToastedPistachio,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (cleanHandle != null || followsYouBadge) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (cleanHandle != null) {
                                    Text(
                                        text = "@$cleanHandle",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PomegranateRuby,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (followsYouBadge) {
                                    Surface(
                                        color = Tab5aFieldBackground,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "Follows you",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Tab5aTextSecondary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (ownedKitchen != null) {
                            VendorOwnerBadge(
                                kitchenName = ownedKitchen.name,
                                neighborhoodArea = ownedKitchen.neighborhoodArea,
                                onClick = onOwnKitchenClick,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        if (locationText != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = PomegranateRuby,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = locationText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (bioText != null) {
                    Text(
                        text = bioText,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp,
                        color = Tab5aTextSecondary
                    )
                }

                // 3-column stats strip (Posts, Followers, Following)
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ProfileStatTile(
                            value = ProfileFormatters.formatCompactCount(postsCount),
                            label = "POSTS",
                            showChevron = false,
                            onClick = null,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = ProfileFormatters.formatCompactCount(followersCount.toLong()),
                            label = "FOLLOWERS",
                            showChevron = true,
                            onClick = onFollowersClick,
                            modifier = Modifier.weight(1f)
                        )
                        ProfileStatTile(
                            value = ProfileFormatters.formatCompactCount(followingCount.toLong()),
                            label = "FOLLOWING",
                            showChevron = true,
                            onClick = onFollowingClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Action CTAs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

@Composable
private fun ProfileStatTile(
    value: String,
    label: String,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp, horizontal = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            if (showChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Tab5aTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = Tab5aTextSecondary
        )
    }
}

@Composable
private fun ProfileSegmentSwitcher(
    uiState: ProfileUiState,
    onSelectSegment: (ProfileSegment) -> Unit
) {
    val postsCount = uiState.profile?.postsCount ?: 0L
    val savedCount = uiState.profile?.savedPostsCount ?: 0L

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SegmentPill(
            label = "My Posts ($postsCount)",
            iconRes = R.drawable.ic_photo_library,
            selected = uiState.selectedSegment == ProfileSegment.MY_POSTS,
            onClick = { onSelectSegment(ProfileSegment.MY_POSTS) }
        )
        SegmentPill(
            label = "Saved Posts ($savedCount)",
            iconRes = R.drawable.ic_bookmark,
            selected = uiState.selectedSegment == ProfileSegment.SAVED_POSTS,
            onClick = { onSelectSegment(ProfileSegment.SAVED_POSTS) }
        )
        SegmentPill(
            label = "Saved Kitchens",
            iconRes = R.drawable.ic_storefront,
            selected = uiState.selectedSegment == ProfileSegment.SAVED_KITCHENS,
            onClick = { onSelectSegment(ProfileSegment.SAVED_KITCHENS) }
        )
    }
}

@Composable
private fun SegmentPill(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    Tab5aFilterPill(
        label = label,
        selected = selected,
        onClick = onClick,
        leadingContent = {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = if (selected) Tab5aSurface else Tab5aTextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

@Composable
internal fun ProfileEmptyCard(
    iconRes: Int,
    title: String,
    subtitle: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = RosewaterWash,
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    tint = PomegranateRuby,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun PostsInlineError(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = message,
                fontSize = 13.5.sp,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onRetry,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ProfileErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        PostsInlineError(message = message, onRetry = onRetry)
    }
}

@Composable
private fun ProfileLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .width(160.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Tab5aBorder.copy(alpha = 0.55f))
        )
        Card(
            colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(Tab5aBorder.copy(alpha = 0.55f))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .width(150.dp)
                                .height(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Tab5aBorder.copy(alpha = 0.55f))
                        )
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Tab5aFieldBackground)
                        )
                        Box(
                            modifier = Modifier
                                .width(130.dp)
                                .height(14.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Tab5aFieldBackground)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Tab5aFieldBackground)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(Tab5aFieldBackground)
                    )
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(44.dp)
                            .clip(CircleShape)
                            .background(RosewaterWash.copy(alpha = 0.7f))
                    )
                }
            }
        }
        PostCardSkeleton()
    }
}

@Composable
internal fun PostCardSkeleton() {
    Card(
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(Tab5aFieldBackground)
            )
            Column(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Tab5aBorder.copy(alpha = 0.55f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.95f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Tab5aFieldBackground)
                )
            }
        }
    }
}
