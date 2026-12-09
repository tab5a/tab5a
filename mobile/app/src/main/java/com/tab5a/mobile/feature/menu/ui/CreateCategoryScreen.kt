package com.tab5a.mobile.feature.menu.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.ui.theme.*
import java.util.Locale

private val CatWarmBg = Color(0xFFFAF8F5)
private val CatWarmBorder = Color(0xFFECE6DF)
private val CatSoftPeach = Color(0xFFFDF2EC)

// create category screen inspired by stitch ui (menu-05)
@Composable
fun CreateCategoryScreen(
    items: List<MenuItemDto>,
    isSubmitting: Boolean,
    errorMessage: String?,
    onBackClick: () -> Unit,
    onSaveCategory: (name: String, selectedItemIds: List<Long>) -> Unit
) {
    var categoryName by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }

    val allSelected = items.isNotEmpty() && selectedIds.size == items.size

    Tab5aTheme {
        Scaffold(
            containerColor = CatWarmBg,
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onBackClick, enabled = !isSubmitting) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                        Text(
                            text = "Create Category",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )
                        IconButton(onClick = onBackClick, enabled = !isSubmitting) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Tab5aTextSecondary
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(color = CatWarmBg) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Button(
                            onClick = { onSaveCategory(categoryName, selectedIds) },
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            contentPadding = PaddingValues(),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(Color(0xFFE25525), HarissaRed)
                                    )
                                )
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Save Category",
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = onBackClick, enabled = !isSubmitting) {
                            Text(
                                text = "Cancel and Discard",
                                color = Tab5aTextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (errorMessage != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                color = Tab5aOnError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Category Name *",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary
                            )
                            Text(
                                text = "Max 60 chars",
                                fontSize = 12.sp,
                                color = Tab5aTextSecondary
                            )
                        }
                        OutlinedTextField(
                            value = categoryName,
                            onValueChange = { if (it.length <= 60) categoryName = it },
                            placeholder = { Text("e.g. Sandwiches, Burgers, Offers") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White,
                                unfocusedContainerColor = Color.White,
                                focusedBorderColor = HarissaRed,
                                unfocusedBorderColor = CatWarmBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Assign Dishes",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "(${selectedIds.size} selected)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HarissaRed
                                )
                            }
                            if (items.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        selectedIds = if (allSelected) {
                                            emptyList()
                                        } else {
                                            items.map { it.id }
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (allSelected) "Clear all" else "Select all",
                                        color = HarissaRed,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Select dishes to move into this category",
                            fontSize = 12.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                }

                if (items.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CatWarmBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No dishes yet — you can save this category now and assign dishes later.",
                                fontSize = 13.sp,
                                color = Tab5aTextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(items, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        SelectableDishRow(
                            item = item,
                            isSelected = isSelected,
                            onToggle = {
                                selectedIds = if (isSelected) {
                                    selectedIds - item.id
                                } else {
                                    selectedIds + item.id
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableDishRow(
    item: MenuItemDto,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isSelected) HarissaRed else CatWarmBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) HarissaRed else Color(0xFFF3F4F6)),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // TODO(menu-images): render item.imageKey thumbnail or default placeholder (TAB-17 / TAB-19)
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TahiniIvory),
                contentAlignment = Alignment.Center
            ) {
                val thumbUrl = item.thumbnailUrl?.takeIf { it.isNotBlank() } ?: item.imageUrl
                if (!thumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = item.name.take(2).uppercase(Locale.getDefault()),
                        color = PotBrown,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.category} • ${String.format(Locale.US, "%.0f EGP", item.price)}",
                    fontSize = 12.sp,
                    color = HarissaRed,
                    fontWeight = FontWeight.Medium
                )
            }

            Surface(
                color = CatSoftPeach,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = item.category,
                    color = PotBrown,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun CreateCategoryScreenPreview() {
    val sampleItems = listOf(
        MenuItemDto(
            id = 1L,
            name = "Authentic Egyptian Meat Tagine",
            description = "Slow-cooked Baladi beef",
            price = 190.0,
            category = "Single Portions",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "",
            updatedAt = "",
            imageUrl = null,
            thumbnailUrl = null,
            allergens = emptyList()
        ),
        MenuItemDto(
            id = 2L,
            name = "Family Mahshi & Tagine Feast",
            description = "Serves 4-5",
            price = 380.0,
            category = "Trays & Feasts",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "",
            updatedAt = "",
            imageUrl = null,
            thumbnailUrl = null,
            allergens = emptyList()
        ),
        MenuItemDto(
            id = 3L,
            name = "Baladi Cream Om Ali",
            description = "Dessert",
            price = 75.0,
            category = "Desserts",
            maxQuantityPerOrder = null,
            isSoldOut = false,
            isAvailable = true,
            version = 0L,
            createdAt = "",
            updatedAt = "",
            imageUrl = null,
            thumbnailUrl = null,
            allergens = emptyList()
        )
    )
    CreateCategoryScreen(
        items = sampleItems,
        isSubmitting = false,
        errorMessage = null,
        onBackClick = {},
        onSaveCategory = { _, _ -> }
    )
}
