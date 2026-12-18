package com.tab5a.mobile.feature.support.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.tab5a.mobile.feature.support.VendorSupportViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary

private val VendorSupportCategories = listOf("ORDER_ISSUE", "ACCOUNT_ISSUE", "PLATFORM_ISSUE", "OTHER")

@Composable
fun VendorSupportScreen(viewModel: VendorSupportViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsState()
    var category by remember { mutableStateOf(VendorSupportCategories.first()) }
    var description by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { viewModel.load() }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Contact platform support", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                    Text("Your request is private and visible only to you and the support team.", color = Tab5aTextSecondary, fontSize = 12.sp)
                    VendorSupportCategories.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { value ->
                                FilterChip(
                                    selected = category == value,
                                    onClick = { category = value },
                                    label = { Text(value.replace('_', ' ').lowercase().replaceFirstChar(Char::uppercase), fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(2000) },
                        label = { Text("Describe the issue") },
                        modifier = Modifier.fillMaxWidth(), minLines = 3
                    )
                    state.error?.let { Text(it, color = Color(0xFFB42318), fontSize = 12.sp) }
                    state.message?.let { Text(it, color = Color(0xFF15803D), fontSize = 12.sp) }
                    Button(
                        onClick = {
                            viewModel.submit(category, description.trim())
                            description = ""
                        },
                        enabled = !state.isSubmitting && description.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                    ) {
                        if (state.isSubmitting) CircularProgressIndicator(Modifier.padding(end = 8.dp), color = Color.White, strokeWidth = 2.dp)
                        Text("Submit request")
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("My support requests", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                IconButton(onClick = viewModel::load) { Icon(Icons.Default.Refresh, contentDescription = "Refresh requests") }
            }
        }
        if (state.isLoading) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = HarissaRed) } }
        else if (state.error != null && state.requests.isEmpty()) item { Button(onClick = viewModel::load) { Text("Retry") } }
        else if (state.requests.isEmpty()) item { Text("You have not submitted any support requests yet.", color = Tab5aTextSecondary) }
        items(state.requests, key = { it.id }) { request ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(request.category.replace('_', ' '), fontWeight = FontWeight.SemiBold, color = Tab5aTextPrimary)
                        Text(request.status.replace('_', ' '), color = HarissaRed, fontSize = 11.sp)
                    }
                    Text(request.description, color = Tab5aTextPrimary, fontSize = 13.sp)
                    request.response?.takeIf { it.isNotBlank() }?.let {
                        Text("Support response", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(it, color = Tab5aTextSecondary, fontSize = 13.sp)
                    }
                    Text(request.createdAt.take(10), color = Tab5aTextSecondary, fontSize = 10.sp)
                }
            }
        }
    }
}
