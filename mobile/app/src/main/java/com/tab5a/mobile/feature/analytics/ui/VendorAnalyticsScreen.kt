package com.tab5a.mobile.feature.analytics.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.DishSelloutDurationDto
import com.tab5a.mobile.feature.analytics.AnalyticsPanelState
import com.tab5a.mobile.feature.analytics.VendorAnalyticsViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import java.util.Locale

private val AnalyticsBackground = Color(0xFFFAF8F5)
private val AnalyticsBorder = Color(0xFFECE6DF)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorAnalyticsScreen(
    viewModel: VendorAnalyticsViewModel,
    onBackClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.loadSelloutDurations()
        viewModel.loadCancellationAnalytics()
        viewModel.loadRepeatCustomerRate()
        viewModel.loadDishSalesRanking()
        viewModel.loadNewVsReturningCustomers()
        viewModel.loadFulfillmentRevenue()
        viewModel.loadOrderTiming()
        viewModel.loadAverageOrderValue()
        viewModel.loadRevenueOverTime()
    }

    Scaffold(
        containerColor = AnalyticsBackground,
        topBar = {
            TopAppBar(
                title = { Text("Vendor Analytics", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    "See how your dishes and orders are performing.",
                    color = Tab5aTextSecondary,
                    fontSize = 14.sp
                )
            }
            item {
                SelloutDurationWidget(
                    state = state.selloutDuration,
                    onPeriodChange = viewModel::loadSelloutDurations,
                    onRetry = { viewModel.loadSelloutDurations(state.selloutDuration.periodDays) }
                )
            }
            item {
                CancellationAnalyticsWidget(
                    state = state.cancellations,
                    onPeriodChange = viewModel::loadCancellationAnalytics,
                    onRetry = { viewModel.loadCancellationAnalytics(state.cancellations.periodDays) }
                )
            }
            item {
                RepeatCustomerRateWidget(
                    state = state.repeatCustomerRate,
                    onPeriodChange = viewModel::loadRepeatCustomerRate,
                    onRetry = { viewModel.loadRepeatCustomerRate(state.repeatCustomerRate.periodDays) }
                )
            }
            item {
                DishSalesRankingWidget(
                    state = state.dishRankings,
                    onPeriodChange = viewModel::loadDishSalesRanking,
                    onRetry = { viewModel.loadDishSalesRanking(state.dishRankings.periodDays) }
                )
            }
            item {
                NewReturningCustomersWidget(
                    state = state.newReturningCustomers,
                    onPeriodChange = viewModel::loadNewVsReturningCustomers,
                    onRetry = { viewModel.loadNewVsReturningCustomers(state.newReturningCustomers.periodDays) }
                )
            }
            item {
                FulfillmentRevenueWidget(
                    state = state.fulfillmentRevenue,
                    onPeriodChange = viewModel::loadFulfillmentRevenue,
                    onRetry = { viewModel.loadFulfillmentRevenue(state.fulfillmentRevenue.periodDays) }
                )
            }
            item {
                OrderTimingWidget(
                    state = state.orderTiming,
                    onPeriodChange = viewModel::loadOrderTiming,
                    onRetry = { viewModel.loadOrderTiming(state.orderTiming.periodDays) }
                )
            }
            item {
                AverageOrderValueWidget(
                    state = state.averageOrderValue,
                    onPeriodChange = viewModel::loadAverageOrderValue,
                    onRetry = { viewModel.loadAverageOrderValue(state.averageOrderValue.periodDays) }
                )
            }
            item {
                RevenueOverTimeWidget(
                    state = state.revenueOverTime,
                    granularity = state.revenueGranularity,
                    onPeriodChange = { viewModel.loadRevenueOverTime(it, state.revenueGranularity) },
                    onGranularityChange = { viewModel.loadRevenueOverTime(state.revenueOverTime.periodDays, it) },
                    onRetry = { viewModel.loadRevenueOverTime(state.revenueOverTime.periodDays, state.revenueGranularity) }
                )
            }
        }
    }
}

