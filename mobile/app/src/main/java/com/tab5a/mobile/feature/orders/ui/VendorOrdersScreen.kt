package com.tab5a.mobile.feature.orders.ui

import android.content.Intent
import android.widget.Toast
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.VendorKitchenAvailabilityDto
import com.tab5a.mobile.core.network.VendorOrderDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.orders.AvailabilityChoice
import com.tab5a.mobile.feature.orders.OrderSection
import com.tab5a.mobile.feature.orders.EXTRA_MINUTE_CHOICES
import com.tab5a.mobile.feature.orders.OrderReasons
import com.tab5a.mobile.feature.orders.ReasonOption
import com.tab5a.mobile.feature.orders.TimerTone
import com.tab5a.mobile.feature.orders.VendorOrderFormatters
import com.tab5a.mobile.feature.orders.VendorOrdersViewModel
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.SaffronGold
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
import java.time.Instant

/**
 * The vendor's live order queue (ORD-02, TAB-315) with their Open / Busy / Closed switch in the header
 * (ORD-01, TAB-312). New orders get Accept / Reject (ORD-03, TAB-318); ORD-04 adds the later steps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorOrdersScreen(viewModel: VendorOrdersViewModel) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.load() }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }

    var accepting by remember { mutableStateOf<VendorOrderDto?>(null) }
    var asking by remember { mutableStateOf<ReasonAsk?>(null) }
    accepting?.let { order ->
        AcceptSheet(
            order = order,
            onDismiss = { accepting = null },
            onAccept = { prep ->
                accepting = null
                viewModel.accept(order.id, prep)
            }
        )
    }
    asking?.let { ask ->
        ReasonDialog(
            ask = ask,
            onDismiss = { asking = null },
            onConfirm = { reason, note ->
                asking = null
                when (ask.kind) {
                    ReasonKind.REJECT -> viewModel.reject(ask.order.id, reason, note)
                    ReasonKind.CANCEL -> viewModel.cancel(ask.order.id, reason, note)
                    ReasonKind.REFUSED -> viewModel.markRefused(ask.order.id, reason, note)
                }
            }
        )
    }

    // one clock for every timer on the screen
    val now by produceState(Instant.now()) {
        while (true) {
            delay(1_000)
            value = Instant.now()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        OrdersHeader(
            availability = state.availability,
            isUpdating = state.isUpdatingAvailability,
            error = state.availabilityError,
            onChoose = viewModel::setAvailability
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OrderSection.entries.forEach { section ->
                SectionPill(
                    label = "${section.label} (${state.count(section)})",
                    selected = state.selectedSection == section,
                    onClick = { viewModel.selectSection(section) }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.weight(1f)
        ) {
            val orders = state.ordersIn(state.selectedSection)
            when {
                state.isLoading && !state.hasLoaded -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PomegranateRuby)
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    state.error?.let { message ->
                        item { MessageCard(message, isError = true) }
                    }
                    if (orders.isEmpty() && state.error == null) {
                        item { MessageCard(emptyText(state.selectedSection), isError = false) }
                    }
                    items(orders, key = { it.id }) { order ->
                        val busy = order.id in state.busyOrderIds
                        OrderCard(order = order, now = now) {
                            when (order.status) {
                                "PLACED" -> NewOrderActions(
                                    busy = busy,
                                    onAccept = { accepting = order },
                                    onReject = { asking = ReasonAsk(order, ReasonKind.REJECT) }
                                )
                                "PREPARING" -> ProgressActions(
                                    label = "Mark ready",
                                    busy = busy,
                                    onPrimary = { viewModel.markReady(order.id) },
                                    onAddTime = { viewModel.extendEta(order.id, it) },
                                    onCancel = { asking = ReasonAsk(order, ReasonKind.CANCEL) }
                                )
                                "READY" -> ProgressActions(
                                    label = "Out for delivery",
                                    busy = busy,
                                    onPrimary = { viewModel.markOutForDelivery(order.id) },
                                    onAddTime = { viewModel.extendEta(order.id, it) },
                                    onCancel = { asking = ReasonAsk(order, ReasonKind.CANCEL) }
                                )
                                "OUT_FOR_DELIVERY" -> ProgressActions(
                                    label = "Delivered",
                                    busy = busy,
                                    onPrimary = { viewModel.markDelivered(order.id) },
                                    onRefused = { asking = ReasonAsk(order, ReasonKind.REFUSED) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun emptyText(section: OrderSection): String = when (section) {
    OrderSection.NEW -> "No new orders right now. They'll show up here when customers order."
    OrderSection.PREPARING -> "Nothing being prepared."
    OrderSection.READY -> "Nothing waiting to go out."
    OrderSection.ON_THE_WAY -> "Nothing on the way."
}

@Composable
private fun OrdersHeader(
    availability: VendorKitchenAvailabilityDto?,
    isUpdating: Boolean,
    error: String?,
    onChoose: (AvailabilityChoice) -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }

    Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Orders",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Box {
                    StatusChip(
                        status = availability?.effectiveStatus,
                        isUpdating = isUpdating,
                        onClick = { menuOpen = true }
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        AvailabilityChoice.entries.forEach { choice ->
                            DropdownMenuItem(
                                text = { Text(choice.label) },
                                onClick = {
                                    menuOpen = false
                                    if (choice == AvailabilityChoice.CLOSED) confirmClose = true else onChoose(choice)
                                }
                            )
                        }
                    }
                }
            }
            val detail = error ?: availability?.let { VendorOrderFormatters.availability(it) }
            if (detail != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = detail,
                    fontSize = 13.sp,
                    color = if (error != null) Tab5aOnError else Tab5aTextSecondary
                )
            }
        }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Close your kitchen?") },
            text = { Text("Customers won't be able to order until you open again. Orders you already have stay here.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClose = false
                    onChoose(AvailabilityChoice.CLOSED)
                }) { Text("Close kitchen", color = PomegranateRuby) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClose = false }) { Text("Keep open") }
            }
        )
    }
}

@Composable
private fun StatusChip(status: String?, isUpdating: Boolean, onClick: () -> Unit) {
    val (label, dot) = when (status) {
        "OPEN" -> "Open" to ToastedPistachio
        "BUSY" -> "Busy" to SaffronGold
        "CLOSED" -> "Closed" to PomegranateRuby
        else -> "Status" to Tab5aTextSecondary
    }
    Surface(
        color = Tab5aFieldBackground,
        shape = CircleShape,
        modifier = Modifier.clip(CircleShape).clickable(enabled = !isUpdating, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isUpdating) {
                CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 2.dp, color = dot)
            } else {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
            }
            Spacer(Modifier.width(6.dp))
            Text("$label ▾", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
        }
    }
}

@Composable
private fun SectionPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) PomegranateRuby else Tab5aSurface,
        shape = CircleShape,
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, if (selected) PomegranateRuby else Tab5aBorder, CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Tab5aSurface else Tab5aTextSecondary
        )
    }
}

@Composable
private fun MessageCard(text: String, isError: Boolean) {
    Surface(
        color = if (isError) Tab5aErrorContainer else Tab5aSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(16.dp),
            fontSize = 14.sp,
            color = if (isError) Tab5aOnError else Tab5aTextSecondary
        )
    }
}

@Composable
private fun OrderCard(order: VendorOrderDto, now: Instant, actions: @Composable () -> Unit) {
    val context = LocalContext.current
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Tab5aBorder, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("#${order.id}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Spacer(Modifier.weight(1f))
                Text(VendorOrderFormatters.elapsed(order.sentToKitchenAt, now), fontSize = 12.sp, color = Tab5aTextSecondary)
            }

            VendorOrderFormatters.timer(order, now)?.let { timer ->
                val (bg, fg) = when (timer.tone) {
                    TimerTone.NORMAL -> PistachioWash to ToastedPistachio
                    TimerTone.SOON -> TahiniIvory to Color(0xFF92400E)
                    TimerTone.LATE -> Tab5aErrorContainer to Tab5aOnError
                }
                Surface(color = bg, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        timer.text,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fg
                    )
                }
            }

            order.items.forEach { item ->
                Column {
                    Text(
                        VendorOrderFormatters.itemLine(item.quantity, item.name),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    item.optionsText?.let { Text(it, fontSize = 13.sp, color = Tab5aTextSecondary) }
                    KitchenFormatters.allergens(item.allergens)?.let {
                        Text("⚠ $it", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Tab5aOnError)
                    }
                }
            }

            order.notes?.takeIf { it.isNotBlank() }?.let { note ->
                Surface(color = TahiniIvory, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Note: $note",
                        modifier = Modifier.padding(10.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Tab5aTextSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(VendorOrderFormatters.destination(order), fontSize = 13.sp, color = Tab5aTextSecondary)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(order.customerName, fontSize = 14.sp, color = Tab5aTextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${order.customerPhone}")))
                }) {
                    Icon(Icons.Default.Phone, contentDescription = "Call ${order.customerName}", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(order.customerPhone, fontSize = 13.sp)
                }
            }

            Text(
                VendorOrderFormatters.payment(order),
                fontSize = 14.sp,
                fontWeight = if (order.collectAmount != null) FontWeight.Bold else FontWeight.Normal,
                color = Tab5aTextPrimary
            )

            actions()
        }
    }
}

@Composable
private fun NewOrderActions(busy: Boolean, onAccept: () -> Unit, onReject: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onReject, enabled = !busy, modifier = Modifier.weight(1f)) {
            Text("Reject", color = if (busy) Tab5aTextSecondary else PomegranateRuby)
        }
        Button(
            onClick = onAccept,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
            modifier = Modifier.weight(1f)
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Tab5aSurface)
            } else {
                Text("Accept")
            }
        }
    }
}

/** ORD-03: the prep time, pre-filled with the kitchen's usual one, in 5-minute steps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AcceptSheet(order: VendorOrderDto, onDismiss: () -> Unit, onAccept: (Int) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var prep by remember(order.id) {
        mutableStateOf((order.defaultPrepTimeMinutes ?: DEFAULT_PREP).coerceIn(MIN_PREP, MAX_PREP))
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tab5aSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Accept order #${order.id}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            Text("How long will it take to prepare?", fontSize = 14.sp, color = Tab5aTextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                OutlinedButton(onClick = { prep = (prep - STEP).coerceAtLeast(MIN_PREP) }, enabled = prep > MIN_PREP) {
                    Text("−", fontSize = 20.sp)
                }
                Text(
                    "$prep min",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                OutlinedButton(onClick = { prep = (prep + STEP).coerceAtMost(MAX_PREP) }, enabled = prep < MAX_PREP) {
                    Text("+", fontSize = 20.sp)
                }
            }
            Text(
                "The customer sees this plus the delivery time.",
                fontSize = 12.sp,
                color = Tab5aTextSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Button(
                onClick = { onAccept(prep) },
                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Accept · $prep min", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * ORD-04: the one-tap next step, with the rarer actions in a ⋮ menu: add time and cancel while in the kitchen,
 * refused while on the way.
 */
