package com.tab5a.mobile.feature.profile.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.FollowUserDto
import com.tab5a.mobile.feature.profile.FollowListTab
import com.tab5a.mobile.feature.profile.FollowListViewModel
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.feature.profile.ProfileRoute
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FollowListScreen(
    route: ProfileRoute.FollowList,
    viewModel: FollowListViewModel,
    onOpenUserProfile: (Long) -> Unit,
    onNavigateBack: (hasMutated: Boolean) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var confirmUnfollowUser by remember { mutableStateOf<FollowUserDto?>(null) }
    var confirmRemoveFollower by remember { mutableStateOf<FollowUserDto?>(null) }

    BackHandler { onNavigateBack(uiState.hasMutated) }

    LaunchedEffect(route.userId) {
        viewModel.loadIfNeeded(
            userId = route.userId,
            initialTab = route.initialTab,
            isOwnProfile = route.isOwnProfile,
            isPrivate = route.isPrivate,
            initialFollowersCount = route.followersCount,
            initialFollowingCount = route.followingCount
        )
    }

    LaunchedEffect(uiState.actionMessage) {
        uiState.actionMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearActionMessage()
        }
    }

    val tabs = remember(uiState.showRequestsTab) {
        if (uiState.showRequestsTab) {
            listOf(FollowListTab.FOLLOWERS, FollowListTab.FOLLOWING, FollowListTab.REQUESTS)
        } else {
            listOf(FollowListTab.FOLLOWERS, FollowListTab.FOLLOWING)
        }
    }
    val selectedIndex = tabs.indexOf(uiState.selectedTab).coerceAtLeast(0)
    val activeTabState = uiState.stateFor(uiState.selectedTab)

    Scaffold(
        containerColor = Tab5aBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(modifier = Modifier.background(Tab5aSurface)) {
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
                                text = route.displayName.ifBlank { "Profile" },
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            route.handle?.takeIf { it.isNotBlank() }?.let { handle ->
                                Text(
                                    text = "@$handle",
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                )

                TabRow(
                    selectedTabIndex = selectedIndex,
                    containerColor = Tab5aSurface,
                    contentColor = PomegranateRuby,
                    indicator = { tabPositions ->
                        if (selectedIndex < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedIndex]),
                                color = PomegranateRuby
                            )
                        }
                    },
                    divider = { HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.6f)) }
                ) {
                    tabs.forEach { tab ->
                        val label = when (tab) {
                            FollowListTab.FOLLOWERS -> "Followers (${ProfileFormatters.formatCompactCount(uiState.followers.totalElements)})"
                            FollowListTab.FOLLOWING -> "Following (${ProfileFormatters.formatCompactCount(uiState.following.totalElements)})"
                            FollowListTab.REQUESTS -> "Requests (${uiState.requests.totalElements})"
                        }
                        Tab(
                            selected = uiState.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            text = {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (uiState.selectedTab == tab) FontWeight.Bold else FontWeight.Medium,
                                    color = if (uiState.selectedTab == tab) PomegranateRuby else Tab5aTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!uiState.isPrivateLocked && uiState.selectedTab != FollowListTab.REQUESTS) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    placeholder = { Text("Search by name or @username", fontSize = 13.5.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Tab5aSurface,
                        unfocusedContainerColor = Tab5aSurface,
                        focusedBorderColor = PomegranateRuby,
                        unfocusedBorderColor = Tab5aBorder,
                        cursorColor = PomegranateRuby
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }

            when {
                uiState.isPrivateLocked -> {
                    PrivateAccountLockCard(
                        title = "This account is private",
                        subtitle = "Follow ${route.displayName.ifBlank { "this account" }} to see their followers and following.",
                        modifier = Modifier.padding(16.dp)
                    )
                }

                activeTabState.isLoading && activeTabState.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        repeat(6) { FollowRowSkeleton() }
                    }
                }

                activeTabState.error != null && activeTabState.items.isEmpty() -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        PostsInlineError(
                            message = activeTabState.error,
                            onRetry = viewModel::retry
                        )
                    }
                }

                activeTabState.items.isEmpty() -> {
                    val (title, subtitle) = when (uiState.selectedTab) {
                        FollowListTab.FOLLOWERS -> if (uiState.searchQuery.isNotBlank()) {
                            "No matching followers" to "Try searching with a different name or username."
                        } else {
                            "No followers yet" to if (uiState.isOwnProfile) {
                                "Share your profile to connect with home chefs and food lovers across Egypt."
                            } else {
                                "Nobody follows this account yet."
                            }
                        }
                        FollowListTab.FOLLOWING -> if (uiState.searchQuery.isNotBlank()) {
                            "No matching accounts" to "Try searching with a different name or username."
                        } else {
                            "Not following anyone yet" to if (uiState.isOwnProfile) {
                                "Accounts you follow will appear here."
                            } else {
                                "This account isn't following anyone yet."
                            }
                        }
                        FollowListTab.REQUESTS ->
                            "No pending requests" to "New follow requests will appear here for you to approve."
                    }
                    Box(modifier = Modifier.padding(16.dp)) {
                        ProfileEmptyCard(
                            iconRes = R.drawable.ic_groups,
                            title = title,
                            subtitle = subtitle
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        itemsIndexed(
                            items = activeTabState.items,
                            key = { _, item -> "${uiState.selectedTab.name}_${item.user.id}" }
                        ) { index, item ->
                            if (index >= activeTabState.items.lastIndex - 3 &&
                                activeTabState.hasNext &&
                                !activeTabState.isLoadingMore &&
                                activeTabState.error == null
                            ) {
                                LaunchedEffect(uiState.selectedTab, activeTabState.items.size) {
                                    viewModel.loadMore()
                                }
                            }
                            FollowUserRow(
                                item = item,
                                tab = uiState.selectedTab,
                                isOwnProfile = uiState.isOwnProfile,
                                isBusy = item.user.id in uiState.pendingActionUserIds,
                                onRowClick = { onOpenUserProfile(item.user.id) },
                                onFollowClick = { viewModel.followUser(item.user.id) },
                                onUnfollowClick = { confirmUnfollowUser = item },
                                onRemoveFollowerClick = { confirmRemoveFollower = item },
                                onAcceptRequestClick = { viewModel.acceptRequest(item.user.id) },
                                onRejectRequestClick = { viewModel.rejectRequest(item.user.id) }
                            )
                            HorizontalDivider(
                                color = Tab5aBorder.copy(alpha = 0.45f),
                                modifier = Modifier.padding(start = 80.dp)
                            )
                        }

                        if (activeTabState.isLoadingMore) {
                            item(key = "loading_more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 16.dp),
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
        }
    }

    confirmUnfollowUser?.let { target ->
        val label = target.user.handle?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: target.user.name
        AlertDialog(
            onDismissRequest = { confirmUnfollowUser = null },
            title = { Text("Unfollow $label?") },
            text = { Text("You can follow them again at any time.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmUnfollowUser = null
                        viewModel.unfollowUser(target.user.id)
                    }
                ) {
                    Text("Unfollow", color = Tab5aOnError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnfollowUser = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    confirmRemoveFollower?.let { target ->
        val label = target.user.handle?.takeIf { it.isNotBlank() }?.let { "@$it" } ?: target.user.name
        AlertDialog(
            onDismissRequest = { confirmRemoveFollower = null },
            title = { Text("Remove follower?") },
            text = { Text("$label won't be notified that they were removed from your followers.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRemoveFollower = null
                        viewModel.removeFollower(target.user.id)
                    }
                ) {
                    Text("Remove", color = Tab5aOnError, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveFollower = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FollowUserRow(
    item: FollowUserDto,
    tab: FollowListTab,
    isOwnProfile: Boolean,
    isBusy: Boolean,
    onRowClick: () -> Unit,
    onFollowClick: () -> Unit,
    onUnfollowClick: () -> Unit,
    onRemoveFollowerClick: () -> Unit,
    onAcceptRequestClick: () -> Unit,
    onRejectRequestClick: () -> Unit
) {
    val user = item.user
    val isVendor = user.ownedKitchen != null || user.role.equals("VENDOR", ignoreCase = true)
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Tab5aSurface)
            .clickable(onClick = onRowClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UserAvatar(
            name = user.name,
            imageUrl = user.profileImageUrl,
            size = 52.dp,
            ringPadding = 2.dp,
            showVendorBadge = isVendor
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = user.name.ifBlank { "tab5a member" },
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.isVerified) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_verified),
                        contentDescription = "Verified",
                        tint = ToastedPistachio,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                user.handle?.takeIf { it.isNotBlank() }?.let { handle ->
                    Text(
                        text = "@$handle",
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.followsMe && tab != FollowListTab.REQUESTS && !(isOwnProfile && tab == FollowListTab.FOLLOWERS)) {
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

            val headline = user.ownedKitchen?.name?.takeIf { it.isNotBlank() }?.let { "Chef at $it" }
                ?: item.bio?.takeIf { it.isNotBlank() }
            if (headline != null) {
                Text(
                    text = headline,
                    fontSize = 12.5.sp,
                    color = if (user.ownedKitchen != null) ToastedPistachio else Tab5aTextSecondary,
                    fontWeight = if (user.ownedKitchen != null) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!item.isMe) {
            if (tab == FollowListTab.REQUESTS) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = onAcceptRequestClick,
                        enabled = !isBusy,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onRejectRequestClick,
                        enabled = !isBusy,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Tab5aBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text("Decline", fontSize = 12.sp, color = Tab5aTextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val status = item.followStatusByMe
                    when (status) {
                        "ACCEPTED" -> OutlinedButton(
                            onClick = onUnfollowClick,
                            enabled = !isBusy,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Tab5aBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Following", fontSize = 12.sp, color = Tab5aTextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                        "PENDING" -> OutlinedButton(
                            onClick = onUnfollowClick,
                            enabled = !isBusy,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Tab5aBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("Requested", fontSize = 12.sp, color = Tab5aTextSecondary, fontWeight = FontWeight.SemiBold)
                        }
                        else -> Button(
                            onClick = onFollowClick,
                            enabled = !isBusy,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                            modifier = Modifier.height(34.dp)
                        ) {
                            val label = if (isOwnProfile && tab == FollowListTab.FOLLOWERS) "Follow back" else "Follow"
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (isOwnProfile && tab == FollowListTab.FOLLOWERS) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                enabled = !isBusy,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "More options",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Remove follower", color = Tab5aOnError) },
                                    onClick = {
                                        menuExpanded = false
                                        onRemoveFollowerClick()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PrivateAccountLockCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = RosewaterWash,
                shape = CircleShape,
                modifier = Modifier.size(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = PomegranateRuby,
                    modifier = Modifier.padding(14.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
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
private fun FollowRowSkeleton() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Tab5aBorder.copy(alpha = 0.5f))
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(130.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Tab5aBorder.copy(alpha = 0.5f))
            )
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Tab5aFieldBackground)
            )
        }
        Box(
            modifier = Modifier
                .width(76.dp)
                .height(32.dp)
                .clip(CircleShape)
                .background(Tab5aFieldBackground)
        )
    }
}
