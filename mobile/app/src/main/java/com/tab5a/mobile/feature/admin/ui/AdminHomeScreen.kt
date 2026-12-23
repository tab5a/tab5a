package com.tab5a.mobile.feature.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.AdminUserDirectoryItemDto
import com.tab5a.mobile.feature.admin.applications.AdminVendorApplicationsViewModel
import com.tab5a.mobile.feature.admin.applications.ui.AdminVendorApplicationsScreen
import com.tab5a.mobile.feature.admin.content.AdminContentModerationViewModel
import com.tab5a.mobile.feature.admin.content.ui.AdminContentModerationScreen
import com.tab5a.mobile.feature.admin.identity.AdminIdentityUiState
import com.tab5a.mobile.feature.admin.identity.AdminIdentityViewModel
import com.tab5a.mobile.feature.admin.users.AdminUsersUiState
import com.tab5a.mobile.feature.admin.users.AdminUsersViewModel
import com.tab5a.mobile.feature.admin.feedback.AdminCustomerComplaintsViewModel
import com.tab5a.mobile.feature.admin.feedback.ui.AdminCustomerComplaintsScreen
import com.tab5a.mobile.feature.admin.feedback.AdminVendorFeedbackViewModel
import com.tab5a.mobile.feature.admin.feedback.ui.AdminVendorFeedbackScreen
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio

private val AdminPageBackground = Tab5aBackground
private val AdminPageOrange = PomegranateRuby
private val AdminPageOrangeSoft = RosewaterWash
private val AdminPageBorder = Tab5aBorder
private val AdminPageGreen = ToastedPistachio
private val AdminPageGreenSoft = PistachioWash

private enum class AdminHomePage { DETAILS, USERS, APPLICATIONS, CONTENT, COMPLAINTS, SUPPORT }