@Composable
private fun ProgressActions(
    label: String,
    busy: Boolean,
    onPrimary: () -> Unit,
    onAddTime: ((Int) -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    onRefused: (() -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onPrimary,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
            modifier = Modifier.weight(1f)
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Tab5aSurface)
            } else {
                Text(label)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }, enabled = !busy) {
                Icon(Icons.Default.MoreVert, contentDescription = "More actions", tint = Tab5aTextSecondary)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                onAddTime?.let { addTime ->
                    EXTRA_MINUTE_CHOICES.forEach { minutes ->
                        DropdownMenuItem(
                            text = { Text("Add $minutes min") },
                            onClick = {
                                menuOpen = false
                                addTime(minutes)
                            }
                        )
                    }
                }
                onCancel?.let { cancel ->
                    DropdownMenuItem(
                        text = { Text("Cancel order", color = PomegranateRuby) },
                        onClick = {
                            menuOpen = false
                            cancel()
                        }
                    )
                }
                onRefused?.let { refused ->
                    DropdownMenuItem(
                        text = { Text("Customer refused / unreachable", color = PomegranateRuby) },
                        onClick = {
                            menuOpen = false
                            refused()
                        }
                    )
                }
            }
        }
    }
}

/** Which reason dialog is open and for what order. */
private data class ReasonAsk(val order: VendorOrderDto, val kind: ReasonKind)

