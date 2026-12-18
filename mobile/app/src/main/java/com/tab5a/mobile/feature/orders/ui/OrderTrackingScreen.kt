package com.tab5a.mobile.feature.orders.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CustomerOrderDetailDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.orders.CustomerOrderFormatters
import com.tab5a.mobile.feature.orders.OrderTrackingViewModel
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio
import kotlinx.coroutines.delay

/** The customer's order tracking screen (ORD-05, TAB-325). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderTrackingScreen(
    viewModel: OrderTrackingViewModel,
    orderId: Long,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(orderId) { viewModel.open(orderId) }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearMessage()
        }
    }
    // ticks the cancel countdown, on the server's clock
    val now by produceState(viewModel.serverNow(), state.serverOffset) {
        while (true) {
            value = viewModel.serverNow()
            delay(1_000)
        }
    }
    var confirmCancel by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(Tab5aBackground)) {
        Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Tab5aTextPrimary)
                }
                Text("Order #$orderId", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.weight(1f)
        ) {
            val order = state.order
            when {
                order == null && state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PomegranateRuby)
                }
                order == null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
                    item { Notice(state.error ?: "Couldn't load your order.", isError = true) }
                }
                else -> TrackingContent(
                    order = order,
                    cancelLabel = CustomerOrderFormatters.cancelLabel(order, now),
                    isCancelling = state.isCancelling,
                    now = now,
                    onCancel = { confirmCancel = true }
                )
            }
        }
    }

    if (confirmCancel) {
        AlertDialog(
            onDismissRequest = { confirmCancel = false },
            title = { Text("Cancel this order?") },
            text = { Text("The kitchen hasn't seen it yet. If you paid online, the money goes back to you.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmCancel = false
                    viewModel.cancel()
                }) { Text("Cancel order", color = PomegranateRuby) }
            },
            dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Keep it") } }
        )
    }
}

@Composable
private fun TrackingContent(
    order: CustomerOrderDetailDto,
    cancelLabel: String?,
    isCancelling: Boolean,
    now: java.time.Instant,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(order.kitchenName, fontSize = 14.sp, color = Tab5aTextSecondary)
                Text(
                    CustomerOrderFormatters.headline(order, now),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                CustomerOrderFormatters.reason(order)?.let { Text(it, fontSize = 14.sp, color = Tab5aOnError) }
                CustomerOrderFormatters.refund(order)?.let {
                    Text(it, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ToastedPistachio)
                }
            }
        }

        if (cancelLabel != null || isCancelling) {
            item {
                OutlinedButton(onClick = onCancel, enabled = !isCancelling, modifier = Modifier.fillMaxWidth()) {
                    if (isCancelling) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PomegranateRuby)
                    } else {
                        Text(cancelLabel.orEmpty(), color = PomegranateRuby, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item { Timeline(order) }

        order.kitchenPhone?.let { phone ->
            item {
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call the kitchen · $phone")
                }
            }
        }

        item {
            Card {
                Text("Your order", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                order.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${item.quantity} × ${item.name}", fontSize = 14.sp, color = Tab5aTextPrimary)
                            item.optionsText?.let { Text(it, fontSize = 12.sp, color = Tab5aTextSecondary) }
                        }
                        Text(KitchenFormatters.money(item.totalPrice), fontSize = 14.sp, color = Tab5aTextPrimary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                TotalRow("Subtotal", order.subtotal)
                TotalRow("Delivery", order.deliveryFee)
                TotalRow("Total", order.total, bold = true)
            }
        }

        item {
            Card {
                Text("Delivering to", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text(
                    listOfNotNull(order.address, order.buildingFloor).joinToString(", "),
                    fontSize = 14.sp,
                    color = Tab5aTextSecondary
                )
                order.notes?.takeIf { it.isNotBlank() }?.let { Text("Note: $it", fontSize = 13.sp, color = Tab5aTextSecondary) }
            }
        }
    }
}

@Composable
private fun Timeline(order: CustomerOrderDetailDto) {
    Card {
        CustomerOrderFormatters.timeline(order).forEach { step ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(if (step.reached) ToastedPistachio else Tab5aBorder)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    step.label,
                    fontSize = 14.sp,
                    fontWeight = if (step.reached) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (step.reached) Tab5aTextPrimary else Tab5aTextSecondary,
                    modifier = Modifier.weight(1f)
                )
                step.at?.let { Text(it, fontSize = 12.sp, color = Tab5aTextSecondary) }
            }
        }
    }
}

@Composable
private fun TotalRow(label: String, amount: Double, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = 2.dp)) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, color = Tab5aTextSecondary,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(KitchenFormatters.money(amount), fontSize = 14.sp, color = Tab5aTextPrimary,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().border(1.dp, Tab5aBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun Notice(text: String, isError: Boolean) {
    Surface(
        color = if (isError) Tab5aErrorContainer else Tab5aSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, modifier = Modifier.padding(14.dp), color = if (isError) Tab5aOnError else Tab5aTextSecondary, fontSize = 14.sp)
    }
}
