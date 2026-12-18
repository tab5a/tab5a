package com.tab5a.mobile.feature.analytics.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.DishProfitComparisonDto
import com.tab5a.mobile.core.network.DishSelloutDurationDto
import com.tab5a.mobile.core.network.GrowthSeriesPointDto
import com.tab5a.mobile.core.network.OrderedTogetherPairDto
import com.tab5a.mobile.core.network.VendorAnalyticsOverviewResponseDto
import com.tab5a.mobile.feature.analytics.AnalyticsPanelState
import com.tab5a.mobile.feature.analytics.VendorAnalyticsViewModel
import com.tab5a.mobile.ui.components.Tab5aCard
import com.tab5a.mobile.ui.components.Tab5aErrorStateCard
import com.tab5a.mobile.ui.components.Tab5aSkeletonBox
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.HarissaRed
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
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Embedded inside the unified My Kitchen shell (showTopBar = false) or opened standalone (showTopBar = true).
 * Presents the new MoM/YoY overview + COGS/profit charts at the top while keeping all 9 existing
 * operational & stock analytics panels intact underneath.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorAnalyticsScreen(
    viewModel: VendorAnalyticsViewModel,
    onBackClick: () -> Unit = {},
    showTopBar: Boolean = true,
    onOpenMenuToSetCosts: (() -> Unit)? = null
) {
    Tab5aTheme {
        if (showTopBar) {
            Scaffold(
                containerColor = Tab5aBackground,
                topBar = {
                    TopAppBar(
                        title = { Text("Kitchen Analytics", fontWeight = FontWeight.Bold) },
                        navigationIcon = {
                            IconButton(onClick = onBackClick) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    )
                }
            ) { padding ->
                VendorAnalyticsBody(
                    viewModel = viewModel,
                    onOpenMenuToSetCosts = onOpenMenuToSetCosts,
                    modifier = Modifier.padding(padding)
                )
            }
        } else {
            VendorAnalyticsBody(
                viewModel = viewModel,
                onOpenMenuToSetCosts = onOpenMenuToSetCosts,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VendorAnalyticsBody(
    viewModel: VendorAnalyticsViewModel,
    onOpenMenuToSetCosts: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) {
        if (state.overview == null && !state.isLoadingOverview) {
            viewModel.loadAll()
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isLoadingOverview && state.overview != null,
        onRefresh = viewModel::loadAll,
        modifier = modifier.background(Tab5aBackground)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = Tab5aTokens.ScreenContentPadding,
            verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
        ) {
            // 1. Header & MoM | YoY selector
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kitchen Analytics",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Performance & Margin Insights",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Tab5aTextSecondary
                        )
                    }
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            listOf("MOM" to "MoM", "YOY" to "YoY").forEach { (key, label) ->
                                val selected = state.overviewPeriod == key
                                Surface(
                                    color = if (selected) PomegranateRuby else Color.Transparent,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !state.isLoadingOverview) { viewModel.loadOverview(key) }
                                        .semantics {
                                            role = Role.Tab
                                            this.selected = selected
                                        }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Tab5aSurface else Tab5aTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            when {
                state.isLoadingOverview && state.overview == null -> {
                    item(key = "overview_loading") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            repeat(2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    repeat(2) {
                                        Tab5aCard(
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(14.dp)
                                        ) {
                                            Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.6f).height(12.dp))
                                            Spacer(Modifier.height(14.dp))
                                            Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.8f).height(20.dp))
                                            Spacer(Modifier.height(8.dp))
                                            Tab5aSkeletonBox(shape = CircleShape, modifier = Modifier.width(72.dp).height(16.dp))
                                        }
                                    }
                                }
                            }
                            Tab5aCard {
                                Tab5aSkeletonBox(modifier = Modifier.fillMaxWidth(0.65f).height(16.dp))
                                Spacer(Modifier.height(14.dp))
                                Tab5aSkeletonBox(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(140.dp))
                            }
                        }
                    }
                }

                state.overviewError != null && state.overview == null -> {
                    item(key = "overview_error") {
                        Tab5aErrorStateCard(
                            title = "Could not load analytics",
                            message = state.overviewError!!,
                            onRetry = { viewModel.loadOverview(state.overviewPeriod) }
                        )
                    }
                }

                state.overview != null -> {
                    val overview = state.overview!!
                    val periodTag = if (overview.period == "YOY") "YoY" else "MoM"
                    val vsLabel = if (overview.period == "YOY") "vs last yr" else "vs last mo"

                    // 2. 2x2 KPI Grid
                    item(key = "kpi_grid") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    title = "Total Revenue",
                                    value = "${formatWholeMoney(overview.totalRevenue)} ${overview.currency}",
                                    icon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_payments),
                                            contentDescription = null,
                                            tint = PomegranateRuby,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    badge = overview.totalRevenueDeltaPercent?.let { d ->
                                        DeltaBadgeData(d, "$periodTag", suffix = "%")
                                    },
                                    subtitle = if (overview.totalRevenueDeltaPercent == null) {
                                        "${overview.deliveredOrderCount} delivered"
                                    } else null,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiCard(
                                    title = "Net Profit",
                                    value = overview.netProfit?.let { "${formatWholeMoney(it)} ${overview.currency}" } ?: "Set costs",
                                    icon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_trending_up),
                                            contentDescription = null,
                                            tint = ToastedPistachio,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    badge = overview.netProfitDeltaPercent?.let { d ->
                                        DeltaBadgeData(d, periodTag, suffix = "%")
                                    },
                                    subtitle = when {
                                        !overview.hasCostData -> "No dish COGS yet"
                                        overview.costCoveragePercent < 99.9 -> "${overview.costCoveragePercent.roundToInt()}% COGS covered"
                                        else -> null
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    title = "Avg Profit Margin %",
                                    value = overview.avgProfitMarginPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                                    icon = {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_monitoring),
                                            contentDescription = null,
                                            tint = SaffronGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    badge = overview.avgProfitMarginDeltaPoints?.let { d ->
                                        DeltaBadgeData(d, vsLabel, suffix = "%")
                                    },
                                    subtitle = if (!overview.hasCostData) "Add cost per dish" else null,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiCard(
                                    title = "Top Selling Dish",
                                    value = overview.topSellingDish?.dishName ?: "No sales yet",
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = SaffronGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    badge = null,
                                    subtitle = overview.topSellingDish?.let {
                                        "${it.orderCount} orders · ${it.quantitySold} sold"
                                    } ?: "Complete an order to see",
                                    compactValue = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 3. Insight Alert Banner (or friendly COGS onboarding banner)
                    item(key = "insight_banner") {
                        val alert = overview.lowProfitAlert
                        when {
                            alert != null -> {
                                Surface(
                                    color = TahiniIvory,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, SteamCream),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(SteamCream),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_lightbulb),
                                                contentDescription = null,
                                                tint = PotBrown,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "High Sales, Low Profit Alert",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PotBrown
                                            )
                                            Text(
                                                text = "${alert.dishName} has strong demand (${alert.quantitySold} sold) but ${alert.cogsPercent.roundToInt()}% COGS. Consider adjusting pricing or ingredients to lift margin.",
                                                fontSize = 12.5.sp,
                                                color = PotBrown.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }

                            !overview.hasCostData && overview.deliveredOrderCount > 0 -> {
                                Surface(
                                    color = TahiniIvory,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, SteamCream),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(enabled = onOpenMenuToSetCosts != null) { onOpenMenuToSetCosts?.invoke() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(SteamCream),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_lightbulb),
                                                contentDescription = null,
                                                tint = PotBrown,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = "Unlock Net Profit & Margin",
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PotBrown
                                            )
                                            Text(
                                                text = "Add optional ingredient cost (COGS) when editing a dish in Menu. Margins are never estimated.",
                                                fontSize = 12.sp,
                                                color = PotBrown.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Grouped Bar Chart: Sales Revenue vs. Net Profit (COGS Impact)
                    item(key = "bar_chart") {
                        SalesVsProfitChartCard(
                            dishes = overview.dishProfitComparison,
                            hasCostData = overview.hasCostData
                        )
                    }

                    // 5. Dual-Line Chart: MoM vs. YoY Growth
                    item(key = "growth_chart") {
                        GrowthTrendChartCard(series = overview.growthSeries)
                    }

                    // 6. Frequently Ordered Together
                    item(key = "ordered_together") {
                        FrequentlyOrderedTogetherCard(
                            pairs = overview.frequentlyOrderedTogether,
                            multiItemOrderCount = overview.multiItemOrderCount
                        )
                    }
                }
            }

            // 7. Abdelrahman Ibrahim's existing operational & stock analytics panels (preserved!)
            item(key = "ops_divider") {
                Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Operational & Stock Insights",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = "Detailed 7-day and 30-day kitchen metrics.",
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary
                    )
                }
            }
            item(key = "op_sellout") {
                SelloutDurationWidget(
                    state = state.selloutDuration,
                    onPeriodChange = viewModel::loadSelloutDurations,
                    onRetry = { viewModel.loadSelloutDurations(state.selloutDuration.periodDays) }
                )
            }
            item(key = "op_cancellations") {
                CancellationAnalyticsWidget(
                    state = state.cancellations,
                    onPeriodChange = viewModel::loadCancellationAnalytics,
                    onRetry = { viewModel.loadCancellationAnalytics(state.cancellations.periodDays) }
                )
            }
            item(key = "op_repeat_customers") {
                RepeatCustomerRateWidget(
                    state = state.repeatCustomerRate,
                    onPeriodChange = viewModel::loadRepeatCustomerRate,
                    onRetry = { viewModel.loadRepeatCustomerRate(state.repeatCustomerRate.periodDays) }
                )
            }
            item(key = "op_rankings") {
                DishSalesRankingWidget(
                    state = state.dishRankings,
                    onPeriodChange = viewModel::loadDishSalesRanking,
                    onRetry = { viewModel.loadDishSalesRanking(state.dishRankings.periodDays) }
                )
            }
            item(key = "op_new_returning") {
                NewReturningCustomersWidget(
                    state = state.newReturningCustomers,
                    onPeriodChange = viewModel::loadNewVsReturningCustomers,
                    onRetry = { viewModel.loadNewVsReturningCustomers(state.newReturningCustomers.periodDays) }
                )
            }
            item(key = "op_fulfillment") {
                FulfillmentRevenueWidget(
                    state = state.fulfillmentRevenue,
                    onPeriodChange = viewModel::loadFulfillmentRevenue,
                    onRetry = { viewModel.loadFulfillmentRevenue(state.fulfillmentRevenue.periodDays) }
                )
            }
            item(key = "op_order_timing") {
                OrderTimingWidget(
                    state = state.orderTiming,
                    onPeriodChange = viewModel::loadOrderTiming,
                    onRetry = { viewModel.loadOrderTiming(state.orderTiming.periodDays) }
                )
            }
            item(key = "op_aov") {
                AverageOrderValueWidget(
                    state = state.averageOrderValue,
                    onPeriodChange = viewModel::loadAverageOrderValue,
                    onRetry = { viewModel.loadAverageOrderValue(state.averageOrderValue.periodDays) }
                )
            }
            item(key = "op_revenue_over_time") {
                RevenueOverTimeWidget(
                    state = state.revenueOverTime,
                    granularity = state.revenueGranularity,
                    onPeriodChange = { viewModel.loadRevenueOverTime(it, state.revenueGranularity) },
                    onGranularityChange = { viewModel.loadRevenueOverTime(state.revenueOverTime.periodDays, it) },
                    onRetry = { viewModel.loadRevenueOverTime(state.revenueOverTime.periodDays, state.revenueGranularity) }
                )
            }
            item(key = "analytics_spacer") { Spacer(Modifier.height(16.dp)) }
        }
    }
}