@Composable
private fun AverageOrderValueWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.AverageOrderValueTrendResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Average order value trend", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text(
                    "${state.data?.aggregation?.lowercase(Locale.US) ?: if (state.periodDays == 7) "daily" else "weekly"} averages for completed orders.",
                    fontSize = 12.sp,
                    color = Tab5aTextSecondary
                )
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Color(0xFFB42318), fontSize = 13.sp)
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Retry", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.data == null || state.data.buckets.none { it.averageOrderValue != null } -> Text(
                    "No completed orders are available for this period yet.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                else -> {
                    val buckets = state.data.buckets
                    val values = buckets.map { it.averageOrderValue }
                    val presentValues = values.filterNotNull()
                    val minimum = presentValues.minOrNull() ?: 0.0
                    val maximum = presentValues.maxOrNull() ?: 0.0
                    Text(
                        "EGP ${String.format(Locale.US, "%.2f", minimum)} – EGP ${String.format(Locale.US, "%.2f", maximum)}",
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary
                    )
                    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                        val top = 12f
                        val bottom = size.height - 12f
                        val left = 8f
                        val right = size.width - 8f
                        val plotHeight = bottom - top
                        val valueRange = maximum - minimum
                        for (line in 0..2) {
                            val y = top + plotHeight * line / 2f
                            drawLine(AnalyticsBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
                        }
                        val points = values.mapIndexedNotNull { index, value ->
                            value?.let {
                                val x = if (values.size <= 1) (left + right) / 2f
                                else left + (right - left) * index / (values.size - 1)
                                val normalized = if (valueRange == 0.0) 0.5 else (it - minimum) / valueRange
                                index to Offset(x, bottom - (normalized * plotHeight).toFloat())
                            }
                        }.toMap()
                        values.indices.forEach { index ->
                            val start = points[index]
                            val end = points[index + 1]
                            if (start != null && end != null) drawLine(HarissaRed, start, end, strokeWidth = 4f)
                        }
                        points.values.forEach { drawCircle(HarissaRed, radius = 5f, center = it) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        buckets.forEach { bucket ->
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(bucket.label, fontSize = 8.sp, color = Tab5aTextSecondary, maxLines = 1)
                                Text(
                                    bucket.averageOrderValue?.let { String.format(Locale.US, "%.0f", it) } ?: "—",
                                    fontSize = 9.sp,
                                    color = Tab5aTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                                Text("${bucket.orderCount} orders", fontSize = 7.sp, color = Tab5aTextSecondary, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueOverTimeWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.RevenueOverTimeResponseDto>,
    granularity: String,
    onPeriodChange: (Int) -> Unit,
    onGranularityChange: (String) -> Unit,
    onRetry: () -> Unit
) {
    AnalyticsCard("Revenue over time", "Completed orders only") {
        PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("DAILY", "WEEKLY", "MONTHLY").forEach { option ->
                FilterChip(granularity == option, onClick = { onGranularityChange(option) }, enabled = !state.isLoading,
                    label = { Text(option.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }) })
            }
        }
        when {
            state.isLoading -> AnalyticsLoading()
            state.errorMessage != null -> AnalyticsError(state.errorMessage, onRetry)
            state.data == null || state.data.orderCount == 0L -> AnalyticsEmpty("No completed orders are available for this period yet.")
            else -> {
                Text("EGP ${String.format(Locale.US, "%.2f", state.data.totalRevenue)} total",
                    color = HarissaRed, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                AnalyticsLineChart(state.data.buckets.map { it.revenue })
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    state.data.buckets.firstOrNull()?.let { Text(it.label, fontSize = 9.sp, color = Tab5aTextSecondary) }
                    state.data.buckets.lastOrNull()?.let { Text(it.label, fontSize = 9.sp, color = Tab5aTextSecondary) }
                }
            }
        }
    }
}

@Composable
private fun FulfillmentRevenueWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.FulfillmentRevenueResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Revenue by fulfillment method", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Compare delivery, pickup, and meeting point orders.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Color(0xFFB42318), fontSize = 13.sp)
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Retry", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.data == null || state.data.methods.isEmpty() -> Text(
                    "No orders are available for this period yet.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                else -> {
                    val maxRevenue = state.data.methods.maxOfOrNull { it.revenue } ?: 0.0
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        state.data.methods.forEach { method ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        method.fulfillmentType.toAnalyticsLabel(),
                                        modifier = Modifier.weight(1f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Tab5aTextPrimary
                                    )
                                    Text("${method.orderCount} orders", color = Tab5aTextSecondary, fontSize = 11.sp)
                                }
                                Text("EGP ${String.format(Locale.US, "%.2f", method.revenue)}", color = HarissaRed, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(AnalyticsBorder)
                                ) {
                                    val fraction = if (maxRevenue <= 0.0) 0f else (method.revenue / maxRevenue).toFloat().coerceIn(0f, 1f)
                                    Box(
                                        modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().background(HarissaRed)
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

@Composable
private fun OrderTimingWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.OrderTimingAnalyticsResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    AnalyticsCard("Order preparation and delivery time", "Durations use order status history. Delivery includes delivery orders only.") {
        PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
        when {
            state.isLoading -> AnalyticsLoading()
            state.errorMessage != null -> AnalyticsError(state.errorMessage, onRetry)
            state.data == null || (state.data.averagePreparationMinutes == null && state.data.averageDeliveryMinutes == null) ->
                AnalyticsEmpty("There are no complete preparation or delivery timings for this period yet.")
            else -> {
                TimingMetric("Preparation", state.data.averagePreparationMinutes, state.data.medianPreparationMinutes, HarissaRed)
                TimingMetric("Delivery", state.data.averageDeliveryMinutes, state.data.medianDeliveryMinutes, Color(0xFF52765A))
                AnalyticsDualLineChart(
                    state.data.trend.map { it.averagePreparationMinutes },
                    state.data.trend.map { it.averageDeliveryMinutes }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("● Preparation", color = HarissaRed, fontSize = 11.sp)
                    Text("● Delivery", color = Color(0xFF52765A), fontSize = 11.sp)
                }
                Text("Trend by ${if (state.periodDays == 7) "day" else "week"} (minutes)", color = Tab5aTextSecondary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun TimingMetric(title: String, average: Double?, median: Double?, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, color = color, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text("Average ${average?.let { String.format(Locale.US, "%.1f min", it) } ?: "Not enough data"}  ·  Median ${median?.let { String.format(Locale.US, "%.1f min", it) } ?: "Not enough data"}",
            color = Tab5aTextPrimary, fontSize = 12.sp)
    }
}

@Composable
private fun AnalyticsDualLineChart(preparation: List<Double?>, delivery: List<Double?>) {
    val maximum = (preparation + delivery).filterNotNull().filter { it.isFinite() }.maxOrNull()?.coerceAtLeast(0.01) ?: return
    Canvas(Modifier.fillMaxWidth().height(116.dp)) {
        val left = 8f
        val right = size.width - 8f
        val top = 10f
        val bottom = size.height - 10f
        for (line in 0..2) {
            val y = top + (bottom - top) * line / 2f
            drawLine(AnalyticsBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
        }
        fun drawSeries(values: List<Double?>, color: Color) {
            val points = values.mapIndexedNotNull { index, value ->
                value?.takeIf { it.isFinite() }?.let { valid ->
                    val x = if (values.size <= 1) (left + right) / 2f else left + (right - left) * index / (values.size - 1)
                    index to Offset(x, bottom - ((valid / maximum).toFloat().coerceIn(0f, 1f) * (bottom - top)))
                }
            }.toMap()
            values.indices.forEach { index ->
                val start = points[index]
                val end = points[index + 1]
                if (start != null && end != null) drawLine(color, start, end, strokeWidth = 3f)
            }
            points.values.forEach { drawCircle(color, 4f, it) }
        }
        drawSeries(preparation, HarissaRed)
        drawSeries(delivery, Color(0xFF52765A))
    }
}

@Composable
private fun DishSalesRankingWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.DishSalesRankingResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Best and worst selling dishes", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Ranked by completed order quantity and item revenue.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Color(0xFFB42318), fontSize = 13.sp)
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Retry", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.data == null || (state.data.bestSellers.isEmpty() && state.data.worstSellers.isEmpty()) -> Text(
                    "No dishes are available for this period yet.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    RankingGroup("Best sellers", state.data.bestSellers)
                    androidx.compose.material3.HorizontalDivider(color = AnalyticsBorder)
                    RankingGroup("Worst sellers", state.data.worstSellers)
                }
            }
        }
    }
}

@Composable
private fun NewReturningCustomersWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.NewReturningCustomersResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    AnalyticsCard("New vs. returning customers", "Based on each customer's first completed order with your kitchen") {
        PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
        when {
            state.isLoading -> AnalyticsLoading()
            state.errorMessage != null -> AnalyticsError(state.errorMessage, onRetry)
            state.data == null || state.data.totalCustomers == 0L -> AnalyticsEmpty("No completed customer orders are available for this period yet.")
            else -> {
                val newFraction = state.data.newCustomers.toFloat() / state.data.totalCustomers.coerceAtLeast(1L)
                Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(AnalyticsBorder)) {
                    if (newFraction > 0f) Box(Modifier.weight(newFraction).fillMaxHeight().background(HarissaRed))
                    if (newFraction < 1f) Box(Modifier.weight(1f - newFraction).fillMaxHeight().background(Color(0xFF8DAA91)))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("New  ${state.data.newCustomers}", color = HarissaRed, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Returning  ${state.data.returningCustomers}", color = Color(0xFF52765A), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text("${state.data.totalCustomers} customers in this period", color = Tab5aTextSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun RankingGroup(
    title: String,
    dishes: List<com.tab5a.mobile.core.network.DishSalesRankingDto>
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HarissaRed)
        dishes.forEach { dish ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(dish.dishName, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
                Text(
                    "${dish.quantitySold} sold  ·  EGP ${String.format(Locale.US, "%.2f", dish.revenue)}",
                    fontSize = 11.sp,
                    color = Tab5aTextSecondary
                )
            }
        }
    }
}

@Composable
private fun CancellationAnalyticsWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.CancellationAnalyticsResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Cancellation rate by reason", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Cancelled orders compared with all orders in the selected period.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Color(0xFFB42318), fontSize = 13.sp)
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Retry", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.data == null || state.data.totalOrders == 0L -> Text(
                    "No orders are available for this period yet.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "${String.format(Locale.US, "%.1f", state.data.cancellationRatePercent)}% cancelled (${state.data.cancelledOrders} of ${state.data.totalOrders} orders)",
                        color = HarissaRed,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.data.reasons.isEmpty()) {
                        Text("No cancelled orders in this period.", color = Tab5aTextSecondary, fontSize = 13.sp)
                    } else {
                        state.data.reasons.forEach { reason ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reason.reason.toAnalyticsLabel(), color = Tab5aTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${String.format(Locale.US, "%.1f", reason.percentOfCancellations)}% of cancellations", color = Tab5aTextSecondary, fontSize = 11.sp)
                                }
                                Text("${reason.cancelledOrders}", color = HarissaRed, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RepeatCustomerRateWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.RepeatCustomerRateResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    AnalyticsCard("Repeat customer rate", "Customers with at least two completed orders from your kitchen") {
        PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
        when {
            state.isLoading -> AnalyticsLoading()
            state.errorMessage != null -> AnalyticsError(state.errorMessage, onRetry)
            state.data == null || state.data.totalCustomerCount == 0L -> AnalyticsEmpty("No completed customer orders are available for this period yet.")
            else -> {
                Text("${String.format(Locale.US, "%.1f", state.data.repeatRatePercent)}%",
                    color = HarissaRed, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${state.data.repeatCustomerCount} repeat customers of ${state.data.totalCustomerCount}",
                    color = Tab5aTextPrimary, fontSize = 13.sp)
                AnalyticsLineChart(state.data.trend.map { it.repeatRatePercent })
                Text("Trend by ${if (state.periodDays == 7) "day" else "week"}", color = Tab5aTextSecondary, fontSize = 11.sp)
            }
        }
    }
}

private fun String.toAnalyticsLabel(): String =
    lowercase(Locale.US).split('_').joinToString(" ") { part -> part.replaceFirstChar { it.titlecase(Locale.US) } }

@Composable
private fun SelloutDurationWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.SelloutDurationAnalyticsResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Average time to sell out", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Average time from the batch going live to its final portion being ordered.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)

            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Color(0xFFB42318), fontSize = 13.sp)
                    Button(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Text("Retry", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.data == null || state.data.dishes.isEmpty() -> Text(
                    "No dishes are available for this period yet.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.data.dishes.forEach { dish -> SelloutDurationRow(dish) }
                    Text(
                        "Period: ${state.data.period.startDate} – ${state.data.period.endDate}",
                        color = Tab5aTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodSelector(selectedDays: Int, isLoading: Boolean, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(7, 30).forEach { days ->
            FilterChip(
                selected = selectedDays == days,
                onClick = { onSelect(days) },
                enabled = !isLoading,
                label = { Text("$days days") }
            )
        }
    }
}

@Composable
private fun SelloutDurationRow(dish: DishSelloutDurationDto) {
    Surface(
        color = AnalyticsBackground,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(dish.dishName, color = Tab5aTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(2.dp))
                Text("${dish.soldOutBatches} completed sell-outs", color = Tab5aTextSecondary, fontSize = 11.sp)
            }
            Text(
                dish.averageDurationSeconds?.let(::formatDuration) ?: "Not enough data",
                color = if (dish.averageDurationSeconds == null) Tab5aTextSecondary else HarissaRed,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
    }
}

private fun formatDuration(seconds: Double): String = when {
    seconds < 60 -> "${seconds.toInt()} sec"
    seconds < 3600 -> String.format(Locale.US, "%.1f min", seconds / 60.0)
    else -> String.format(Locale.US, "%.1f hr", seconds / 3600.0)
}

@Composable
private fun AnalyticsCard(title: String, subtitle: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, AnalyticsBorder)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            Text(subtitle, fontSize = 12.sp, color = Tab5aTextSecondary)
            content()
        }
    }
}

@Composable
private fun AnalyticsLoading() {
    Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = HarissaRed)
    }
}

@Composable
private fun AnalyticsEmpty(message: String) {
    Text(message, color = Tab5aTextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun AnalyticsError(message: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(message, color = Color(0xFFB42318), fontSize = 13.sp)
        Button(onClick = onRetry) { Icon(Icons.Default.Refresh, contentDescription = null); Text("Retry", Modifier.padding(start = 6.dp)) }
    }
}

@Composable
private fun AnalyticsLineChart(values: List<Double>) {
    val present = values.filter { it.isFinite() }
    if (present.isEmpty()) return
    val maximum = present.maxOrNull()?.coerceAtLeast(0.01) ?: return
    Canvas(Modifier.fillMaxWidth().height(116.dp)) {
        val left = 8f
        val right = size.width - 8f
        val top = 10f
        val bottom = size.height - 10f
        for (line in 0..2) {
            val y = top + (bottom - top) * line / 2f
            drawLine(AnalyticsBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
        }
        val points = values.mapIndexedNotNull { index, value ->
            if (!value.isFinite()) null else {
                val x = if (values.size <= 1) (left + right) / 2f else left + (right - left) * index / (values.size - 1)
                index to Offset(x, bottom - ((value / maximum).toFloat().coerceIn(0f, 1f) * (bottom - top)))
            }
        }.toMap()
        values.indices.forEach { index ->
            val start = points[index]
            val end = points[index + 1]
            if (start != null && end != null) drawLine(HarissaRed, start, end, strokeWidth = 3f)
        }
        points.values.forEach { drawCircle(HarissaRed, 4f, it) }
    }
}
