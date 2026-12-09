package com.tab5a.mobile.feature.discovery.ui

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.PopularKitchenDto
import com.tab5a.mobile.feature.discovery.CustomerHomeUiState
import com.tab5a.mobile.feature.discovery.CustomerHomeViewModel
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import kotlinx.coroutines.launch

/**
 * Customer Home Screen with Popular Kitchens (DISC-01 / TAB-174).
 * Supports searching by kitchen name or dish name and filtering by culinary category.
 * Implements infinite scroll pagination.
 */
@Composable
fun CustomerHomeScreen(
    viewModel: CustomerHomeViewModel,
    onKitchenClick: (PopularKitchenDto) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val categoryChips = remember {
        listOf(CustomerHomeUiState.ALL_CATEGORIES to "All") +
            CulinaryCategoryOption.entries.map { it.apiValue to it.title }
    }

    Tab5aTheme {
        Scaffold(
            modifier = modifier,
            containerColor = Tab5aBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Tab5a",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = HarissaRed
                        )

                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::onSearchQueryChange,
                            placeholder = {
                                Text(
                                    text = "Search kitchens or dishes...",
                                    fontSize = 14.sp,
                                    color = Tab5aTextSecondary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Search",
                                    tint = Tab5aTextSecondary
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                        Icon(
                                            imageVector = Icons.Default.Clear,
                                            contentDescription = "Clear search",
                                            tint = Tab5aTextSecondary
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFFF9FAFB),
                                unfocusedContainerColor = Color(0xFFF9FAFB),
                                focusedBorderColor = HarissaRed,
                                unfocusedBorderColor = Tab5aBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Category filter chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categoryChips.forEach { (apiValue, label) ->
                            val isSelected = apiValue == uiState.selectedCategory
                            Surface(
                                color = if (isSelected) HarissaRed else Color.White,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, if (isSelected) HarissaRed else Tab5aBorder),
                                modifier = Modifier.clickable { viewModel.selectCategory(apiValue) }
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else Tab5aTextPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                // Popular Kitchens Section Header
                item {
                    Text(
                        text = "Popular Kitchens",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                }

                // States: Loading Skeleton, Error, Empty, or Popular Kitchens List
                when {
                    uiState.isLoading -> {
                        items(3) {
                            KitchenCardSkeleton()
                        }
                    }

                    uiState.errorMessage != null -> {
                        item {
                            KitchenErrorState(
                                message = uiState.errorMessage ?: "Unable to load popular kitchens",
                                onRetry = { viewModel.loadPopularKitchens(isRefresh = false) }
                            )
                        }
                    }

                    uiState.kitchens.isEmpty() -> {
                        item {
                            KitchenEmptyState(
                                hasActiveFilters = uiState.selectedCategory != CustomerHomeUiState.ALL_CATEGORIES ||
                                    uiState.searchQuery.isNotBlank(),
                                onResetFilters = viewModel::clearFilters
                            )
                        }
                    }

                    else -> {
                        val kitchens = uiState.kitchens
                        val kitchensWithIndex = kitchens.withIndex().toList()
                        items(
                            items = kitchensWithIndex,
                            key = { (_, kitchen) -> kitchen.id }
                        ) { (index, kitchen) ->
                            KitchenCard(
                                kitchen = kitchen,
                                onClick = {
                                    onKitchenClick(kitchen)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Opening ${kitchen.name}")
                                    }
                                }
                            )

                            // Trigger loadMore when we're 3 items from the end
                            if (index >= kitchens.size - 3 && uiState.hasNext && !uiState.isLoadingMore && !uiState.isLoading) {
                                viewModel.loadMore()
                            }
                        }

                        // Show loading more indicator at the end
                        if (uiState.hasNext) {
                            item {
                                if (uiState.isLoadingMore) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        androidx.compose.material3.CircularProgressIndicator(color = HarissaRed)
                                    }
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
private fun KitchenCardSkeleton() {
    val shimmerColor = Color(0xFFE5E7EB)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .background(shimmerColor)
            )
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerColor)
                )
            }
        }
    }
}

@Composable
private fun KitchenEmptyState(
    hasActiveFilters: Boolean,
    onResetFilters: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (hasActiveFilters) {
                    "No matching kitchens found"
                } else {
                    "No popular kitchens available yet"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Text(
                text = if (hasActiveFilters) {
                    "Try a different kitchen name, dish, or culinary category."
                } else {
                    "Check back soon as new verified home kitchens join Tab5a."
                },
                fontSize = 13.sp,
                color = Tab5aTextSecondary
            )
            if (hasActiveFilters) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onResetFilters,
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Reset Filters")
                }
            }
        }
    }
}

@Composable
private fun KitchenErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Could not load popular kitchens",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aOnError
            )
            Text(
                text = message,
                fontSize = 13.sp,
                color = Tab5aOnError
            )
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Retry")
            }
        }
    }
}