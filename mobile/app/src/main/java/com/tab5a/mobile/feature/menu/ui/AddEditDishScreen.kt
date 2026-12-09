package com.tab5a.mobile.feature.menu.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.tab5a.mobile.feature.menu.DishImage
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.ui.theme.*
import java.util.Locale
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.tab5a.mobile.feature.menu.DishImageValidator
import com.tab5a.mobile.feature.menu.ImageValidationResult

private val FormWarmBg = Color(0xFFFAF8F5)
private val FormWarmBorder = Color(0xFFECE6DF)
private val FormSoftPeach = Color(0xFFFDF2EC)
private val FormKitchenGreen = Color(0xFF15803D)
private val FormKitchenGreenSoft = Color(0xFFDCFCE7)

// add or edit dish screen matching stitch ui (menu-01 / menu-02)
@Composable
fun AddEditDishScreen(
    initialItem: MenuItemDto? = null,
    categories: List<String> = listOf("Single Portions", "Trays & Feasts", "Desserts"),
    isSubmitting: Boolean,
    errorMessage: String?,
    hasEditConflict: Boolean = false,
    onReloadConflict: () -> Unit = {},
    onBackClick: () -> Unit,
    onAddCategory: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onSubmit: (
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        image: DishImage?,
        allergens: List<String>
    ) -> Unit
) {
    AddEditDishContent(
        title = if (initialItem == null) "Add Dish" else "Edit Dish",
        submitLabel = if (initialItem == null) "Publish Dish" else "Save Changes",
        initialItem = initialItem,
        categories = categories,
        isSubmitting = isSubmitting,
        errorMessage = errorMessage,
        hasEditConflict = hasEditConflict,
        onReloadConflict = onReloadConflict,
        onBackClick = onBackClick,
        onAddCategory = onAddCategory,
        onSubmit = onSubmit
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditDishContent(
    title: String,
    submitLabel: String,
    initialItem: MenuItemDto? = null,
    categories: List<String> = listOf("Single Portions", "Trays & Feasts", "Desserts"),
    isSubmitting: Boolean,
    errorMessage: String?,
    hasEditConflict: Boolean = false,
    onReloadConflict: () -> Unit = {},
    onBackClick: () -> Unit,
    onAddCategory: (String, (String) -> Unit) -> Unit = { _, _ -> },
    onSubmit: (
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        image: DishImage?,
        allergens: List<String>
    ) -> Unit
) {
    val initialPrice = initialItem?.price?.let { price ->
        if (price % 1.0 == 0.0) price.toLong().toString() else String.format(Locale.US, "%.2f", price)
    } ?: ""

    var name by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.name ?: "") }
    var category by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.category ?: "Single Portions") }
    var description by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.description ?: "") }
    var priceText by rememberSaveable(initialItem?.id) { mutableStateOf(initialPrice) }
    var isAvailable by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.isAvailable ?: true) }

    var selectedAllergens by rememberSaveable(initialItem?.id) {
        mutableStateOf(initialItem?.allergens ?: emptyList())
    }

    val context = LocalContext.current
    var selectedImageUri by rememberSaveable(initialItem?.id) { mutableStateOf<Uri?>(null) }
    var imageError by rememberSaveable(initialItem?.id) { mutableStateOf<String?>(null) }
    var selectedMimeType by rememberSaveable(initialItem?.id) { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            when (val result = DishImageValidator.validate(context, uri)) {
                is ImageValidationResult.Valid -> {
                    selectedImageUri = result.uri
                    selectedMimeType = result.mimeType
                    imageError = null
                }
                is ImageValidationResult.Invalid -> {
                    selectedImageUri = null
                    imageError = result.message
                }
            }
        }
    }
    var showNewCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var newCategoryName by rememberSaveable { mutableStateOf("") }

    val availableCategories = (categories + category).distinct()
    val allergenOptions = listOf("DAIRY", "NUTS", "PEANUTS", "GLUTEN", "EGGS", "SOY", "SESAME", "SHELLFISH")

    val defaultCategories = listOf("Single Portions", "Trays & Feasts", "Desserts")

    Tab5aTheme {
        Scaffold(
            containerColor = FormWarmBg,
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
                            text = title,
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
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                DishPhotoUploadCard(
                    selectedImageUri = selectedImageUri,
                    existingImageUrl = initialItem?.imageKey,
                    imageError = imageError,
                    enabled = !isSubmitting,
                    onPickImageClick = {
                        imagePickerLauncher.launch(arrayOf("image/jpeg", "image/png"))
                    }
                )

                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = errorMessage,
                                color = Tab5aOnError,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (hasEditConflict) {
                                TextButton(
                                    onClick = onReloadConflict,
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text(
                                        text = "Reload Menu",
                                        color = Tab5aOnError,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Dish Name *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 120) name = it },
                        placeholder = { Text("e.g. Authentic Egyptian Meat Tagine") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = FormWarmBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Category *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableCategories.forEach { option ->
                            val selected = category == option
                            FilterChip(
                                selected = selected,
                                onClick = { category = option },
                                shape = RoundedCornerShape(50),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = FormWarmBorder,
                                    selectedBorderColor = HarissaRed
                                ),
                                label = {
                                    Text(
                                        text = option,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HarissaRed,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = Tab5aTextPrimary
                                )
                            )
                        }
                        AssistChip(
                            onClick = { showNewCategoryDialog = true },
                            shape = RoundedCornerShape(50),
                            label = {
                                Text(
                                    text = "+ Category",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HarissaRed
                                )
                            }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Description",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextPrimary
                        )
                        Text(
                            text = "${description.length}/300",
                            fontSize = 12.sp,
                            color = Tab5aTextSecondary
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 300) description = it },
                        placeholder = { Text("Describe ingredients, portion size, or clay-pot cooking...") },
                        minLines = 3,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = FormWarmBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Price in EGP *",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        placeholder = { Text("190") },
                        prefix = {
                            Text(
                                text = "EGP ",
                                color = HarissaRed,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = FormWarmBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Allergen Tags",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Tab5aTextPrimary
                        )
                        Text(
                            text = "${selectedAllergens.size} Selected",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HarissaRed
                        )
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        allergenOptions.forEach { tag ->
                            val selected = tag in selectedAllergens
                            val label = tag.lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() }
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedAllergens = if (selected) {
                                        selectedAllergens - tag
                                    } else {
                                        selectedAllergens + tag
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = FormWarmBorder,
                                    selectedBorderColor = HarissaRed
                                ),
                                label = {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = FormSoftPeach,
                                    selectedLabelColor = HarissaRed,
                                    containerColor = Color.White,
                                    labelColor = Tab5aTextPrimary
                                )
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, FormWarmBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = FormKitchenGreenSoft,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = FormKitchenGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Available In Stock",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Text(
                                    text = "Turn off if ingredients run out today",
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = isAvailable,
                            onCheckedChange = { isAvailable = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = HarissaRed
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        val uri = selectedImageUri
                        val mimeType = selectedMimeType
                        var image: DishImage? = null
                        if (uri != null && mimeType != null) {
                            val bytes = runCatching {
                                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            }.getOrNull()
                            if (bytes == null) {
                                imageError = "Couldn't read the photo. Please pick it again."
                                return@Button
                            }
                            image = DishImage(bytes, mimeType)
                        }
                        onSubmit(name, description, priceText, category, isAvailable, image , selectedAllergens)
                    },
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
                                text = submitLabel,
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
            }
        }
    }

    if (showNewCategoryDialog) {
        AlertDialog(
            onDismissRequest = {
                showNewCategoryDialog = false
                newCategoryName = ""
            },
            title = {
                Text("New Category", fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { if (it.length <= 60) newCategoryName = it },
                    placeholder = { Text("e.g. Sandwiches, Burgers, Offers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = newCategoryName.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddCategory(trimmed) { createdName ->
                                category = createdName
                            }
                        }
                        showNewCategoryDialog = false
                        newCategoryName = ""
                    }
                ) {
                    Text("Add", color = HarissaRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNewCategoryDialog = false
                        newCategoryName = ""
                    }
                ) {
                    Text("Cancel", color = Tab5aTextSecondary)
                }
            }
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun AddEditDishScreenPreview() {
    AddEditDishContent(
        title = "Add Dish",
        submitLabel = "Publish Dish",
        isSubmitting = false,
        errorMessage = null,
        onBackClick = {},
        onSubmit = { _, _, _, _, _, _ , _-> }
    )
}
