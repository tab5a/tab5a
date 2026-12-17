package com.tab5a.mobile.feature.profile.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.feature.profile.ProfileFormatters
import com.tab5a.mobile.feature.profile.VendorEarningsViewModel
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.ToastedPistachio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VendorEarningsSheet(
    viewModel: VendorEarningsViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Tab5aSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = PistachioWash,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_trending_up),
                        contentDescription = null,
                        tint = ToastedPistachio,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column {
                    Text(
                        text = "What you've earned with tab5a",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Text(
                        text = "Total sales from your kitchen orders",
                        fontSize = 12.5.sp,
                        color = Tab5aTextSecondary
                    )
                }
            }

            when {
                uiState.isLoading && uiState.summary == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PomegranateRuby)
                    }
                }

                uiState.error != null && uiState.summary == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = uiState.error ?: "Couldn't load your sales summary.",
                            fontSize = 13.5.sp,
                            color = Tab5aTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = viewModel::load,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby)
                        ) {
                            Text("Retry", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                uiState.summary != null -> {
                    val summary = uiState.summary!!
                    Surface(
                        color = RosewaterWash,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "TOTAL SALES",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = PomegranateRuby
                            )
                            Text(
                                text = ProfileFormatters.formatEgp(summary.totalSales, summary.currency),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Tab5aTextPrimary
                            )
                            if (summary.completedOrders == 0L) {
                                Text(
                                    text = "Your first order is on its way.",
                                    fontSize = 13.sp,
                                    color = Tab5aTextSecondary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EarningsMetricTile(
                            label = "This month",
                            value = ProfileFormatters.formatEgp(summary.thisMonthSales, summary.currency),
                            modifier = Modifier.weight(1f)
                        )
                        EarningsMetricTile(
                            label = "Orders completed",
                            value = summary.completedOrders.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        EarningsMetricTile(
                            label = "Avg. order",
                            value = ProfileFormatters.formatEgp(summary.averageOrderValue, summary.currency),
                            modifier = Modifier.weight(1f)
                        )
                        EarningsMetricTile(
                            label = "Selling since",
                            value = ProfileFormatters.formatMonthYear(summary.firstOrderAt),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Includes paid, confirmed, and delivered orders (food subtotal).",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun EarningsMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Tab5aFieldBackground,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Tab5aBorder.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = Tab5aTextSecondary
            )
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
        }
    }
}