@Composable
fun AdminHomeScreen(
    identityViewModel: AdminIdentityViewModel,
    usersViewModel: AdminUsersViewModel,
    applicationsViewModel: AdminVendorApplicationsViewModel,
    contentModerationViewModel: AdminContentModerationViewModel,
    onLogoutClick: () -> Unit
) {
    val identityState by identityViewModel.uiState.collectAsState()
    val usersState by usersViewModel.uiState.collectAsState()
    val complaintsViewModel = remember { AdminCustomerComplaintsViewModel() }
    val vendorFeedbackViewModel = remember { AdminVendorFeedbackViewModel() }
    var selectedPageIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedPage = AdminHomePage.entries[selectedPageIndex]

    LaunchedEffect(Unit) {
        identityViewModel.loadIdentity()
    }
    LaunchedEffect(selectedPage) {
        if (selectedPage == AdminHomePage.USERS) usersViewModel.loadUsers()
    }

    Tab5aTheme {
        Scaffold(
            containerColor = AdminPageBackground,
            topBar = {
                AdminHomeHeader(
                    identityState = identityState,
                    onRetryIdentity = identityViewModel::loadIdentity,
                    onLogoutClick = onLogoutClick
                )
            },
            bottomBar = {
                val navItemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = PomegranateRuby,
                    selectedTextColor = PomegranateRuby,
                    indicatorColor = RosewaterWash,
                    unselectedIconColor = Tab5aTextSecondary,
                    unselectedTextColor = Tab5aTextSecondary
                )
                NavigationBar(containerColor = Tab5aSurface, tonalElevation = 0.dp) {
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.DETAILS,
                        onClick = { selectedPageIndex = AdminHomePage.DETAILS.ordinal },
                        icon = { Icon(Icons.Default.Person, contentDescription = null) },
                        label = { Text("Profile", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.USERS,
                        onClick = { selectedPageIndex = AdminHomePage.USERS.ordinal },
                        icon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text("Users", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.APPLICATIONS,
                        onClick = { selectedPageIndex = AdminHomePage.APPLICATIONS.ordinal },
                        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                        label = { Text("Apps", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.CONTENT,
                        onClick = { selectedPageIndex = AdminHomePage.CONTENT.ordinal },
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                        label = { Text("Content", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.COMPLAINTS,
                        onClick = { selectedPageIndex = AdminHomePage.COMPLAINTS.ordinal },
                        icon = { Icon(Icons.Default.Warning, contentDescription = null) },
                        label = { Text("Reports", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = selectedPage == AdminHomePage.SUPPORT,
                        onClick = { selectedPageIndex = AdminHomePage.SUPPORT.ordinal },
                        icon = { Icon(Icons.Default.Email, contentDescription = null) },
                        label = { Text("Support", maxLines = 1, softWrap = false, fontSize = 10.sp) },
                        colors = navItemColors
                    )
                }
            }
        ) { innerPadding ->
            when (selectedPage) {
                AdminHomePage.DETAILS -> AdminDetailsPage(
                    identityState = identityState,
                    onRetry = identityViewModel::loadIdentity,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminHomePage.USERS -> AdminUsersPage(
                    state = usersState,
                    currentAdminId = identityState.identity?.id,
                    viewModel = usersViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminHomePage.APPLICATIONS -> AdminVendorApplicationsScreen(
                    viewModel = applicationsViewModel,
                    identityViewModel = identityViewModel,
                    onLogoutClick = onLogoutClick,
                    modifier = Modifier.padding(innerPadding),
                    showPortalChrome = false
                )
                AdminHomePage.CONTENT -> AdminContentModerationScreen(
                    viewModel = contentModerationViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminHomePage.COMPLAINTS -> AdminCustomerComplaintsScreen(
                    viewModel = complaintsViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
                AdminHomePage.SUPPORT -> AdminVendorFeedbackScreen(
                    viewModel = vendorFeedbackViewModel,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun AdminHomeHeader(
    identityState: AdminIdentityUiState,
    onRetryIdentity: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Surface(color = Color.White, shadowElevation = 1.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "tabخa",
                        color = AdminPageOrange,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(color = AdminPageOrangeSoft, shape = CircleShape) {
                        Text(
                            text = "ADMIN PORTAL",
                            color = AdminPageOrange,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = identityState.identity?.let { "${it.name} · ${it.adminCode}" }
                        ?: if (identityState.isLoading) "Loading admin identity…" else "Admin identity unavailable · Tap to retry",
                    modifier = Modifier
                        .padding(top = 3.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(AdminPageBackground)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    color = if (identityState.errorMessage != null) AdminPageOrange else Tab5aTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (identityState.identity == null) {
                    IconButton(onClick = onRetryIdentity) {
                        Icon(Icons.Default.Refresh, contentDescription = "Retry admin identity", tint = AdminPageOrange)
                    }
                }
                IconButton(
                    onClick = onLogoutClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AdminPageOrange)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Sign out",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminDetailsPage(
    identityState: AdminIdentityUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Admin details", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
        Text(
            "Your platform administrator profile and unique identity.",
            fontSize = 13.sp,
            color = Tab5aTextSecondary
        )

        when {
            identityState.isLoading -> Surface(
                color = Color.White,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AdminPageBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = AdminPageOrange)
                    Text("Loading your admin profile…", color = Tab5aTextSecondary)
                }
            }
            identityState.identity == null -> AdminMessageCard(
                message = identityState.errorMessage ?: "Your admin profile could not be loaded.",
                actionLabel = "Try again",
                onAction = onRetry,
                isError = true
            )
            else -> {
                val identity = identityState.identity
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AdminPageBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = AdminPageOrangeSoft,
                                shape = CircleShape,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Text(
                                    text = identity.name.trim().split(Regex("\\s+")).take(2)
                                        .mapNotNull { it.firstOrNull()?.uppercase() }
                                        .joinToString("").ifBlank { "A" },
                                    color = AdminPageOrange,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    modifier = Modifier.padding(top = 15.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Column(
                                modifier = Modifier.padding(start = 13.dp).weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    identity.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text("Platform administrator", fontSize = 12.sp, color = Tab5aTextSecondary)
                            }
                        }
                        Surface(color = AdminPageOrangeSoft, shape = RoundedCornerShape(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("UNIQUE ADMIN ID", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AdminPageOrange)
                                Text(identity.adminCode, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AdminPageOrange)
                            }
                        }
                        AdminDetailRow("Email", identity.email)
                        AdminDetailRow("Role", identity.role)
                        AdminDetailRow("Account created", identity.createdAt.substringBefore("T"))
                        AdminDetailRow("Database ID", identity.id.toString())
                    }
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AdminPageBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("Admin activity", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                        Text(
                            "Administrative actions are recorded against your unique admin ID.",
                            fontSize = 13.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, fontSize = 11.sp, color = Tab5aTextSecondary)
        Text(value, fontSize = 14.sp, color = Tab5aTextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun AdminUsersPage(
    state: AdminUsersUiState,
    currentAdminId: Long?,
    viewModel: AdminUsersViewModel,
    modifier: Modifier = Modifier
) {
    var selectedActionUser by remember { mutableStateOf<AdminUserDirectoryItemDto?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Users", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text(
                    "${state.totalElements} accounts in the directory",
                    fontSize = 12.sp,
                    color = Tab5aTextSecondary
                )
            }
            IconButton(onClick = viewModel::refresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh users", tint = AdminPageOrange)
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search by name or email") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                IconButton(onClick = viewModel::submitSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Search users", tint = AdminPageOrange)
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = AdminPageOrange,
                unfocusedBorderColor = AdminPageBorder
            )
        )

        val adminChipColors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = PomegranateRuby,
            selectedLabelColor = Tab5aSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = state.banFilter == null,
                onClick = { viewModel.setBanFilter(null) },
                label = { Text("All") },
                colors = adminChipColors
            )
            FilterChip(
                selected = state.banFilter == false,
                onClick = { viewModel.setBanFilter(false) },
                label = { Text("Active") },
                colors = adminChipColors
            )
            FilterChip(
                selected = state.banFilter == true,
                onClick = { viewModel.setBanFilter(true) },
                label = { Text("Banned") },
                colors = adminChipColors
            )
        }

        state.actionMessage?.let { message ->
            AdminMessageCard(message = message, onAction = viewModel::clearMessages, actionLabel = "Dismiss")
        }
        state.errorMessage?.let { message ->
            AdminMessageCard(
                message = message,
                onAction = viewModel::clearMessages,
                actionLabel = "Dismiss",
                isError = true
            )
        }

        when {
            state.isLoading && state.users.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = AdminPageOrange)
                Text("Loading users…", modifier = Modifier.padding(top = 10.dp), color = Tab5aTextSecondary)
            }
            state.users.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("No users found", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Try changing your search or filter.", color = Tab5aTextSecondary, fontSize = 13.sp)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.users, key = { it.id }) { user ->
                    AdminUserCard(
                        user = user,
                        isCurrentAdmin = user.id == currentAdminId,
                        isUpdating = user.id in state.updatingUserIds,
                        onToggleBan = { selectedActionUser = user }
                    )
                }
                if (state.hasNext) {
                    item {
                        OutlinedButton(
                            onClick = viewModel::loadNextPage,
                            enabled = !state.isLoadingMore,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (state.isLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = AdminPageOrange,
                                    strokeWidth = 2.dp
                                )
                                Text(" Loading…")
                            } else {
                                Text("Load more users")
                            }
                        }
                    }
                }
            }
        }
    }

    selectedActionUser?.let { user ->
        val banUser = !user.isBanned
        AlertDialog(
            onDismissRequest = { selectedActionUser = null },
            title = { Text(if (banUser) "Ban this user?" else "Unban this user?") },
            text = {
                Text(
                    if (banUser) "${user.name} will lose access to the platform."
                    else "${user.name} will regain access to the platform."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateBanStatus(user.id, banUser)
                        selectedActionUser = null
                    }
                ) {
                    Text(if (banUser) "Ban user" else "Unban user", color = if (banUser) Tab5aOnError else AdminPageGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedActionUser = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminUserCard(
    user: AdminUserDirectoryItemDto,
    isCurrentAdmin: Boolean,
    isUpdating: Boolean,
    onToggleBan: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AdminPageBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        user.name.ifBlank { "Unnamed user" },
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        user.email,
                        color = Tab5aTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                UserStatusPill(user)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                UserMetaPill("ID ${user.id}")
                UserMetaPill(user.role)
                if (isCurrentAdmin) UserMetaPill("YOU")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Joined ${user.createdAt.substringBefore("T")}",
                    color = Tab5aTextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                when {
                    isCurrentAdmin -> Text("Your account", fontSize = 11.sp, color = Tab5aTextSecondary)
                    isUpdating -> CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = AdminPageOrange,
                        strokeWidth = 2.dp
                    )
                    user.isBanned -> OutlinedButton(onClick = onToggleBan, enabled = !user.isDeleted) {
                        Text("Unban")
                    }
                    else -> OutlinedButton(
                        onClick = onToggleBan,
                        enabled = !user.isDeleted,
                        border = BorderStroke(1.dp, Tab5aOnError),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Tab5aOnError),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Ban")
                    }
                }
            }
        }
    }
}

@Composable
private fun UserStatusPill(user: AdminUserDirectoryItemDto) {
    val (label, background, foreground) = when {
        user.isDeleted -> Triple("Deleted", Color(0xFFE5E7EB), Color(0xFF4B5563))
        user.isBanned -> Triple("Banned", Tab5aErrorContainer, Tab5aOnError)
        else -> Triple("Active", AdminPageGreenSoft, AdminPageGreen)
    }
    Surface(color = background, shape = CircleShape) {
        Text(
            label,
            color = foreground,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun UserMetaPill(value: String) {
    Surface(color = AdminPageBackground, shape = CircleShape) {
        Text(
            value,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = Tab5aTextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun AdminMessageCard(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    isError: Boolean = false
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isError) Tab5aErrorContainer else AdminPageGreenSoft
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                message,
                modifier = Modifier.weight(1f),
                color = if (isError) Tab5aOnError else AdminPageGreen,
                fontSize = 12.sp
            )
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
