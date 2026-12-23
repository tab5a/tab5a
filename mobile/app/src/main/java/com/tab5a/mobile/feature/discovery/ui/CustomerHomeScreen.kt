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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.tab5a.mobile.ui.components.Tab5aEmptyStateCard
import com.tab5a.mobile.ui.components.Tab5aErrorStateCard
import com.tab5a.mobile.ui.components.Tab5aFilterPill
import com.tab5a.mobile.ui.components.Tab5aSkeletonBox
import com.tab5a.mobile.ui.components.Tab5aTokens
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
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

    val categoryChips = remember {
        listOf(CustomerHomeUiState.ALL_CATEGORIES to "All") +
            CulinaryCategoryOption.entries.map { it.apiValue to it.title }
    }

    Tab5aTheme {
        // Content only - topBar is now in CustomerMainShell
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Tab5aBackground)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = Tab5aTokens.ScreenContentPadding,
                verticalArrangement = Arrangement.spacedBy(Tab5aTokens.SectionSpacing)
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
                            Tab5aFilterPill(
                                label = label,
                                selected = apiValue == uiState.selectedCategory,
                                onClick = { viewModel.selectCategory(apiValue) }
                            )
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
                                onClick = { onKitchenClick(kitchen) }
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
    Card(
        shape = RoundedCornerShape(Tab5aTokens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = Tab5aSurface),
        border = BorderStroke(1.dp, Tab5aTokens.CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = Tab5aTokens.CardElevation),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Tab5aSkeletonBox(
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Tab5aSkeletonBox(
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(18.dp)
                )
                Tab5aSkeletonBox(
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp)
                )
                Tab5aSkeletonBox(
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.45f)
                        .height(14.dp)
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
    Tab5aEmptyStateCard(
        title = if (hasActiveFilters) "No matching kitchens found" else "No popular kitchens available yet",
        subtitle = if (hasActiveFilters) {
            "Try a different kitchen name, dish, or culinary category."
        } else {
            "Check back soon as new verified home kitchens join tabخa."
        },
        actionLabel = if (hasActiveFilters) "Reset Filters" else null,
        onAction = if (hasActiveFilters) onResetFilters else null
    )
}

@Composable
private fun KitchenErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Tab5aErrorStateCard(
        title = "Could not load popular kitchens",
        message = message,
        onRetry = onRetry
    )
}