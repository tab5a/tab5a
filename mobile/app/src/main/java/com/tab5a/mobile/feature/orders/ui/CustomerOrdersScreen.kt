package com.tab5a.mobile.feature.orders.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CustomerOrderSummaryDto
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.feature.orders.CustomerOrderFormatters
import com.tab5a.mobile.feature.orders.CustomerOrdersViewModel
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio

/** The customer's Orders tab (ORD-05, TAB-324): active orders on top, then past ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerOrdersScreen(
    viewModel: CustomerOrdersViewModel,
    onOpenOrder: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.load() }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier.fillMaxSize()
    ) {
        if (state.isLoading && !state.hasLoaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PomegranateRuby)
            }
            return@PullToRefreshBox
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.error?.let { message ->
                item {
                    Surface(color = Tab5aErrorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(message, modifier = Modifier.padding(14.dp), color = Tab5aOnError, fontSize = 14.sp)
                    }
                }
            }
            if (state.hasLoaded && state.orders.isEmpty() && state.error == null) {
                item {
                    Text(
                        "No orders yet. Your orders will show up here once you place one.",
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                        color = Tab5aTextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
            if (state.active.isNotEmpty()) {
                item { SectionTitle("Active") }
                items(state.active, key = { it.id }) { order -> OrderRow(order, onClick = { onOpenOrder(order.id) }) }
            }
            if (state.past.isNotEmpty()) {
                item { SectionTitle("Past orders") }
                items(state.past, key = { it.id }) { order -> OrderRow(order, onClick = { onOpenOrder(order.id) }) }
            }
            if (state.hasMore) {
                item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (state.isLoadingMore) {
                            CircularProgressIndicator(color = PomegranateRuby)
                        } else {
                            TextButton(onClick = viewModel::loadMore) { Text("Show more", color = PomegranateRuby) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(top = 8.dp),
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = Tab5aTextPrimary
    )
}

@Composable
private fun OrderRow(order: CustomerOrderSummaryDto, onClick: () -> Unit) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, Tab5aBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    order.kitchenName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(KitchenFormatters.money(order.total), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
            }
            Text(
                CustomerOrderFormatters.listStatus(order),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (order.active) ToastedPistachio else Tab5aTextSecondary
            )
            Text(
                "#${order.id} · ${order.itemCount} item${if (order.itemCount == 1) "" else "s"} · ${CustomerOrderFormatters.date(order.placedAt)}",
                fontSize = 12.sp,
                color = Tab5aTextSecondary
            )
        }
    }
}