private enum class ReasonKind(
    val title: String,
    val subtitle: String,
    val confirm: String,
    val keep: String,
    val reasons: List<ReasonOption>
) {
    REJECT("Reject order", "The customer will see the reason.", "Reject order", "Keep it", OrderReasons.REJECT),
    CANCEL(
        "Cancel order", "The customer is told, and an online payment is refunded in full.",
        "Cancel order", "Keep it", OrderReasons.CANCEL
    ),
    REFUSED(
        "Delivery didn't go through", "The order is closed and kept with this reason.",
        "Mark as refused", "Go back", OrderReasons.REFUSED
    )
}

/** Reject (ORD-03), cancel and refused (ORD-04): a reason is required; Other needs a note. */
@Composable
private fun ReasonDialog(
    ask: ReasonAsk,
    onDismiss: () -> Unit,
    onConfirm: (ReasonOption, String?) -> Unit
) {
    var reason by remember(ask) { mutableStateOf<ReasonOption?>(null) }
    var note by remember(ask) { mutableStateOf("") }
    val canConfirm = reason?.let { !it.needsNote || note.isNotBlank() } ?: false

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${ask.kind.title} #${ask.order.id}?") },
        text = {
            Column {
                Text(ask.kind.subtitle, fontSize = 13.sp, color = Tab5aTextSecondary)
                Spacer(Modifier.height(8.dp))
                ask.kind.reasons.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { reason = option },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = reason == option, onClick = { reason = option })
                        Text(option.label, fontSize = 14.sp, color = Tab5aTextPrimary)
                    }
                }
                if (reason?.needsNote == true) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(MAX_NOTE) },
                        label = { Text("Tell the customer why") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { reason?.let { onConfirm(it, note) } }, enabled = canConfirm) {
                Text(ask.kind.confirm, color = if (canConfirm) PomegranateRuby else Tab5aTextSecondary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(ask.kind.keep) }
        }
    )
}

private const val DEFAULT_PREP = 30
private const val MIN_PREP = 5
private const val MAX_PREP = 600
private const val STEP = 5
private const val MAX_NOTE = 500
