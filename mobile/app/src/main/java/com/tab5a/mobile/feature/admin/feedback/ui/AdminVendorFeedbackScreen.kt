package com.tab5a.mobile.feature.admin.feedback.ui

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.feature.admin.feedback.AdminVendorFeedbackViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

@Composable
fun AdminVendorFeedbackScreen(viewModel: AdminVendorFeedbackViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { viewModel.loadRequests(); viewModel.loadReviews() }
    Column(modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Vendor requests") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Kitchen reviews") })
        }
        state.error?.let { Text(it, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = Color(0xFFB42318), fontSize = 12.sp) }
        state.message?.let { Text(it, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = Color(0xFF15803D), fontSize = 12.sp) }
        if (selectedTab == 0) VendorRequestsTab(viewModel, state, Modifier.weight(1f))
        else KitchenReviewsTab(viewModel, state, Modifier.weight(1f))
    }
}

@Composable
private fun VendorRequestsTab(viewModel: AdminVendorFeedbackViewModel, state: com.tab5a.mobile.feature.admin.feedback.AdminVendorFeedbackState, modifier: Modifier) {
    var expandedStatusId by remember { mutableStateOf<Long?>(null) }
    var response by remember(state.selectedRequestId) { mutableStateOf("") }
    var note by remember(state.selectedRequestId) { mutableStateOf("") }
    var editStatus by remember(state.selectedRequestId) { mutableStateOf("OPEN") }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(state.search, viewModel::updateSearch, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search vendor or request") })
            DateFilters(state, viewModel)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(null, "OPEN", "IN_PROGRESS", "RESOLVED").forEach { status ->
                    FilterChip(selected = state.status == status, onClick = { viewModel.updateStatus(status) }, label = { Text(status?.replace('_', ' ') ?: "All", fontSize = 10.sp) })
                }
            }
            Button(onClick = { viewModel.loadRequests() }, modifier = Modifier.fillMaxWidth()) { Text("Search requests") }
        }
        when {
            state.requestLoading && state.vendorRequests.isEmpty() -> item { LoadingFeedback() }
            state.vendorRequests.isEmpty() -> item { Text("No vendor support requests found.", color = Tab5aTextSecondary) }
            else -> items(state.vendorRequests, key = { it.id }) { request ->
                Card(Modifier.fillMaxWidth().clickable {
                    val selecting = if (state.selectedRequestId == request.id) null else request.id
                    viewModel.selectRequest(selecting)
                    if (selecting != null) { editStatus = request.status; response = request.response.orEmpty(); note = request.internalNote.orEmpty() }
                }, colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${request.vendorName} · ${request.category.replace('_', ' ')}", color = Tab5aTextPrimary, fontWeight = FontWeight.Bold)
                            Text(request.status.replace('_', ' '), color = HarissaRed, fontSize = 10.sp)
                        }
                        Text(request.vendorEmail, color = Tab5aTextSecondary, fontSize = 11.sp)
                        Text("${request.createdAt.take(10)} · Request #${request.id}", color = Tab5aTextSecondary, fontSize = 10.sp)
                        Text(request.description, color = Tab5aTextPrimary, fontSize = 13.sp)
                        if (state.selectedRequestId == request.id) {
                            Box {
                                var menuExpanded by remember { mutableStateOf(false) }
                                OutlinedButton(onClick = { menuExpanded = true }) { Text(editStatus.replace('_', ' ')) }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    listOf("OPEN", "IN_PROGRESS", "RESOLVED").forEach { status ->
                                        DropdownMenuItem(text = { Text(status.replace('_', ' ')) }, onClick = { editStatus = status; menuExpanded = false })
                                    }
                                }
                            }
                            OutlinedTextField(response, { response = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Vendor-visible response") }, minLines = 2)
                            OutlinedTextField(note, { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Internal note") }, minLines = 2)
                            Button(onClick = { viewModel.updateRequest(request.id, editStatus, response, note) }, enabled = !state.isSaving) { Text(if (state.isSaving) "Saving…" else "Save update") }
                        }
                    }
                }
            }
        }
        if (state.requestPage + 1 < state.requestPages) item {
            OutlinedButton(onClick = { viewModel.loadRequests(state.requestPage + 1, append = true) }, enabled = !state.requestLoading, modifier = Modifier.fillMaxWidth()) { Text("Load more requests") }
        }
        if (state.requestLoading && state.vendorRequests.isNotEmpty()) item { LoadingFeedback() }
    }
}

@Composable
private fun KitchenReviewsTab(viewModel: AdminVendorFeedbackViewModel, state: com.tab5a.mobile.feature.admin.feedback.AdminVendorFeedbackState, modifier: Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(state.search, viewModel::updateSearch, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search vendor, kitchen, customer") })
            DateFilters(state, viewModel)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(null, 1, 2, 3, 4, 5).forEach { rating ->
                    FilterChip(selected = state.rating == rating, onClick = { viewModel.updateRating(rating) }, label = { Text(rating?.let { "★ $it" } ?: "All", fontSize = 10.sp) })
                }
            }
            Button(onClick = { viewModel.loadReviews() }, modifier = Modifier.fillMaxWidth()) { Text("Search reviews") }
        }
        when {
            state.reviewLoading && state.reviews.isEmpty() -> item { LoadingFeedback() }
            state.reviews.isEmpty() -> item { Text("No kitchen reviews found.", color = Tab5aTextSecondary) }
            else -> items(state.reviews, key = { it.id }) { review ->
                val selected = state.selectedReviewId == review.id
                Card(Modifier.fillMaxWidth().clickable { viewModel.selectReview(if (selected) null else review.id) }, colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(review.kitchenName, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            Text("★ ${review.rating}", fontWeight = FontWeight.Bold, color = HarissaRed)
                        }
                        Text("Vendor: ${review.vendorName} (#${review.vendorId})", color = Tab5aTextSecondary, fontSize = 11.sp)
                        Text("Customer: ${review.customerName} (#${review.customerId}) · Order #${review.orderId}", color = Tab5aTextSecondary, fontSize = 11.sp)
                        review.reviewText?.takeIf(String::isNotBlank)?.let { Text(it, color = Tab5aTextPrimary, fontSize = 13.sp) }
                        Text(review.createdAt.take(10), color = Tab5aTextSecondary, fontSize = 10.sp)
                        if (selected) Text("Review #${review.id} · Kitchen #${review.kitchenId} · Updated ${review.updatedAt.take(10)}", color = Tab5aTextSecondary, fontSize = 11.sp)
                    }
                }
            }
        }
        if (state.reviewPage + 1 < state.reviewPages) item {
            OutlinedButton(onClick = { viewModel.loadReviews(state.reviewPage + 1, append = true) }, enabled = !state.reviewLoading, modifier = Modifier.fillMaxWidth()) { Text("Load more reviews") }
        }
        if (state.reviewLoading && state.reviews.isNotEmpty()) item { LoadingFeedback() }
    }
}

@Composable
private fun DateFilters(state: com.tab5a.mobile.feature.admin.feedback.AdminVendorFeedbackState, viewModel: AdminVendorFeedbackViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(state.fromDate, { viewModel.updateDates(it, state.toDate) }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("From date") })
        OutlinedTextField(state.toDate, { viewModel.updateDates(state.fromDate, it) }, modifier = Modifier.weight(1f), singleLine = true, label = { Text("To date") })
    }
}

@Composable
private fun LoadingFeedback() {
    Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = HarissaRed) }
}
