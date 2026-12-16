package com.tab5a.mobile.feature.admin.applications.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.AdminVendorApplicationSummaryDto
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.feature.admin.identity.AdminIdentityUiState
import com.tab5a.mobile.feature.admin.identity.AdminIdentityViewModel
import com.tab5a.mobile.feature.admin.applications.AdminVendorApplicationsUiState
import com.tab5a.mobile.feature.admin.applications.AdminVendorApplicationsViewModel
import com.tab5a.mobile.feature.onboarding.ui.ALEXANDRIA_NEIGHBORHOODS
import com.tab5a.mobile.feature.onboarding.ui.formatApplicationDate
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio

// Stitch Admin Mobile palette extracted from TAB-56_admin-vendor-applications-mobile.png
private val AdminWarmBg = Tab5aBackground
private val AdminBurntOrange = PomegranateRuby
private val AdminPortalPillBg = RosewaterWash
private val AdminLiveGreen = ToastedPistachio
private val AdminApproveGreen = ToastedPistachio
private val AdminEmeraldSoft = PistachioWash
private val AdminPillUnselected = Tab5aFieldBackground
private val AdminBorder = Tab5aBorder
private val AdminCardInnerBg = Tab5aFieldBackground
private val AdminDeclineBg = Color(0xFFFEE2E2)
private val AdminPendingAmberBg = Color(0xFFFEF3C7)
private val AdminPendingAmberText = Color(0xFFB45309)

internal fun formatReviewerLabel(name: String?, adminId: Long?): String? {
    val displayName = name?.takeIf { it.isNotBlank() }
    return when {
        displayName != null && adminId != null -> "$displayName (#$adminId)"
        displayName != null -> displayName
        adminId != null -> "Admin #$adminId"
        else -> null
    }
}