private data class DeltaBadgeData(val value: Double, val label: String, val suffix: String)

@Composable
private fun AnalyticsKpiCard(
    title: String,
    value: String,
    icon: @Composable () -> Unit,
    badge: DeltaBadgeData?,
    subtitle: String? = null,
    compactValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        shadowElevation = Tab5aTokens.CardElevation,
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 112.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tab5aTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                icon()
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = value,
                    fontSize = if (compactValue) 14.5.sp else 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (badge != null) {
                    val positive = badge.value >= 0.0
                    val bg = if (positive) PistachioWash else Tab5aErrorContainer
                    val fg = if (positive) ToastedPistachio else Tab5aOnError
                    val sign = if (positive) "+" else "−"
                    Surface(color = bg, shape = CircleShape) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (positive) R.drawable.ic_trending_up else R.drawable.ic_trending_down
                                ),
                                contentDescription = null,
                                tint = fg,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "$sign${String.format(Locale.US, "%.1f", abs(badge.value))}${badge.suffix} ${badge.label}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = fg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (subtitle != null) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SalesVsProfitChartCard(
    dishes: List<DishProfitComparisonDto>,
    hasCostData: Boolean
) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        shadowElevation = Tab5aTokens.CardElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sales Revenue vs. Net Profit (COGS Impact)",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChartLegendDot(PomegranateRuby, "Sales Revenue")
                ChartLegendDot(ToastedPistachio, if (hasCostData) "Net Profit" else "Net Profit (needs cost)")
            }
            if (dishes.isEmpty()) {
                Text(
                    text = "No delivered dish sales in this period yet.",
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                val maxVal = dishes.maxOf { maxOf(it.revenue, it.netProfit ?: 0.0) }.coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .semantics { contentDescription = "Grouped bar chart comparing sales revenue and net profit for top dishes" }
                ) {
                    val topPad = 10f
                    val bottomPad = 6f
                    val plotH = size.height - topPad - bottomPad
                    val gridEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (i in 0..3) {
                        val y = topPad + plotH * i / 3f
                        drawLine(
                            color = Tab5aBorder,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f,
                            pathEffect = if (i < 3) gridEffect else null
                        )
                    }
                    val groupW = size.width / dishes.size
                    val barW = (groupW * 0.28f).coerceAtMost(48f)
                    val gap = 8f
                    dishes.forEachIndexed { idx, dish ->
                        val centerX = groupW * idx + groupW / 2f
                        val revH = ((dish.revenue / maxVal).toFloat().coerceIn(0f, 1f)) * plotH
                        drawRoundRect(
                            color = PomegranateRuby,
                            topLeft = Offset(centerX - barW - gap / 2f, topPad + plotH - revH),
                            size = Size(barW, revH.coerceAtLeast(4f)),
                            cornerRadius = CornerRadius(8f, 8f)
                        )
                        val profit = dish.netProfit
                        if (profit != null) {
                            val profH = ((profit.coerceAtLeast(0.0) / maxVal).toFloat().coerceIn(0f, 1f)) * plotH
                            drawRoundRect(
                                color = if (profit >= 0.0) ToastedPistachio else Tab5aOnError,
                                topLeft = Offset(centerX + gap / 2f, topPad + plotH - profH),
                                size = Size(barW, profH.coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(8f, 8f)
                            )
                        } else {
                            drawRoundRect(
                                color = Tab5aBorder.copy(alpha = 0.7f),
                                topLeft = Offset(centerX + gap / 2f, topPad + plotH - 6f),
                                size = Size(barW, 6f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    dishes.forEach { dish ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dish.dishName,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = formatCompactEgp(dish.revenue),
                                fontSize = 9.5.sp,
                                color = Tab5aTextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrowthTrendChartCard(series: List<GrowthSeriesPointDto>) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        shadowElevation = Tab5aTokens.CardElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Month-over-Month vs. Year-over-Year Growth",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ChartLegendLine(PomegranateRuby, "Current Period", dashed = false)
                ChartLegendLine(PotBrown, "Prior Year (Dashed)", dashed = true)
            }
            val hasAny = series.any { it.currentRevenue > 0.0 || it.previousYearRevenue > 0.0 }
            if (series.isEmpty() || !hasAny) {
                Text(
                    text = "Not enough delivered order history yet to plot growth trends.",
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                val maxVal = series.maxOf { maxOf(it.currentRevenue, it.previousYearRevenue) }.coerceAtLeast(1.0)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .semantics { contentDescription = "Dual-line chart comparing current period and prior year monthly revenue" }
                ) {
                    val topPad = 14f
                    val bottomPad = 10f
                    val leftPad = 12f
                    val rightPad = size.width - 12f
                    val plotH = size.height - topPad - bottomPad
                    val plotW = (rightPad - leftPad).coerceAtLeast(1f)
                    val gridEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                    for (i in 0..3) {
                        val y = topPad + plotH * i / 3f
                        drawLine(Tab5aBorder, Offset(leftPad, y), Offset(rightPad, y), strokeWidth = 1.2f, pathEffect = if (i < 3) gridEffect else null)
                    }
                    fun pointFor(index: Int, value: Double): Offset {
                        val x = if (series.size <= 1) (leftPad + rightPad) / 2f
                        else leftPad + plotW * index / (series.size - 1)
                        val y = topPad + plotH - ((value / maxVal).toFloat().coerceIn(0f, 1f)) * plotH
                        return Offset(x, y)
                    }
                    val prevPath = Path()
                    val curPath = Path()
                    series.forEachIndexed { i, pt ->
                        val pPrev = pointFor(i, pt.previousYearRevenue)
                        val pCur = pointFor(i, pt.currentRevenue)
                        if (i == 0) {
                            prevPath.moveTo(pPrev.x, pPrev.y)
                            curPath.moveTo(pCur.x, pCur.y)
                        } else {
                            prevPath.lineTo(pPrev.x, pPrev.y)
                            curPath.lineTo(pCur.x, pCur.y)
                        }
                    }
                    drawPath(
                        path = prevPath,
                        color = PotBrown.copy(alpha = 0.7f),
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f))
                    )
                    drawPath(
                        path = curPath,
                        color = PomegranateRuby,
                        style = Stroke(width = 5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    series.forEachIndexed { i, pt ->
                        val c = pointFor(i, pt.currentRevenue)
                        drawCircle(Tab5aSurface, radius = 8f, center = c)
                        drawCircle(PomegranateRuby, radius = 5.5f, center = c)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    val step = if (series.size > 8) 2 else 1
                    series.forEachIndexed { idx, pt ->
                        Text(
                            text = if (idx % step == 0 || idx == series.lastIndex) pt.label else "",
                            fontSize = 10.sp,
                            fontWeight = if (idx == series.lastIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == series.lastIndex) Tab5aTextPrimary else Tab5aTextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FrequentlyOrderedTogetherCard(
    pairs: List<OrderedTogetherPairDto>,
    multiItemOrderCount: Long
) {
    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        shadowElevation = Tab5aTokens.CardElevation,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Frequently Ordered Together",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = PomegranateRuby, modifier = Modifier.size(19.dp))
            }
            if (pairs.isEmpty()) {
                Text(
                    text = if (multiItemOrderCount < 2) {
                        "Need at least 2 multi-item delivered orders in this period to detect dish combos."
                    } else {
                        "No recurring dish pairs found in this period yet."
                    },
                    fontSize = 13.sp,
                    color = Tab5aTextSecondary
                )
            } else {
                pairs.forEach { pair ->
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_restaurant_menu),
                                contentDescription = null,
                                tint = PomegranateRuby,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${pair.firstDishName} + ${pair.secondDishName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = RosewaterWash, shape = CircleShape) {
                                Text(
                                    text = "${pair.coOccurrencePercent.roundToInt()}% co-occurrence",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PomegranateDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
private fun ChartLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 11.sp, color = Tab5aTextSecondary, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ChartLegendLine(color: Color, label: String, dashed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(modifier = Modifier.width(18.dp).height(4.dp)) {
            drawLine(
                color = color,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 4f,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f) else null
            )
        }
        Text(label, fontSize = 11.sp, color = Tab5aTextSecondary, fontWeight = FontWeight.SemiBold)
    }
}

private fun formatWholeMoney(amount: Double): String =
    NumberFormat.getIntegerInstance(Locale.US).format(amount.roundToInt())

private fun formatCompactEgp(amount: Double): String = when {
    amount >= 1_000.0 -> String.format(Locale.US, "%.1fk", amount / 1_000.0)
    else -> "${amount.roundToInt()}"
}

// --- Preserved operational & stock analytics panels (originally implemented in PR #57) ---

@Composable
private fun AverageOrderValueWidget(
    state: AnalyticsPanelState<com.tab5a.mobile.core.network.AverageOrderValueTrendResponseDto>,
    onPeriodChange: (Int) -> Unit,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Average order value trend", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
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
                    Text(state.errorMessage, color = Tab5aOnError, fontSize = 13.sp)
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)) {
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
                    Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                        val top = 12f
                        val bottom = size.height - 12f
                        val left = 8f
                        val right = size.width - 8f
                        val plotHeight = bottom - top
                        val valueRange = maximum - minimum
                        for (line in 0..2) {
                            val y = top + plotHeight * line / 2f
                            drawLine(Tab5aBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Revenue by fulfillment method", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Compare delivery, pickup, and meeting point orders.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Tab5aOnError, fontSize = 13.sp)
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)) {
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
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(Tab5aBorder)
                                ) {
                                    val fraction = if (maxRevenue <= 0.0) 0f else (method.revenue / maxRevenue).toFloat().coerceIn(0f, 1f)
                                    Box(modifier = Modifier.fillMaxWidth(fraction).fillMaxHeight().background(HarissaRed))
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
            drawLine(Tab5aBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Best and worst selling dishes", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Ranked by completed order quantity and item revenue.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Tab5aOnError, fontSize = 13.sp)
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)) {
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
                    HorizontalDivider(color = Tab5aBorder)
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
                Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(Tab5aBorder)) {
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
private fun RankingGroup(title: String, dishes: List<com.tab5a.mobile.core.network.DishSalesRankingDto>) {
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Cancellation rate by reason", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Cancelled orders compared with all orders in the selected period.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Tab5aOnError, fontSize = 13.sp)
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)) {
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Average time to sell out", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text("Average time from the batch going live to its final portion being ordered.", fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            PeriodSelector(state.periodDays, state.isLoading, onPeriodChange)
            when {
                state.isLoading -> Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { CircularProgressIndicator(color = HarissaRed) }
                state.errorMessage != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.errorMessage, color = Tab5aOnError, fontSize = 13.sp)
                    Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)) {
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
        color = Tab5aFieldBackground,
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
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aBorder)) {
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
            drawLine(Tab5aBorder, Offset(left, y), Offset(right, y), strokeWidth = 1f)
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
