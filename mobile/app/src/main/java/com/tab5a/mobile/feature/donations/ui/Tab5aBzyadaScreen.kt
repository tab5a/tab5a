package com.tab5a.mobile.feature.donations.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.CharityPartnerDto
import com.tab5a.mobile.core.network.DonationBatchDto
import com.tab5a.mobile.core.network.DonationImpactDto
import com.tab5a.mobile.feature.donations.DonationFormDraft
import com.tab5a.mobile.feature.donations.DonationStatusGroup
import com.tab5a.mobile.feature.donations.VendorDonationsViewModel
import com.tab5a.mobile.ui.components.DishImage
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.PotBrown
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
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PistachioDeep = Color(0xFF354B29)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tab5aBzyadaScreen(
    viewModel: VendorDonationsViewModel,
    onDonateExtraClick: () -> Unit,
    onQuickDonateFromMenuClick: () -> Unit,
    onEditDonation: (DonationBatchDto) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.load()
    }
    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    var cancellingBatch by remember { mutableStateOf<DonationBatchDto?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Tab5aBackground)
    ) {
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Impact Hero Banner Card
                item(key = "hero") {
                    ImpactHeroBanner(impact = state.impact)
                }

                // 2. Primary Action Stack
                item(key = "ctas") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onDonateExtraClick,
                            colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_volunteer_activism),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("+ Donate Extra Meals", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            color = Tab5aFieldBackground,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Tab5aBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onQuickDonateFromMenuClick)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_restaurant_menu),
                                    contentDescription = null,
                                    tint = PomegranateRuby,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Quick Donate from Today's Menu",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PomegranateRuby
                                )
                            }
                        }
                    }
                }

                // 3. My Donations Header & Filter Pills
                item(key = "donations_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My Donations",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Surface(color = PistachioWash, shape = CircleShape) {
                                Text(
                                    text = "0% platform fee",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ToastedPistachio,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val tabs = listOf(
                                DonationStatusGroup.ACTIVE to state.activeCount,
                                DonationStatusGroup.SCHEDULED to state.scheduledCount,
                                DonationStatusGroup.COMPLETED to state.completedCount
                            )
                            tabs.forEach { (group, count) ->
                                val selected = state.selectedGroup == group
                                Surface(
                                    color = if (selected) PomegranateRuby else Tab5aSurface,
                                    shape = CircleShape,
                                    border = if (selected) null else BorderStroke(1.dp, Tab5aBorder),
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(CircleShape)
                                        .clickable { viewModel.selectGroup(group) }
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${group.label} ($count)",
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Tab5aSurface else Tab5aTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Donation Cards
                when {
                    state.isLoading && !state.hasLoaded -> {
                        item(key = "don_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = PomegranateRuby)
                            }
                        }
                    }

                    state.errorMessage != null && state.donations.isEmpty() -> {
                        item(key = "don_error") {
                            Surface(color = Tab5aErrorContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(state.errorMessage!!, color = Tab5aOnError, fontSize = 13.5.sp)
                                    Button(
                                        onClick = viewModel::refresh,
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
                    }

                    state.donations.isEmpty() -> {
                        item(key = "don_empty") {
                            Surface(
                                color = Tab5aSurface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, Tab5aBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = when (state.selectedGroup) {
                                            DonationStatusGroup.ACTIVE -> "No active donations"
                                            DonationStatusGroup.SCHEDULED -> "No scheduled donations"
                                            DonationStatusGroup.COMPLETED -> "No completed donations yet"
                                        },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Tab5aTextPrimary
                                    )
                                    Text(
                                        text = "Share extra freshly cooked meals with verified Alexandria partners.",
                                        fontSize = 12.5.sp,
                                        color = Tab5aTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(state.donations, key = { it.id }) { batch ->
                            DonationBatchCard(
                                batch = batch,
                                isBusy = batch.id in state.busyDonationIds,
                                onEdit = { onEditDonation(batch) },
                                onCancel = { cancellingBatch = batch },
                                onMarkHandedOver = { viewModel.markHandedOver(batch.id) },
                                onCallVolunteer = { phone ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                    }
                                }
                            )
                        }
                        if (state.hasNext) {
                            item(key = "don_more") {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    OutlinedButton(
                                        onClick = viewModel::loadMore,
                                        enabled = !state.isLoadingMore,
                                        shape = CircleShape
                                    ) {
                                        Text(if (state.isLoadingMore) "Loading..." else "Load more")
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Trusted Alexandria Partners Strip
                if (state.partners.isNotEmpty()) {
                    item(key = "partners") {
                        TrustedPartnersStrip(partners = state.partners)
                    }
                }

                // 6. Freshness & Safety Pledge Card
                item(key = "pledge") {
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Tab5aBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(PistachioWash),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_verified_user),
                                    contentDescription = null,
                                    tint = ToastedPistachio,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Tab5a Bzyada Freshness Pledge",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Text(
                                    text = "All donated meals must be freshly prepared today, sealed in clean labeled containers, and kept at a safe serving temperature until handover.",
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                    }
                }

                item(key = "bzyada_spacer") { Spacer(Modifier.height(16.dp)) }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
        )
    }

    cancellingBatch?.let { batch ->
        AlertDialog(
            onDismissRequest = { cancellingBatch = null },
            containerColor = Tab5aSurface,
            title = { Text("Cancel donation?", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary) },
            text = {
                Text(
                    "Cancel \"${batch.title}\"? The recipient partner will no longer expect this batch.",
                    color = Tab5aTextSecondary,
                    fontSize = 13.5.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = batch.id
                        cancellingBatch = null
                        viewModel.cancelDonation(id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Tab5aOnError)
                ) { Text("Cancel Donation", color = Tab5aSurface) }
            },
            dismissButton = {
                TextButton(onClick = { cancellingBatch = null }) {
                    Text("Keep", color = Tab5aTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ImpactHeroBanner(impact: DonationImpactDto) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(ToastedPistachio, PistachioDeep)))
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Tab5aSurface.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_volunteer_activism),
                            contentDescription = null,
                            tint = Tab5aSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Tab5a Bzyada",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aSurface
                    )
                }
                Surface(color = PistachioWash.copy(alpha = 0.2f), shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_verified),
                            contentDescription = null,
                            tint = PistachioWash,
                            modifier = Modifier.size(13.dp)
                        )
                        Text("Verified Impact", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PistachioWash)
                    }
                }
            }
            Text(
                text = "Share extra freshly cooked meals with verified charities & families across Alexandria.",
                fontSize = 12.5.sp,
                color = Tab5aSurface.copy(alpha = 0.92f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ImpactStatTile(impact.mealsDonated.toString(), "Meals Donated", Modifier.weight(1f))
                ImpactStatTile(impact.familiesFed.toString(), "Families Fed", Modifier.weight(1f))
                ImpactStatTile(impact.activeToday.toString(), "Active Today", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ImpactStatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = Tab5aSurface.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Tab5aSurface)
            Text(label, fontSize = 10.sp, color = Tab5aSurface.copy(alpha = 0.85f), maxLines = 1)
        }
    }
}

@Composable
private fun DonationBatchCard(
    batch: DonationBatchDto,
    isBusy: Boolean,
    onEdit: () -> Unit,
    onCancel: () -> Unit,
    onMarkHandedOver: () -> Unit,
    onCallVolunteer: (String) -> Unit
) {
    val isEditable = batch.status in setOf("SCHEDULED", "AWAITING_PICKUP", "COURIER_ASSIGNED")
    val isCourierAssigned = batch.status == "COURIER_ASSIGNED"
    val unitLabel = when (batch.unit.uppercase(Locale.US)) {
        "TRAYS" -> if (batch.quantity == 1) "1 tray" else "${batch.quantity} trays"
        "BOXES" -> if (batch.quantity == 1) "1 box" else "${batch.quantity} boxes"
        else -> if (batch.quantity == 1) "1 portion" else "${batch.quantity} portions"
    }
    val (statusLabel, statusBg, statusFg) = when (batch.status) {
        "AWAITING_PICKUP" -> Triple("Awaiting Pickup", TahiniIvory, PotBrown)
        "COURIER_ASSIGNED" -> Triple("Courier On Way", PistachioWash, ToastedPistachio)
        "SCHEDULED" -> Triple("Scheduled", Tab5aFieldBackground, Tab5aTextSecondary)
        "COMPLETED" -> Triple("Completed", PistachioWash, ToastedPistachio)
        else -> Triple("Cancelled", Tab5aErrorContainer, Tab5aOnError)
    }
    val windowText = remember(batch.pickupStart, batch.pickupEnd) {
        formatPickupWindow(batch.pickupStart, batch.pickupEnd)
    }

    Surface(
        color = Tab5aSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Tab5aBorder),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Tab5aFieldBackground)
                ) {
                    DishImage(
                        imageUrl = batch.thumbnailUrl ?: batch.photoUrl,
                        contentDescription = batch.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = Tab5aTextPrimary.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = unitLabel,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aSurface,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = batch.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(color = statusBg, shape = CircleShape) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    val meta = when {
                        isCourierAssigned && !batch.volunteerName.isNullOrBlank() ->
                            listOfNotNull(
                                "Volunteer ${batch.volunteerName}",
                                batch.volunteerEtaMinutes?.let { "Arriving in $it mins" }
                            ).joinToString(" • ")
                        batch.tags.isNotEmpty() -> batch.tags.take(2).joinToString(" • ")
                        batch.estimatedMeals > 0 -> "Serves approx. ${batch.estimatedMeals} people"
                        else -> ""
                    }
                    if (meta.isNotEmpty()) {
                        Text(meta, fontSize = 11.5.sp, color = Tab5aTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Surface(
                color = Tab5aFieldBackground,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (batch.recipientVerified) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_verified),
                                contentDescription = null,
                                tint = ToastedPistachio,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = batch.recipientName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val handoffPrefix = if (batch.handoffMode == "DROP_OFF") "Drop-off" else "Pickup"
                    Text(
                        text = "$handoffPrefix: $windowText",
                        fontSize = 11.5.sp,
                        color = Tab5aTextSecondary
                    )
                }
            }

            if (isEditable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val volunteerPhone = batch.volunteerPhone?.takeIf { it.isNotBlank() }
                    if (isCourierAssigned && volunteerPhone != null) {
                        OutlinedButton(
                            onClick = { onCallVolunteer(volunteerPhone) },
                            enabled = !isBusy,
                            shape = CircleShape,
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = null, tint = PomegranateRuby, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Call Volunteer", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                        }
                    }

                    Button(
                        onClick = onMarkHandedOver,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCourierAssigned) ToastedPistachio else PistachioWash,
                            contentColor = if (isCourierAssigned) Tab5aSurface else ToastedPistachio
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isCourierAssigned) "Confirm Handover" else "Mark Handed Over",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        color = Tab5aFieldBackground,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onEdit, enabled = !isBusy) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit donation", tint = Tab5aTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        color = Tab5aFieldBackground,
                        shape = CircleShape,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(onClick = onCancel, enabled = !isBusy) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel donation", tint = Tab5aTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustedPartnersStrip(partners: List<CharityPartnerDto>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Trusted Alexandria Partners",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Tab5aTextPrimary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            partners.forEach { partner ->
                val dist = partner.distanceKm?.let { String.format(Locale.US, " • %.1f km", it) }.orEmpty()
                Surface(
                    color = Tab5aSurface,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Tab5aBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_verified),
                            contentDescription = null,
                            tint = ToastedPistachio,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${partner.name} (${partner.branchArea})$dist",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Tab5aTextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

internal fun formatPickupWindow(startIso: String, endIso: String): String {
    val zone = DonationFormDraft.CAIRO_ZONE
    val start = runCatching { Instant.parse(startIso).atZone(zone) }.getOrNull() ?: return ""
    val end = runCatching { Instant.parse(endIso).atZone(zone) }.getOrNull() ?: return ""
    val today = LocalDate.now(zone)
    val day = when (start.toLocalDate()) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> DateTimeFormatter.ofPattern("MMM d", Locale.US).format(start)
    }
    val fmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    return "$day, ${fmt.format(start)} – ${fmt.format(end)}"
}
