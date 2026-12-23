package com.tab5a.mobile.feature.profile.ui

import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.feature.profile.EditProfileViewModel
import com.tab5a.mobile.feature.profile.FollowListViewModel
import com.tab5a.mobile.feature.profile.ProfileRoute
import com.tab5a.mobile.feature.profile.ProfileRouteStackSaver
import com.tab5a.mobile.feature.profile.ProfileViewModel
import com.tab5a.mobile.core.network.CommunityPostDto
import com.tab5a.mobile.feature.profile.PublicProfileViewModel

@Composable
fun ProfileFlow(
    profileViewModel: ProfileViewModel,
    isVendor: Boolean,
    fallbackName: String,
    authWarningMessage: String?,
    onboardingViewModel: VendorOnboardingViewModel?,
    showSettingsSheet: Boolean,
    onOpenSettingsSheet: () -> Unit,
    onDismissSettingsSheet: () -> Unit,
    onBecomeVendorClick: () -> Unit,
    onEnterVendorMode: () -> Unit,
    onOpenOwnKitchen: () -> Unit,
    onOpenKitchenSettings: () -> Unit,
    onOpenKitchenDetails: (Long) -> Unit,
    onOpenPersonalOrders: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    onLogout: () -> Unit,
    onSubRouteChanged: (Boolean) -> Unit = {},
    onNewPostClick: () -> Unit = {},
    onOpenPost: (postId: Long, focusComposer: Boolean) -> Unit = { _, _ -> },
    onLikePost: (CommunityPostDto) -> Unit = {},
    onBookmarkPost: (CommunityPostDto) -> Unit = {},
    onSharePost: (CommunityPostDto) -> Unit = {},
    onEditPost: (CommunityPostDto) -> Unit = {},
    onDeletePost: (CommunityPostDto) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val editProfileViewModel = remember(activity) {
        if (activity != null) {
            ViewModelProvider(activity)[EditProfileViewModel::class.java]
        } else {
            EditProfileViewModel(SavedStateHandle())
        }
    }

    val profileUiState by profileViewModel.uiState.collectAsState()
    var backStack by rememberSaveable(stateSaver = ProfileRouteStackSaver) {
        mutableStateOf(emptyList())
    }

    val pop: (Boolean) -> Unit = { mutated ->
        if (backStack.isNotEmpty()) {
            backStack = backStack.dropLast(1)
        }
        if (mutated) {
            profileViewModel.refreshProfileSilently()
        }
    }

    LaunchedEffect(backStack.isNotEmpty()) {
        onSubRouteChanged(backStack.isNotEmpty())
    }

    DisposableEffect(Unit) {
        onDispose { onSubRouteChanged(false) }
    }

    LaunchedEffect(profileUiState.avatarError) {
        profileUiState.avatarError?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            profileViewModel.clearAvatarError()
        }
    }

    when (val top = backStack.lastOrNull()) {
        null -> {
            ProfileScreen(
                profileViewModel = profileViewModel,
                isVendor = isVendor,
                fallbackName = fallbackName,
                authWarningMessage = authWarningMessage,
                onboardingViewModel = onboardingViewModel,
                showSettingsSheet = showSettingsSheet,
                onOpenSettingsSheet = onOpenSettingsSheet,
                onDismissSettingsSheet = onDismissSettingsSheet,
                onBecomeVendorClick = onBecomeVendorClick,
                onEnterVendorMode = onEnterVendorMode,
                onOpenOwnKitchen = onOpenOwnKitchen,
                onOpenKitchenSettings = onOpenKitchenSettings,
                onOpenKitchenDetails = onOpenKitchenDetails,
                onOpenPersonalOrders = onOpenPersonalOrders,
                onOpenSupport = onOpenSupport,
                onLogout = {
                    editProfileViewModel.clearDraft()
                    backStack = emptyList()
                    onLogout()
                },
                onEditProfileClick = {
                    if (profileUiState.profile != null) {
                        backStack = backStack + ProfileRoute.EditProfile
                    }
                },
                onOpenFollowList = { tab ->
                    val profile = profileUiState.profile ?: return@ProfileScreen
                    backStack = backStack + ProfileRoute.FollowList(
                        userId = profile.id,
                        initialTab = tab,
                        displayName = profile.name.ifBlank { fallbackName },
                        handle = profile.handle,
                        isOwnProfile = true,
                        isPrivate = profile.isPrivate,
                        followersCount = profile.followersCount,
                        followingCount = profile.followingCount
                    )
                },
                onNewPostClick = onNewPostClick,
                onOpenPost = onOpenPost,
                onOpenUserProfile = { targetUserId ->
                    val myId = profileUiState.profile?.id
                    if (myId == null || targetUserId != myId) {
                        backStack = backStack + ProfileRoute.PublicProfile(targetUserId)
                    }
                },
                onLikePost = onLikePost,
                onBookmarkPost = onBookmarkPost,
                onSharePost = onSharePost,
                onEditPost = onEditPost,
                onDeletePost = onDeletePost
            )
        }

        ProfileRoute.EditProfile -> {
            val profile = profileUiState.profile
            if (profile == null) {
                backStack = backStack.dropLast(1)
            } else {
                EditProfileScreen(
                    profile = profile,
                    viewModel = editProfileViewModel,
                    isUploadingAvatar = profileUiState.isUploadingAvatar,
                    onUploadAvatar = { picked, onDone ->
                        profileViewModel.uploadAvatar(
                            bytes = picked.bytes,
                            fileName = picked.fileName,
                            mimeType = picked.mimeType,
                            onSuccess = { onDone() }
                        )
                    },
                    onRemoveAvatar = { onDone ->
                        profileViewModel.removeAvatar(onSuccess = { onDone() })
                    },
                    onSaved = { updated ->
                        profileViewModel.applyUpdatedProfile(updated)
                        backStack = backStack.dropLast(1)
                    },
                    onNavigateBack = {
                        backStack = backStack.dropLast(1)
                    }
                )
            }
        }

        is ProfileRoute.FollowList -> {
            val followViewModel = remember(top) { FollowListViewModel() }
            DisposableEffect(followViewModel) {
                onDispose { followViewModel.cancelJobs() }
            }
            FollowListScreen(
                route = top,
                viewModel = followViewModel,
                onOpenUserProfile = { targetUserId ->
                    val myId = profileUiState.profile?.id
                    if (myId != null && targetUserId == myId) {
                        backStack = emptyList()
                    } else {
                        backStack = backStack + ProfileRoute.PublicProfile(targetUserId)
                    }
                },
                onNavigateBack = { mutated -> pop(mutated) }
            )
        }

        is ProfileRoute.PublicProfile -> {
            val publicViewModel = remember(top) { PublicProfileViewModel() }
            PublicProfileScreen(
                userId = top.userId,
                viewModel = publicViewModel,
                onIsMeDetected = { backStack = emptyList() },
                onOpenFollowList = { targetProfile, tab ->
                    backStack = backStack + ProfileRoute.FollowList(
                        userId = targetProfile.id,
                        initialTab = tab,
                        displayName = targetProfile.name,
                        handle = targetProfile.handle,
                        isOwnProfile = targetProfile.isMe,
                        isPrivate = targetProfile.isPrivate,
                        followersCount = targetProfile.followersCount,
                        followingCount = targetProfile.followingCount
                    )
                },
                onOpenKitchenDetails = onOpenKitchenDetails,
                onNavigateBack = { mutated -> pop(mutated) },
                onOpenPost = onOpenPost,
                onOpenUserProfile = { targetUserId ->
                    val myId = profileUiState.profile?.id
                    if (myId != null && targetUserId == myId) {
                        backStack = emptyList()
                    } else {
                        backStack = backStack + ProfileRoute.PublicProfile(targetUserId)
                    }
                },
                onLikePost = onLikePost,
                onBookmarkPost = onBookmarkPost,
                onSharePost = onSharePost
            )
        }
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}
