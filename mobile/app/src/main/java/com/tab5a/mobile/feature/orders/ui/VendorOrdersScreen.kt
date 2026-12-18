package com.tab5a.mobile.feature.orders.ui

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.kitchen.ui.VendorOrdersSubTab
import com.tab5a.mobile.feature.orders.ActiveOrderFilter
import com.tab5a.mobile.feature.orders.EXTRA_MINUTE_CHOICES
import com.tab5a.mobile.feature.orders.OrderReasons
import com.tab5a.mobile.feature.orders.OrderSection
import com.tab5a.mobile.feature.orders.PastOrderFilter
import com.tab5a.mobile.feature.orders.ReasonOption
import com.tab5a.mobile.feature.orders.TimerTone
import com.tab5a.mobile.feature.orders.VendorOrderFormatters
import com.tab5a.mobile.feature.orders.VendorOrdersUiState
import com.tab5a.mobile.feature.orders.VendorOrdersViewModel
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateDark
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.SaffronGold
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import com.tab5a.mobile.ui.theme.ToastedPistachio
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class ReasonAction { REJECT, CANCEL, REFUSED }

private data class PendingReasonAction(val orderId: Long, val action: ReasonAction)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorOrdersScreen(
    viewModel: VendorOrdersViewModel,
    selectedSubTab: VendorOrdersSubTab = VendorOrdersSubTab.ACTIVE,
    onSelectSubTab: (VendorOrdersSubTab) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.load()
    }
    LaunchedEffect(selectedSubTab) {
        if (selectedSubTab == VendorOrdersSubTab.PAST && !state.pastHasLoaded) {
            viewModel.loadPastOrders(reset = true)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    // 1-second tick for live countdown badges on active orders
    val now by produceState(initialValue = Instant.now()) {
        while (true) {
            delay(1_000L)
            value = Instant.now()
        }
    }

    var acceptingOrder by remember { mutableStateOf<VendorOrderDto?>(null) }
    var pendingReason by remember { mutableStateOf<PendingReasonAction?>(null) }
    var showTuneSheet by rememberSaveable { mutableStateOf(false) }
    var receiptOrder by remember { mutableStateOf<VendorOrderDto?>(null) }
    var activeSearchInput by rememberSaveable { mutableStateOf(state.activeSearchQuery) }

    // 300ms debounce for active search input
    LaunchedEffect(activeSearchInput) {
        delay(300L)
        viewModel.onActiveSearchChange(activeSearchInput)
    }

    val pastCountDisplay = state.summary?.pastCount ?: state.pastTotalElements

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Level-2 full-width segmented pill toggle: Active (N) | Past (N)
            Surface(
                color = Tab5aFieldBackground,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OrdersSegmentedPill(
                        label = "Active (${state.activeCount})",
                        selected = selectedSubTab == VendorOrdersSubTab.ACTIVE,
                        showDot = selectedSubTab == VendorOrdersSubTab.ACTIVE && state.activeCount > 0,
                        onClick = { onSelectSubTab(VendorOrdersSubTab.ACTIVE) },
                        modifier = Modifier.weight(1f)
                    )
                    OrdersSegmentedPill(
                        label = "Past ($pastCountDisplay)",
                        selected = selectedSubTab == VendorOrdersSubTab.PAST,
                        showDot = false,
                        onClick = { onSelectSubTab(VendorOrdersSubTab.PAST) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (selectedSubTab == VendorOrdersSubTab.ACTIVE) {
                ActiveOrdersTabBody(
                    state = state,
                    now = now,
                    searchInput = activeSearchInput,
                    onSearchChange = { activeSearchInput = it },
                    onOpenTune = { showTuneSheet = true },
                    onSelectFilter = viewModel::setActiveStatusFilter,
                    onRefresh = viewModel::refresh,
                    onCallCustomer = { phone ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        }
                    },
                    onAcceptClick = { acceptingOrder = it },
                    onDeclineClick = { pendingReason = PendingReasonAction(it.id, ReasonAction.REJECT) },
                    onMarkReady = { viewModel.markReady(it.id) },
                    onMarkOutForDelivery = { viewModel.markOutForDelivery(it.id) },
                    onMarkDelivered = { viewModel.markDelivered(it.id) },
                    onCancelClick = { pendingReason = PendingReasonAction(it.id, ReasonAction.CANCEL) },
                    onRefusedClick = { pendingReason = PendingReasonAction(it.id, ReasonAction.REFUSED) },
                    onExtendEta = { order, mins -> viewModel.extendEta(order.id, mins) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                PastOrdersTabBody(
                    state = state,
                    onSearchChange = viewModel::onPastSearchChange,
                    onSelectFilter = viewModel::setPastFilter,
                    onRefresh = { viewModel.loadPastOrders(reset = true) },
                    onLoadMore = { viewModel.loadPastOrders(reset = false) },
                    onViewReceipt = { receiptOrder = it },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }

    acceptingOrder?.let { order ->
        AcceptOrderDialog(
            order = order,
            onDismiss = { acceptingOrder = null },
            onConfirm = { mins ->
                val id = order.id
                acceptingOrder = null
                viewModel.accept(id, mins)
            }
        )
    }

    pendingReason?.let { pending ->
        val (title, options, confirmLabel) = when (pending.action) {
            ReasonAction.REJECT -> Triple("Decline Order?", OrderReasons.REJECT, "Decline")
            ReasonAction.CANCEL -> Triple("Cancel Order?", OrderReasons.CANCEL, "Cancel Order")
            ReasonAction.REFUSED -> Triple("Mark Refused / Unreachable", OrderReasons.REFUSED, "Confirm")
        }
        OrderReasonDialog(
            title = title,
            options = options,
            confirmLabel = confirmLabel,
            onDismiss = { pendingReason = null },
            onConfirm = { reason, note ->
                val id = pending.orderId
                val action = pending.action
                pendingReason = null
                when (action) {
                    ReasonAction.REJECT -> viewModel.reject(id, reason, note)
                    ReasonAction.CANCEL -> viewModel.cancel(id, reason, note)
                    ReasonAction.REFUSED -> viewModel.markRefused(id, reason, note)
                }
            }
        )
    }

    if (showTuneSheet) {
        ActiveOrdersTuneSheet(
            fulfillment = state.activeFulfillmentFilter,
            payment = state.activePaymentFilter,
            onDismiss = { showTuneSheet = false },
            onApply = { fulfillment, payment ->
                viewModel.setActiveExtraFilters(fulfillment, payment)
                showTuneSheet = false
            }
        )
    }

    receiptOrder?.let { order ->
        OrderReceiptSheet(
            order = order,
            onDismiss = { receiptOrder = null }
        )
    }
}

@Composable
private fun OrdersSegmentedPill(
    label: String,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) PomegranateRuby else Color.Transparent,
        shape = CircleShape,
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Tab5aSurface)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Tab5aSurface else Tab5aTextSecondary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveOrdersTabBody(
    state: VendorOrdersUiState,
    now: Instant,
    searchInput: String,
    onSearchChange: (String) -> Unit,
    onOpenTune: () -> Unit,
    onSelectFilter: (ActiveOrderFilter) -> Unit,
    onRefresh: () -> Unit,
    onCallCustomer: (String) -> Unit,
    onAcceptClick: (VendorOrderDto) -> Unit,
    onDeclineClick: (VendorOrderDto) -> Unit,
    onMarkReady: (VendorOrderDto) -> Unit,
    onMarkOutForDelivery: (VendorOrderDto) -> Unit,
    onMarkDelivered: (VendorOrderDto) -> Unit,
    onCancelClick: (VendorOrderDto) -> Unit,
    onRefusedClick: (VendorOrderDto) -> Unit,
    onExtendEta: (VendorOrderDto, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = remember(
        state.orders,
        state.activeSearchQuery,
        state.activeStatusFilter,
        state.activeFulfillmentFilter,
        state.activePaymentFilter
    ) { state.filteredActiveOrders }

    val needsConfirmation = remember(filtered) { filtered.filter { it.status == "PLACED" } }
    val inProgress = remember(filtered) { filtered.filter { it.status != "PLACED" } }
    val extraFilterCount = listOfNotNull(state.activeFulfillmentFilter, state.activePaymentFilter).size

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxWidth()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Prep speed & area row (gracefully omitted when metrics not yet available)
            val prepSpeed = state.summary?.prepSpeedPercent
            val area = state.summary?.kitchenArea
            if (prepSpeed != null || !area.isNullOrBlank()) {
                item(key = "prep_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (prepSpeed != null) {
                            Text(
                                text = "⚡ $prepSpeed% On-Time • Live",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ToastedPistachio
                            )
                        } else {
                            Spacer(Modifier.width(1.dp))
                        }
                        if (!area.isNullOrBlank()) {
                            Text(
                                text = area,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                }
            }

            // Search input + tune filter button
            item(key = "active_search") {
                OutlinedTextField(
                    value = searchInput,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search Order #, area, customer...", fontSize = 13.sp, color = Tab5aTextSecondary) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = PomegranateRuby, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchInput.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = Tab5aTextSecondary, modifier = Modifier.size(18.dp))
                                }
                            }
                            Box {
                                IconButton(onClick = onOpenTune, modifier = Modifier.size(40.dp)) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_tune),
                                        contentDescription = "Extra order filters",
                                        tint = if (extraFilterCount > 0) PomegranateRuby else Tab5aTextSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                if (extraFilterCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(PomegranateRuby)
                                    )
                                }
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Tab5aSurface,
                        unfocusedContainerColor = Tab5aSurface,
                        focusedBorderColor = PomegranateRuby,
                        unfocusedBorderColor = Tab5aBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Priority banner when new orders await confirmation
            if (state.needsConfirmationCount > 0) {
                item(key = "priority_banner") {
                    Surface(
                        color = RosewaterWash,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PomegranateRuby.copy(alpha = 0.16f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(SteamCream),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_timer),
                                    contentDescription = null,
                                    tint = PotBrown,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val count = state.needsConfirmationCount
                                Text(
                                    text = "$count ${if (count == 1) "Order needs" else "Orders need"} confirmation",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PomegranateDark
                                )
                                val avgAccept = state.summary?.avgAcceptSeconds?.let { secs ->
                                    val mins = (secs / 60).coerceAtLeast(1)
                                    "Your avg accept time: ~$mins min"
                                } ?: "Accept before the order timer expires"
                                Text(text = avgAccept, fontSize = 11.5.sp, color = Tab5aTextSecondary)
                            }
                            Surface(color = Tab5aSurface, shape = CircleShape) {
                                Text(
                                    text = "Priority",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PomegranateRuby,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Status filter chips
            item(key = "active_chips") {
                val readyCount = state.count(OrderSection.READY)
                val onWayCount = state.count(OrderSection.ON_THE_WAY)
                val chips = buildList {
                    add(ActiveOrderFilter.ALL to state.activeCount)
                    add(ActiveOrderFilter.NEW to state.needsConfirmationCount)
                    add(ActiveOrderFilter.PREPARING to state.count(OrderSection.PREPARING))
                    if (readyCount > 0 || state.activeStatusFilter == ActiveOrderFilter.READY) {
                        add(ActiveOrderFilter.READY to readyCount)
                    }
                    if (onWayCount > 0 || state.activeStatusFilter == ActiveOrderFilter.ON_THE_WAY) {
                        add(ActiveOrderFilter.ON_THE_WAY to onWayCount)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chips.forEach { (filter, count) ->
                        val selected = state.activeStatusFilter == filter
                        Surface(
                            color = if (selected) Tab5aTextPrimary else Tab5aSurface,
                            shape = CircleShape,
                            border = if (selected) null else BorderStroke(1.dp, Tab5aBorder),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .clickable { onSelectFilter(filter) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (filter == ActiveOrderFilter.NEW) "New" else "${filter.label} ($count)",
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Tab5aSurface else Tab5aTextSecondary
                                )
                                if (filter == ActiveOrderFilter.NEW && count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = 18.dp)
                                            .height(18.dp)
                                            .clip(CircleShape)
                                            .background(PomegranateRuby)
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Tab5aSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when {
                state.isLoading && !state.hasLoaded -> {
                    item(key = "active_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PomegranateRuby)
                        }
                    }
                }

                state.error != null && state.orders.isEmpty() -> {
                    item(key = "active_error") {
                        ErrorRetryCard(message = state.error, onRetry = onRefresh)
                    }
                }

                filtered.isEmpty() -> {
                    item(key = "active_empty") {
                        EmptyOrdersCard(
                            title = if (state.orders.isEmpty()) "No active orders right now" else "No matching orders",
                            subtitle = if (state.orders.isEmpty()) {
                                "New orders will appear here automatically. Pull down to refresh anytime."
                            } else {
                                "Try clearing your search or status filter."
                            }
                        )
                    }
                }

                else -> {
                    if (needsConfirmation.isNotEmpty()) {
                        item(key = "hdr_new") {
                            Text(
                                text = "NEEDS CONFIRMATION (${needsConfirmation.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(needsConfirmation, key = { "new_${it.id}" }) { order ->
                            ActiveOrderCard(
                                order = order,
                                now = now,
                                isBusy = order.id in state.busyOrderIds,
                                onCallCustomer = { onCallCustomer(order.customerPhone) },
                                onAccept = { onAcceptClick(order) },
                                onDecline = { onDeclineClick(order) },
                                onMarkReady = { onMarkReady(order) },
                                onMarkOutForDelivery = { onMarkOutForDelivery(order) },
                                onMarkDelivered = { onMarkDelivered(order) },
                                onCancel = { onCancelClick(order) },
                                onRefused = { onRefusedClick(order) },
                                onExtendEta = { onExtendEta(order, it) }
                            )
                        }
                    }

                    if (inProgress.isNotEmpty()) {
                        item(key = "hdr_prep") {
                            Text(
                                text = "PREPARING & IN PROGRESS (${inProgress.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(inProgress, key = { "prog_${it.id}" }) { order ->
                            ActiveOrderCard(
                                order = order,
                                now = now,
                                isBusy = order.id in state.busyOrderIds,
                                onCallCustomer = { onCallCustomer(order.customerPhone) },
                                onAccept = { onAcceptClick(order) },
                                onDecline = { onDeclineClick(order) },
                                onMarkReady = { onMarkReady(order) },
                                onMarkOutForDelivery = { onMarkOutForDelivery(order) },
                                onMarkDelivered = { onMarkDelivered(order) },
                                onCancel = { onCancelClick(order) },
                                onRefused = { onRefusedClick(order) },
                                onExtendEta = { onExtendEta(order, it) }
                            )
                        }
                    }
                }
            }

            item(key = "active_spacer") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ActiveOrderCard(
    order: VendorOrderDto,
    now: Instant,
    isBusy: Boolean,
    onCallCustomer: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onMarkReady: () -> Unit,
    onMarkOutForDelivery: () -> Unit,
    onMarkDelivered: () -> Unit,
    onCancel: () -> Unit,
    onRefused: () -> Unit,
    onExtendEta: (Int) -> Unit
) {
    val timer = remember(order.status, order.acceptDeadline, order.promisedAt, now) {
        VendorOrderFormatters.timer(order, now)
    }
    val elapsed = remember(order.sentToKitchenAt, order.placedAt, now) {
        VendorOrderFormatters.elapsed(order.sentToKitchenAt ?: order.placedAt, now)
    }
    val hasOffer = remember(order.items) { order.items.any { it.isOffer } }
    val isPaid = order.paymentStatus == "PAID"
    var showOverflow by remember { mutableStateOf(false) }

    val orderCode = "#${order.orderNumber ?: "TB-${order.id}"}"
    val initials = order.customerName.trim().split(Regex("\\s+"))
        .take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifEmpty { "C" }

    val (statusLabel, statusBg, statusFg) = when (order.status) {
        "PLACED" -> if (hasOffer) Triple("Flash Deal", RosewaterWash, PomegranateDark) else Triple("Standard", Tab5aFieldBackground, Tab5aTextSecondary)
        "PREPARING" -> Triple("Preparing", TahiniIvory, PotBrown)
        "READY" -> Triple("Ready", PistachioWash, ToastedPistachio)
        "OUT_FOR_DELIVERY" -> Triple("On the way", RosewaterWash, PomegranateRuby)
        else -> Triple(order.status, Tab5aFieldBackground, Tab5aTextSecondary)
    }

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = orderCode,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )
                        Surface(color = statusBg, shape = CircleShape) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (order.status == "PLACED" && hasOffer) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_local_fire_department),
                                        contentDescription = null,
                                        tint = PomegranateRuby,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(statusLabel, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = statusFg)
                            }
                        }
                    }
                    val subtitle = buildString {
                        if (elapsed.isNotEmpty()) append(elapsed)
                        if (timer != null) {
                            if (isNotEmpty()) append(" • ")
                            append(timer.text)
                        }
                    }
                    if (subtitle.isNotEmpty()) {
                        val timerColor = when (timer?.tone) {
                            TimerTone.LATE -> Tab5aOnError
                            TimerTone.SOON -> SaffronGold
                            else -> Tab5aTextSecondary
                        }
                        Text(text = subtitle, fontSize = 11.5.sp, color = timerColor, fontWeight = FontWeight.Medium)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    val payLabel = if (isPaid) {
                        val m = when (order.paymentMethodId.lowercase(Locale.US)) {
                            "card" -> "Card"
                            "instapay" -> "InstaPay"
                            "vf" -> "VF Cash"
                            else -> "Paid"
                        }
                        "$m • ${KitchenFormatters.money(order.total)}"
                    } else {
                        "COD • ${KitchenFormatters.money(order.collectAmount ?: order.total)}"
                    }
                    Surface(
                        color = if (isPaid) PistachioWash else Tab5aFieldBackground,
                        shape = CircleShape
                    ) {
                        Text(
                            text = payLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPaid) ToastedPistachio else Tab5aTextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    if (order.status != "PLACED") {
                        Box {
                            IconButton(
                                onClick = { showOverflow = true },
                                enabled = !isBusy,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More order actions", tint = Tab5aTextSecondary)
                            }
                            DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                                if (order.status == "PREPARING" || order.status == "READY") {
                                    EXTRA_MINUTE_CHOICES.forEach { mins ->
                                        DropdownMenuItem(
                                            text = { Text("Add $mins min to ETA") },
                                            onClick = { showOverflow = false; onExtendEta(mins) }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Cancel order", color = Tab5aOnError) },
                                        onClick = { showOverflow = false; onCancel() }
                                    )
                                } else if (order.status == "OUT_FOR_DELIVERY") {
                                    DropdownMenuItem(
                                        text = { Text("Customer refused / unreachable", color = Tab5aOnError) },
                                        onClick = { showOverflow = false; onRefused() }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Progress bar for preparing/ready orders with acceptedAt & promisedAt
            if (order.status == "PREPARING" || order.status == "READY") {
                val accepted = VendorOrderFormatters.parse(order.acceptedAt)
                val promised = VendorOrderFormatters.parse(order.promisedAt)
                if (accepted != null && promised != null && promised.isAfter(accepted)) {
                    val totalSecs = Duration.between(accepted, promised).seconds.coerceAtLeast(1)
                    val doneSecs = Duration.between(accepted, now).seconds.coerceIn(0, totalSecs)
                    val progress = (doneSecs.toFloat() / totalSecs.toFloat()).coerceIn(0.05f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        color = if (now.isAfter(promised)) Tab5aOnError else PomegranateRuby,
                        trackColor = Tab5aFieldBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(CircleShape)
                    )
                }
            }

            // Customer row
            Surface(
                color = Tab5aFieldBackground,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(RosewaterWash),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(initials, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PomegranateDark)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = order.customerName.ifBlank { "Customer" },
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = PomegranateRuby, modifier = Modifier.size(13.dp))
                            Text(
                                text = VendorOrderFormatters.destination(order),
                                fontSize = 11.5.sp,
                                color = Tab5aTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (order.customerPhone.isNotBlank()) {
                        Surface(
                            color = Tab5aSurface,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Tab5aBorder),
                            modifier = Modifier.size(42.dp)
                        ) {
                            IconButton(onClick = onCallCustomer) {
                                Icon(Icons.Default.Call, contentDescription = "Call customer", tint = PomegranateRuby, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Special kitchen note
            val note = order.notes?.trim()?.takeIf { it.isNotEmpty() }
            if (note != null) {
                Surface(
                    color = TahiniIvory,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chat_bubble_outline),
                            contentDescription = null,
                            tint = SaffronGold,
                            modifier = Modifier.size(16.dp).padding(top = 2.dp)
                        )
                        Column {
                            Text(
                                text = "SPECIAL KITCHEN NOTE",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = SaffronGold
                            )
                            Text(text = "\"$note\"", fontSize = 12.sp, color = PotBrown)
                        }
                    }
                }
            }

            // Itemized dish list
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ORDER ITEMS (${order.items.size})",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = Tab5aTextSecondary
                )
                order.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 26.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Tab5aFieldBackground)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${item.quantity}x", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontSize = 13.5.sp,
                                    color = Tab5aTextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                item.optionsText?.takeIf { it.isNotBlank() }?.let { opts ->
                                    Text(opts, fontSize = 11.5.sp, color = Tab5aTextSecondary)
                                }
                                KitchenFormatters.allergens(item.allergens)?.let { all ->
                                    Text(all, fontSize = 11.sp, color = Tab5aOnError, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                        val linePrice = item.totalPrice
                        if (linePrice != null) {
                            Text(
                                text = KitchenFormatters.money(linePrice),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Tab5aBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Order Total", fontSize = 13.sp, color = Tab5aTextSecondary)
                Text(
                    text = KitchenFormatters.money(order.total),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (order.status == "PLACED") PomegranateRuby else Tab5aTextPrimary
                )
            }

            // Workflow action buttons
            when (order.status) {
                "PLACED" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDecline,
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, Tab5aOnError),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(2f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, tint = Tab5aOnError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Decline", color = Tab5aOnError, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = onAccept,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(3f)
                                .heightIn(min = 48.dp)
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(color = Tab5aSurface, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Accept Order", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                "PREPARING" -> {
                    Button(
                        onClick = onMarkReady,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ToastedPistachio),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = Tab5aSurface, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(painter = painterResource(id = R.drawable.ic_delivery_dining), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark Ready", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                "READY" -> {
                    Button(
                        onClick = onMarkOutForDelivery,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ToastedPistachio),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = Tab5aSurface, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(painter = painterResource(id = R.drawable.ic_delivery_dining), contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Out for Delivery", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                "OUT_FOR_DELIVERY" -> {
                    Button(
                        onClick = onMarkDelivered,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = ToastedPistachio),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = Tab5aSurface, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Mark Delivered", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PastOrdersTabBody(
    state: VendorOrdersUiState,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (PastOrderFilter) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onViewReceipt: (VendorOrderDto) -> Unit,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = state.isLoadingPast && state.pastHasLoaded,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxWidth()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "past_search") {
                OutlinedTextField(
                    value = state.pastSearchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search past orders or customers...", fontSize = 13.sp, color = Tab5aTextSecondary) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = PomegranateRuby, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (state.pastSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = Tab5aTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Tab5aSurface,
                        unfocusedContainerColor = Tab5aSurface,
                        focusedBorderColor = PomegranateRuby,
                        unfocusedBorderColor = Tab5aBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "past_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PastOrderFilter.entries.forEach { filter ->
                        val selected = state.pastFilter == filter
                        Surface(
                            color = if (selected) PomegranateRuby else Tab5aSurface,
                            shape = CircleShape,
                            border = if (selected) null else BorderStroke(1.dp, Tab5aBorder),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .clip(CircleShape)
                                .clickable { onSelectFilter(filter) }
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) Tab5aSurface else Tab5aTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Summary strip: Completed & Avg Rating
            item(key = "past_summary") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ToastedPistachio, modifier = Modifier.size(20.dp))
                            Column {
                                Text("COMPLETED", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
                                Text(
                                    text = "${state.pastCompletedCount} orders",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                            }
                        }
                    }
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = SaffronGold, modifier = Modifier.size(20.dp))
                            Column {
                                Text("AVG RATING", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
                                Text(
                                    text = state.pastAverageRating?.let { "★ ${String.format(Locale.US, "%.1f", it)}" } ?: "No ratings yet",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                            }
                        }
                    }
                }
            }

            when {
                state.isLoadingPast && !state.pastHasLoaded -> {
                    item(key = "past_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = PomegranateRuby)
                        }
                    }
                }

                state.pastError != null && state.pastOrders.isEmpty() -> {
                    item(key = "past_error") {
                        ErrorRetryCard(message = state.pastError, onRetry = onRefresh)
                    }
                }

                state.pastOrders.isEmpty() -> {
                    item(key = "past_empty") {
                        EmptyOrdersCard(
                            title = "No past orders found",
                            subtitle = "Completed and cancelled orders will appear here."
                        )
                    }
                }

                else -> {
                    items(state.pastOrders, key = { "past_${it.id}" }) { order ->
                        PastOrderCard(order = order, onViewReceipt = { onViewReceipt(order) })
                    }
                    if (state.pastHasNext) {
                        item(key = "past_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadMore,
                                    enabled = !state.isLoadingMorePast,
                                    shape = CircleShape
                                ) {
                                    Text(if (state.isLoadingMorePast) "Loading..." else "Load more")
                                }
                            }
                        }
                    }
                }
            }

            item(key = "past_spacer") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PastOrderCard(order: VendorOrderDto, onViewReceipt: () -> Unit) {
    val isDelivered = order.status == "DELIVERED"
    val (badgeLabel, badgeBg, badgeFg) = when (order.status) {
        "DELIVERED" -> Triple("Delivered", PistachioWash, ToastedPistachio)
        "REJECTED" -> Triple("Declined", Tab5aErrorContainer, Tab5aOnError)
        "EXPIRED" -> Triple("Expired", TahiniIvory, PotBrown)
        "REFUSED" -> Triple("Refused", Tab5aErrorContainer, Tab5aOnError)
        else -> Triple("Cancelled", Tab5aErrorContainer, Tab5aOnError)
    }
    val dateLabel = remember(order.deliveredAt, order.placedAt, order.sentToKitchenAt) {
        formatOrderDate(order.deliveredAt ?: order.placedAt ?: order.sentToKitchenAt)
    }
    val itemSummary = remember(order.items) {
        val count = order.items.sumOf { it.quantity }
        val names = order.items.joinToString(", ") { it.name }
        "$count ${if (count == 1) "item" else "items"}: $names"
    }
    val paymentText = if (order.paymentStatus == "PAID") {
        when (order.paymentMethodId.lowercase(Locale.US)) {
            "card" -> "Paid (Card)"
            "instapay" -> "Paid (InstaPay)"
            "vf" -> "Paid (VF Cash)"
            else -> "Paid"
        }
    } else "COD"

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "#${order.orderNumber ?: "TB-${order.id}"}",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Surface(color = badgeBg, shape = CircleShape) {
                        Text(
                            text = badgeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (dateLabel.isNotEmpty()) {
                    Text(dateLabel, fontSize = 11.5.sp, color = Tab5aTextSecondary)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = listOfNotNull(
                        order.customerName.ifBlank { "Customer" },
                        order.address.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = itemSummary,
                    fontSize = 12.sp,
                    color = Tab5aTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = Tab5aBorder.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isDelivered) {
                    val reasonText = order.reasonNote?.takeIf { it.isNotBlank() }
                        ?: order.reasonCode?.lowercase(Locale.US)?.replace('_', ' ')
                            ?.replaceFirstChar { it.titlecase(Locale.US) }
                        ?: "Order did not complete"
                    Text(
                        text = reasonText,
                        fontSize = 11.5.sp,
                        color = Tab5aOnError,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Text(
                        text = "${KitchenFormatters.money(order.total)} • $paymentText",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    order.rating?.let { rating ->
                        Surface(color = TahiniIvory, shape = CircleShape) {
                            Text(
                                text = "★ ${String.format(Locale.US, "%.1f", rating)}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PotBrown,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "View Receipt",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PomegranateRuby,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onViewReceipt)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OrderReceiptSheet(order: VendorOrderDto, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Tab5aSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Receipt #${order.orderNumber ?: "TB-${order.id}"}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Text(order.status.replace('_', ' '), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PomegranateRuby)
            }
            Text(
                text = listOfNotNull(
                    order.customerName.ifBlank { "Customer" },
                    order.address.takeIf { it.isNotBlank() },
                    order.buildingFloor?.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                fontSize = 13.sp,
                color = Tab5aTextSecondary
            )
            HorizontalDivider(color = Tab5aBorder)
            order.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.quantity}x ${item.name}", fontSize = 13.5.sp, color = Tab5aTextPrimary, fontWeight = FontWeight.Medium)
                        item.optionsText?.takeIf { it.isNotBlank() }?.let {
                            Text(it, fontSize = 11.5.sp, color = Tab5aTextSecondary)
                        }
                    }
                    item.totalPrice?.let {
                        Text(KitchenFormatters.money(it), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
                    }
                }
            }
            HorizontalDivider(color = Tab5aBorder)
            ReceiptRow("Subtotal", KitchenFormatters.money(order.subtotal))
            ReceiptRow("Delivery Fee", KitchenFormatters.money(order.deliveryFee))
            ReceiptRow("Total", KitchenFormatters.money(order.total), bold = true)
            ReceiptRow("Payment", VendorOrderFormatters.payment(order))
            if (!order.reasonCode.isNullOrBlank() || !order.reasonNote.isNullOrBlank()) {
                ReceiptRow("Reason", order.reasonNote ?: order.reasonCode.orEmpty())
            }
        }
    }
}

@Composable
private fun ReceiptRow(label: String, value: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = if (bold) Tab5aTextPrimary else Tab5aTextSecondary, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, fontSize = 13.sp, color = Tab5aTextPrimary, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun AcceptOrderDialog(
    order: VendorOrderDto,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var minutes by remember(order.id) { mutableIntStateOf((order.defaultPrepTimeMinutes ?: 30).coerceIn(5, 600)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tab5aSurface,
        title = { Text("Accept #${order.orderNumber ?: "TB-${order.id}"}", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Estimated preparation time", fontSize = 13.sp, color = Tab5aTextSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = { minutes = (minutes - 5).coerceAtLeast(5) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("−5", fontWeight = FontWeight.Bold) }
                    Text("$minutes min", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = PomegranateRuby)
                    OutlinedButton(
                        onClick = { minutes = (minutes + 5).coerceAtMost(600) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) { Text("+5", fontWeight = FontWeight.Bold) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(minutes) },
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)
            ) { Text("Accept Order", color = Tab5aSurface) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Tab5aTextSecondary) }
        }
    )
}

@Composable
private fun OrderReasonDialog(
    title: String,
    options: List<ReasonOption>,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (ReasonOption, String?) -> Unit
) {
    var selected by remember { mutableStateOf(options.first()) }
    var note by remember { mutableStateOf("") }
    val canConfirm = !selected.needsNote || note.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tab5aSurface,
        title = { Text(title, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selected = option }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == option,
                            onClick = { selected = option },
                            colors = RadioButtonDefaults.colors(selectedColor = PomegranateRuby)
                        )
                        Text(option.label, fontSize = 13.5.sp, color = Tab5aTextPrimary)
                    }
                }
                if (selected.needsNote) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 500) note = it },
                        label = { Text("Reason note *") },
                        singleLine = false,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canConfirm,
                onClick = { onConfirm(selected, note.trim().takeIf { it.isNotEmpty() }) },
                colors = ButtonDefaults.buttonColors(containerColor = Tab5aOnError)
            ) { Text(confirmLabel, color = Tab5aSurface) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Keep Order", color = Tab5aTextSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveOrdersTuneSheet(
    fulfillment: String?,
    payment: String?,
    onDismiss: () -> Unit,
    onApply: (String?, String?) -> Unit
) {
    var chosenFulfillment by remember { mutableStateOf(fulfillment) }
    var chosenPayment by remember { mutableStateOf(payment) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Tab5aSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Filter Active Orders", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            Text("Fulfillment", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(null to "All", "DELIVERY" to "Delivery", "PICKUP" to "Pickup", "MEETING_POINT" to "Meeting Point").forEach { (key, label) ->
                    FilterChip(selected = chosenFulfillment == key, onClick = { chosenFulfillment = key }, label = { Text(label) })
                }
            }
            Text("Payment", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "All", "COD" to "Cash (COD)", "ONLINE" to "Paid Online").forEach { (key, label) ->
                    FilterChip(selected = chosenPayment == key, onClick = { chosenPayment = key }, label = { Text(label) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onApply(null, null) }, shape = CircleShape, modifier = Modifier.weight(1f)) {
                    Text("Reset")
                }
                Button(
                    onClick = { onApply(chosenFulfillment, chosenPayment) },
                    colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) { Text("Apply") }
            }
        }
    }
}

@Composable
private fun ErrorRetryCard(message: String, onRetry: () -> Unit) {
    Surface(color = Tab5aErrorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(message, color = Tab5aOnError, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                shape = CircleShape
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmptyOrdersCard(title: String, subtitle: String) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            Text(subtitle, fontSize = 13.sp, color = Tab5aTextSecondary)
        }
    }
}

private fun formatOrderDate(iso: String?): String {
    val instant = VendorOrderFormatters.parse(iso) ?: return ""
    val zone = ZoneId.of("Africa/Cairo")
    val zdt = instant.atZone(zone)
    val today = LocalDate.now(zone)
    val time = DateTimeFormatter.ofPattern("h:mm a", Locale.US).format(zdt)
    return when (zdt.toLocalDate()) {
        today -> "Today, $time"
        today.minusDays(1) -> "Yesterday, $time"
        else -> "${DateTimeFormatter.ofPattern("MMM d", Locale.US).format(zdt)}, $time"
    }
}