// vend-04 (TAB-56 / TAB-166): Mobile Admin Vendor Applications Queue & Detail Inspection Screen
@Composable
fun AdminVendorApplicationsScreen(
    viewModel: AdminVendorApplicationsViewModel,
    identityViewModel: AdminIdentityViewModel,
    onLogoutClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    showPortalChrome: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsState()
    val identityState by identityViewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadApplications(isRefresh = false)
        identityViewModel.loadIdentity()
    }

    AdminVendorApplicationsContent(
        uiState = uiState,
        identityState = identityState,
        onRetryIdentity = identityViewModel::loadIdentity,
        onRefresh = {
            viewModel.loadApplications(isRefresh = true)
            identityViewModel.loadIdentity()
        },
        onRetry = { viewModel.loadApplications(isRefresh = false) },
        onLoadMore = { viewModel.loadApplications(loadNextPage = true) },
        onSelectStatus = viewModel::selectStatus,
        onSelectNeighborhood = viewModel::selectNeighborhood,
        onSelectCategory = viewModel::selectCategory,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSubmitSearch = viewModel::submitSearch,
        onClearFilters = viewModel::clearFilters,
        onInspectDetail = viewModel::openApplicationDetail,
        onDismissDetail = viewModel::dismissDetail,
        onApprove = viewModel::approveApplication,
        onReject = { id, reason, onSuccess ->
            viewModel.rejectApplication(id, reason, onSuccess)
        },
        onClearDecisionError = viewModel::clearDecisionError,
        onClearFeedback = viewModel::clearActionFeedback,
        onLogoutClick = onLogoutClick,
        modifier = modifier,
        showPortalChrome = showPortalChrome
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminVendorApplicationsContent(
    uiState: AdminVendorApplicationsUiState,
    identityState: AdminIdentityUiState = AdminIdentityUiState(),
    onRetryIdentity: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    onSelectStatus: (String?) -> Unit = {},
    onSelectNeighborhood: (String?) -> Unit = {},
    onSelectCategory: (String?) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSubmitSearch: () -> Unit = {},
    onClearFilters: () -> Unit = {},
    onInspectDetail: (Long) -> Unit = {},
    onDismissDetail: () -> Unit = {},
    onApprove: (Long) -> Unit = {},
    onReject: (Long, String, () -> Unit) -> Unit = { _, _, _ -> },
    onClearDecisionError: () -> Unit = {},
    onClearFeedback: () -> Unit = {},
    onLogoutClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    showPortalChrome: Boolean = true
) {
    val focusManager = LocalFocusManager.current
    var districtMenuExpanded by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var approveTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var rejectTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }

    fun requestApproval(applicationId: Long, kitchenName: String) {
        onClearDecisionError()
        onClearFeedback()
        approveTarget = applicationId to kitchenName
    }

    LaunchedEffect(approveTarget, uiState.actionFeedbackMessage) {
        if (approveTarget != null && uiState.actionFeedbackMessage != null) {
            approveTarget = null
        }
    }

    val hasActiveFilters = uiState.selectedNeighborhood != null ||
        uiState.selectedCategory != null ||
        uiState.searchQuery.isNotBlank()

    Tab5aTheme {
        Scaffold(
            modifier = modifier,
            containerColor = AdminWarmBg,
            topBar = {
                if (showPortalChrome) {
                    AdminPortalTopBar(
                        pendingCount = uiState.pendingCount,
                        identityState = identityState,
                        onRefreshClick = onRefresh,
                        onIdentityRetryClick = onRetryIdentity,
                        onLogoutClick = onLogoutClick
                    )
                }
            },
            bottomBar = {
                if (showPortalChrome) AdminPortalBottomBar()
            }
        ) { innerPadding ->
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Queue Overview / Efficiency Card (real counts from backend)
                    item {
                        QueueOverviewCard(
                            pendingCount = uiState.pendingCount,
                            approvedCount = uiState.approvedCount,
                            rejectedCount = uiState.rejectedCount
                        )
                    }

                    // Action feedback banner (after approve/decline)
                    if (uiState.actionFeedbackMessage != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = AdminEmeraldSoft),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = uiState.actionFeedbackMessage,
                                        color = AdminApproveGreen,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onClearFeedback) {
                                        Text("OK", color = AdminApproveGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Status filter tabs matching Stitch pills
                    item {
                        StatusFilterPillsRow(
                            selectedStatus = uiState.selectedStatus,
                            pendingCount = uiState.pendingCount,
                            approvedCount = uiState.approvedCount,
                            rejectedCount = uiState.rejectedCount,
                            onSelectStatus = onSelectStatus
                        )
                    }

                    // Search bar pill matching Stitch
                    item {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Search kitchen or neighborhood...",
                                    fontSize = 13.5.sp,
                                    color = Color(0xFF9C948E)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            onSearchQueryChange("")
                                            onSubmitSearch()
                                        }
                                    ) {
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    onSubmitSearch()
                                }
                            ),
                            shape = RoundedCornerShape(50),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = AdminBurntOrange,
                                unfocusedBorderColor = AdminBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // District dropdown + Category Filters row matching Stitch
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // District Dropdown Pill
                            Box(modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = AdminPillUnselected,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(50))
                                        .clickable { districtMenuExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = uiState.selectedNeighborhood ?: "All Districts (Alexandria)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Tab5aTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "District filter",
                                            tint = Tab5aTextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = districtMenuExpanded,
                                    onDismissRequest = { districtMenuExpanded = false },
                                    containerColor = Color.White
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Districts (Alexandria)", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            districtMenuExpanded = false
                                            onSelectNeighborhood(null)
                                        }
                                    )
                                    ALEXANDRIA_NEIGHBORHOODS.forEach { district ->
                                        DropdownMenuItem(
                                            text = { Text(district) },
                                            onClick = {
                                                districtMenuExpanded = false
                                                onSelectNeighborhood(district)
                                            }
                                        )
                                    }
                                }
                            }

                            // Category Filter Pill
                            Box {
                                val categoryActive = uiState.selectedCategory != null
                                Surface(
                                    color = if (categoryActive) AdminPortalPillBg else AdminPillUnselected,
                                    shape = RoundedCornerShape(50),
                                    border = if (categoryActive) BorderStroke(1.dp, AdminBurntOrange) else null,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { categoryMenuExpanded = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = if (categoryActive) {
                                                CulinaryCategoryOption.fromApiValue(uiState.selectedCategory).title.substringBefore(" ")
                                            } else {
                                                "Filters"
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (categoryActive) AdminBurntOrange else Tab5aTextPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = "Category filter",
                                            tint = if (categoryActive) AdminBurntOrange else Tab5aTextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = categoryMenuExpanded,
                                    onDismissRequest = { categoryMenuExpanded = false },
                                    containerColor = Color.White
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("All Categories", fontWeight = FontWeight.SemiBold) },
                                        onClick = {
                                            categoryMenuExpanded = false
                                            onSelectCategory(null)
                                        }
                                    )
                                    CulinaryCategoryOption.entries.forEach { cat ->
                                        DropdownMenuItem(
                                            text = { Text("${cat.emoji}  ${cat.title}") },
                                            onClick = {
                                                categoryMenuExpanded = false
                                                onSelectCategory(cat.apiValue)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Section header: Queue Priorities + LIVE SYNC
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Queue Priorities",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (hasActiveFilters) {
                                    Text(
                                        text = "Reset",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Tab5aTextSecondary,
                                        modifier = Modifier.clickable(onClick = onClearFilters)
                                    )
                                }
                                Text(
                                    text = "LIVE SYNC",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = AdminBurntOrange
                                )
                            }
                        }
                    }

                    // Error banner with Retry
                    if (uiState.errorMessage != null) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = uiState.errorMessage,
                                        color = Tab5aOnError,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onRetry) {
                                        Text("Retry", color = Tab5aOnError, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Loading state
                    if (uiState.isLoading && uiState.items.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = AdminBurntOrange)
                                Text(
                                    text = "Loading vendor applications...",
                                    fontSize = 13.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                    } else if (uiState.items.isEmpty() && uiState.errorMessage == null) {
                        // Clean Empty State (TAB-56 AC3)
                        item {
                            EmptyQueueCard(
                                selectedStatus = uiState.selectedStatus,
                                hasActiveFilters = hasActiveFilters,
                                onClearFilters = onClearFilters
                            )
                        }
                    } else {
                        items(uiState.items, key = { it.applicationId }) { item ->
                            AdminApplicationQueueCard(
                                item = item,
                                isDeciding = uiState.isDeciding,
                                onCardClick = { onInspectDetail(item.applicationId) },
                                onApproveClick = {
                                    requestApproval(item.applicationId, item.kitchenName)
                                },
                                onDeclineClick = {
                                    onClearDecisionError()
                                    rejectTarget = item.applicationId to item.kitchenName
                                }
                            )
                        }

                        // Pagination Load More button
                        if (uiState.hasNext) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !uiState.isLoadingMore,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, AdminBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    if (uiState.isLoadingMore) {
                                        CircularProgressIndicator(
                                            color = AdminBurntOrange,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "Load More Applications",
                                            color = Tab5aTextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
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

    // Detail Inspection Bottom Sheet (GET /api/admin/vendor-applications/{id})
    if (uiState.selectedDetail != null || uiState.isLoadingDetail || uiState.detailErrorMessage != null) {
        VendorApplicationDetailSheet(
            detail = uiState.selectedDetail,
            isLoading = uiState.isLoadingDetail,
            errorMessage = uiState.detailErrorMessage,
            isDeciding = uiState.isDeciding,
            decisionErrorMessage = uiState.decisionErrorMessage,
            onDismiss = onDismissDetail,
            onApproveClick = { applicationId ->
                val kitchenName = uiState.selectedDetail
                    ?.takeIf { it.applicationId == applicationId }
                    ?.kitchenName
                    ?: "this vendor application"
                requestApproval(applicationId, kitchenName)
            },
            onDeclineClick = { detail ->
                onClearDecisionError()
                rejectTarget = detail.applicationId to detail.kitchenName
            }
        )
    }

    approveTarget?.let { (applicationId, kitchenName) ->
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isDeciding) {
                    approveTarget = null
                    onClearDecisionError()
                }
            },
            title = { Text("Approve pending application?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Approve $kitchenName and activate the applicant as a vendor?")
                    uiState.decisionErrorMessage?.let { message ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = message,
                                color = Tab5aOnError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onApprove(applicationId) },
                    enabled = !uiState.isDeciding
                ) {
                    if (uiState.isDeciding) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text("Approve & Activate")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        approveTarget = null
                        onClearDecisionError()
                    },
                    enabled = !uiState.isDeciding
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Decline with Reason Dialog (PUT /api/admin/vendor-applications/{id}/decision)
    rejectTarget?.let { (appId, kitchenName) ->
        RejectApplicationDialog(
            kitchenName = kitchenName,
            isSubmitting = uiState.isDeciding,
            errorMessage = uiState.decisionErrorMessage,
            onClearError = onClearDecisionError,
            onConfirmReject = { reason ->
                onReject(appId, reason) {
                    rejectTarget = null
                }
            },
            onDismiss = {
                onClearDecisionError()
                rejectTarget = null
            }
        )
    }
}

@Composable
private fun AdminPortalTopBar(
    pendingCount: Long,
    identityState: AdminIdentityUiState,
    onRefreshClick: () -> Unit,
    onIdentityRetryClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Surface(color = AdminWarmBg) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "tab5a",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = AdminBurntOrange
                    )
                    Surface(
                        color = AdminPortalPillBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "PORTAL",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = AdminBurntOrange,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AdminLiveGreen)
                    )
                    Text(
                        text = "Alexandria Live",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .clickable(onClick = onIdentityRetryClick)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                        Text(
                            text = identityState.identity?.name
                                ?: if (identityState.isLoading) "Loading admin identity…"
                                else "Admin identity unavailable",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        identityState.identity?.let { identity ->
                            Text(
                                text = "Admin ID · ${identity.adminCode}",
                                fontSize = 9.5.sp,
                                color = Tab5aTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } ?: identityState.errorMessage?.let {
                            Text(
                                text = "Tap to retry",
                                fontSize = 9.5.sp,
                                color = AdminBurntOrange
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Notification bell with live pending count badge
                Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Pending applications",
                        tint = Tab5aTextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    if (pendingCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(PomegranateRuby),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (pendingCount > 99) "99" else pendingCount.toString(),
                                color = Color.White,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                IconButton(onClick = onRefreshClick, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh queue",
                        tint = Tab5aTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(onClick = onLogoutClick, modifier = Modifier.size(36.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(AdminBurntOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = "Sign out",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueOverviewCard(
    pendingCount: Long,
    approvedCount: Long,
    rejectedCount: Long
) {
    val totalDecided = approvedCount + rejectedCount
    val approvalRate = if (totalDecided > 0) {
        ((approvedCount * 100.0) / totalDecided).toInt()
    } else {
        null
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, AdminBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "QUEUE OVERVIEW",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = Tab5aTextSecondary
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (approvalRate != null) "$approvalRate%" else "$pendingCount",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = if (approvalRate != null) "approval rate" else "awaiting review",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AdminApproveGreen,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Text(
                    text = "$pendingCount pending • $approvedCount approved • $rejectedCount declined",
                    fontSize = 12.sp,
                    color = Tab5aTextSecondary
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AdminEmeraldSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = AdminApproveGreen,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusFilterPillsRow(
    selectedStatus: String?,
    pendingCount: Long,
    approvedCount: Long,
    rejectedCount: Long,
    onSelectStatus: (String?) -> Unit
) {
    val tabs = listOf(
        Triple(VendorApplicationStatuses.PENDING, "Pending Review ($pendingCount)", true),
        Triple(VendorApplicationStatuses.APPROVED, "Approved ($approvedCount)", false),
        Triple(VendorApplicationStatuses.REJECTED, "Rejected ($rejectedCount)", false),
        Triple(null, "All", false)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (statusValue, label, _) ->
            val selected = selectedStatus == statusValue
            Surface(
                color = if (selected) AdminBurntOrange else AdminPillUnselected,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelectStatus(statusValue) }
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else Tab5aTextPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminApplicationQueueCard(
    item: AdminVendorApplicationSummaryDto,
    isDeciding: Boolean,
    onCardClick: () -> Unit,
    onApproveClick: () -> Unit,
    onDeclineClick: () -> Unit
) {
    val category = CulinaryCategoryOption.fromApiValue(item.primaryCategory)
    val isPending = item.status.equals(VendorApplicationStatuses.PENDING, ignoreCase = true)
    val reviewerLabel = formatReviewerLabel(item.reviewedByAdminName, item.reviewedByAdminId)
    val auditDetails = buildList {
        reviewerLabel?.let { add("Reviewed by $it") }
        item.reviewedAt?.takeIf { it.isNotBlank() }?.let { add(formatApplicationDate(it)) }
    }.joinToString(" • ")

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AdminBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onCardClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card top row matching Stitch (thumbnail + #APP-ID + Kitchen Name + Neighborhood + Category)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.size(54.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(RosewaterWash),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = category.emoji, fontSize = 24.sp)
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                when (item.status.uppercase()) {
                                    VendorApplicationStatuses.APPROVED -> AdminApproveGreen
                                    VendorApplicationStatuses.REJECTED -> Tab5aOnError
                                    else -> AdminLiveGreen
                                }
                            )
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "#APP-${item.applicationId}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextSecondary
                        )
                        Text(
                            text = "•",
                            fontSize = 11.sp,
                            color = Tab5aTextSecondary
                        )
                        Text(
                            text = formatApplicationDate(item.submittedAt).substringBefore(" •"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AdminBurntOrange
                        )
                    }
                    Text(
                        text = item.kitchenName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${item.neighborhoodArea} • ${category.title}",
                            fontSize = 12.sp,
                            color = Tab5aTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AdminStatusBadge(status = item.status)
            }

            // Inner info strip (Applicant name, email & category badge)
            Surface(
                color = AdminCardInnerBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Column {
                            Text(
                                text = item.applicantName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.applicantEmail,
                                fontSize = 11.5.sp,
                                color = Tab5aTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (!isPending && auditDetails.isNotBlank()) {
                Surface(
                    color = AdminEmeraldSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "ONBOARDING AUDIT LOG",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = AdminApproveGreen
                        )
                        Text(
                            text = auditDetails,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Tab5aTextPrimary
                        )
                    }
                }
            }

            // Action buttons matching Stitch (Approve & Activate + Inspect Details / Decline Note)
            if (isPending) {
                Button(
                    onClick = onApproveClick,
                    enabled = !isDeciding,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AdminApproveGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Approve & Activate",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onCardClick,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AdminPillUnselected,
                            contentColor = Tab5aTextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Inspect Details",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onDeclineClick,
                        enabled = !isDeciding,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AdminDeclineBg,
                            contentColor = Tab5aOnError
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text(
                            text = "Decline Note",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            } else {
                Button(
                    onClick = onCardClick,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AdminPillUnselected,
                        contentColor = Tab5aTextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Inspect Details",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
internal fun AdminStatusBadge(status: String) {
    val (label, bg, fg) = when (status.uppercase()) {
        VendorApplicationStatuses.PENDING -> Triple("Pending", AdminPendingAmberBg, AdminPendingAmberText)
        VendorApplicationStatuses.APPROVED -> Triple("Approved", AdminEmeraldSoft, AdminApproveGreen)
        VendorApplicationStatuses.REJECTED -> Triple("Rejected", AdminDeclineBg, Tab5aOnError)
        VendorApplicationStatuses.WITHDRAWN -> Triple("Withdrawn", Color(0xFFE5E7EB), Color(0xFF4B5563))
        else -> Triple(status, Color(0xFFE5E7EB), Color(0xFF4B5563))
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun EmptyQueueCard(
    selectedStatus: String?,
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    val title = when {
        hasActiveFilters -> "No matching applications"
        selectedStatus == VendorApplicationStatuses.PENDING -> "No pending applications"
        selectedStatus == VendorApplicationStatuses.APPROVED -> "No approved applications yet"
        selectedStatus == VendorApplicationStatuses.REJECTED -> "No declined applications"
        else -> "No vendor applications found"
    }
    val subtitle = if (hasActiveFilters) {
        "Try clearing your search or district/category filters."
    } else {
        "New Alexandria home kitchen applications will appear here automatically."
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AdminBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp, horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "\uD83C\uDF72", fontSize = 32.sp)
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = Tab5aTextSecondary
            )
            if (hasActiveFilters) {
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onClearFilters,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, AdminBurntOrange)
                ) {
                    Text(
                        text = "Clear Filters",
                        color = AdminBurntOrange,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminPortalBottomBar() {
    Surface(
        color = Color.White,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AdminBottomTab(label = "Health", emoji = "\uD83D\uDCC8", selected = false)
            AdminBottomTab(label = "Vendors", emoji = "\uD83C\uDFEA", selected = true)
            AdminBottomTab(label = "Moderation", emoji = "\uD83D\uDEE1\uFE0F", selected = false)
            AdminBottomTab(label = "Users", emoji = "\uD83D\uDC65", selected = false)
        }
    }
}

@Composable
private fun AdminBottomTab(
    label: String,
    emoji: String,
    selected: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = emoji, fontSize = 16.sp)
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) AdminBurntOrange else Tab5aTextSecondary
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AdminVendorApplicationsPreview() {
    AdminVendorApplicationsContent(
        uiState = AdminVendorApplicationsUiState(
            pendingCount = 4,
            approvedCount = 7,
            rejectedCount = 1,
            items = listOf(
                AdminVendorApplicationSummaryDto(
                    applicationId = 9821,
                    userId = 10,
                    applicantName = "Fatma El-Sayed",
                    applicantEmail = "fatma@tab5a.com",
                    kitchenName = "Abla Fatma's Seafood",
                    neighborhoodArea = "Bahary, Alexandria",
                    primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue,
                    status = VendorApplicationStatuses.PENDING,
                    submittedAt = "2026-12-02T10:00:00Z"
                ),
                AdminVendorApplicationSummaryDto(
                    applicationId = 9820,
                    userId = 11,
                    applicantName = "Mona Adel",
                    applicantEmail = "mona@tab5a.com",
                    kitchenName = "Mona's Alexandrian Kitchen",
                    neighborhoodArea = "Gleem, Alexandria",
                    primaryCategory = CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue,
                    status = VendorApplicationStatuses.APPROVED,
                    submittedAt = "2026-12-01T10:00:00Z",
                    reviewedAt = "2026-12-02T12:00:00Z",
                    reviewedByAdminId = 7,
                    reviewedByAdminName = "Admin Lead"
                )
            )
        )
    )
}
