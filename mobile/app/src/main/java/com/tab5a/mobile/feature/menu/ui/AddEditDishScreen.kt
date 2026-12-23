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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import com.tab5a.mobile.core.network.VendorOptionDto
import com.tab5a.mobile.core.network.VendorOptionGroupDto
import com.tab5a.mobile.ui.theme.*
import java.util.Locale
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.tab5a.mobile.feature.menu.DishImageValidator
import com.tab5a.mobile.feature.menu.ImageValidationResult
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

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
    initialOptionGroups: List<VendorOptionGroupDto> = emptyList(),
    isLoadingOptions: Boolean = false,
    onSubmit: (
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        image: DishImage?,
        allergens: List<String>,
        offerPriceText: String,
        offerEndsAtText: String,
        dailyBatchLimitText: String,
        optionGroups: List<VendorOptionGroupDto>,
        costPriceText: String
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
        initialOptionGroups = initialOptionGroups,
        isLoadingOptions = isLoadingOptions,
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
    initialOptionGroups: List<VendorOptionGroupDto> = emptyList(),
    isLoadingOptions: Boolean = false,
    onSubmit: (
        name: String,
        description: String,
        priceText: String,
        category: String,
        isAvailable: Boolean,
        image: DishImage?,
        allergens: List<String>,
        offerPriceText: String,
        offerEndsAtText: String,
        dailyBatchLimitText: String,
        optionGroups: List<VendorOptionGroupDto>,
        costPriceText: String
    ) -> Unit
) {
    val initialPrice = initialItem?.price?.let { price ->
        if (price % 1.0 == 0.0) price.toLong().toString() else String.format(Locale.US, "%.2f", price)
    } ?: ""
    val initialOfferPrice = initialItem?.offerPrice?.let { price ->
        if (price % 1.0 == 0.0) price.toLong().toString() else String.format(Locale.US, "%.2f", price)
    } ?: ""
    val initialCostPrice = initialItem?.costPrice?.let { cost ->
        if (cost % 1.0 == 0.0) cost.toLong().toString() else String.format(Locale.US, "%.2f", cost)
    } ?: ""

    var name by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.name ?: "") }
    var category by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.category ?: "Single Portions") }
    var description by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.description ?: "") }
    var priceText by rememberSaveable(initialItem?.id) { mutableStateOf(initialPrice) }
    var costPriceText by rememberSaveable(initialItem?.id) { mutableStateOf(initialCostPrice) }
    var dailyBatchLimitText by rememberSaveable(initialItem?.id) {
        mutableStateOf(initialItem?.dailyBatchLimit?.toString() ?: "")
    }
    var showDailyLimitError by rememberSaveable(initialItem?.id) { mutableStateOf(false) }
    var offerPriceText by rememberSaveable(initialItem?.id) { mutableStateOf(initialOfferPrice) }
    var offerEndsAtText by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.offerEndsAt ?: "") }
    var showOfferErrors by rememberSaveable(initialItem?.id) { mutableStateOf(false) }
    var isAvailable by rememberSaveable(initialItem?.id) { mutableStateOf(initialItem?.isAvailable ?: true) }
    var optionGroups by remember(initialItem?.id, initialOptionGroups) {
        mutableStateOf(initialOptionGroups.map { it.toEditable() })
    }
    var showOptionErrors by rememberSaveable(initialItem?.id) { mutableStateOf(false) }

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
                    existingImageUrl = initialItem?.imageUrl,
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

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ingredient Cost / COGS (Optional)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    OutlinedTextField(
                        value = costPriceText,
                        onValueChange = { costPriceText = it },
                        placeholder = { Text("e.g. 95 (optional)") },
                        prefix = {
                            Text(
                                text = "EGP ",
                                color = ToastedPistachio,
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
                    Text(
                        text = "Private to your kitchen. Used to calculate net profit & margin in My Analytics.",
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary
                    )
                }

                val dailyLimitTrimmed = dailyBatchLimitText.trim()
                val dailyLimitError = if (dailyLimitTrimmed.isEmpty()) {
                    null
                } else {
                    val parsed = dailyLimitTrimmed.toIntOrNull()
                    if (parsed == null || parsed <= 0) "Enter a positive whole number or leave empty for unlimited" else null
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Daily preparation limit (portions)",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    OutlinedTextField(
                        value = dailyBatchLimitText,
                        onValueChange = { dailyBatchLimitText = it.filter { ch -> ch.isDigit() } },
                        placeholder = { Text("Unlimited (leave empty)") },
                        singleLine = true,
                        isError = showDailyLimitError && dailyLimitError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = HarissaRed,
                            unfocusedBorderColor = FormWarmBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = if (showDailyLimitError && dailyLimitError != null) {
                            dailyLimitError
                        } else {
                            "Max portions across all orders today (Cairo time). Separate from max quantity per order."
                        },
                        fontSize = 12.sp,
                        color = if (showDailyLimitError && dailyLimitError != null) Tab5aOnError else Tab5aTextSecondary
                    )
                }

                val offerPriceError = computeOfferPriceError(priceText, offerPriceText, offerEndsAtText)
                val offerEndsAtError = computeOfferEndsAtError(offerEndsAtText)

                OfferSectionCard(
                    offerPriceText = offerPriceText,
                    offerEndsAtText = offerEndsAtText,
                    offerPriceError = if (showOfferErrors) offerPriceError else null,
                    offerEndsAtError = if (showOfferErrors) offerEndsAtError else null,
                    enabled = !isSubmitting,
                    onOfferPriceChange = {
                        offerPriceText = it
                        showOfferErrors = true
                    },
                    onPickEndDateTime = {
                        val zone = ZoneId.systemDefault()
                        val initialZdt = runCatching { Instant.parse(offerEndsAtText).atZone(zone) }
                            .getOrElse { ZonedDateTime.now(zone).plusHours(2) }
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                TimePickerDialog(
                                    context,
                                    { _, hour, minute ->
                                        val picked = ZonedDateTime.of(
                                            LocalDate.of(year, month + 1, day),
                                            LocalTime.of(hour, minute),
                                            zone
                                        )
                                        offerEndsAtText = picked.toInstant().toString()
                                        showOfferErrors = true
                                    },
                                    initialZdt.hour,
                                    initialZdt.minute,
                                    true
                                ).show()
                            },
                            initialZdt.year,
                            initialZdt.monthValue - 1,
                            initialZdt.dayOfMonth
                        ).show()
                    },
                    onClearOffer = {
                        offerPriceText = ""
                        offerEndsAtText = ""
                        showOfferErrors = false
                    }
                )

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

                DishOptionsSection(
                    groups = optionGroups,
                    isLoading = isLoadingOptions,
                    showErrors = showOptionErrors,
                    enabled = !isSubmitting,
                    onGroupsChange = {
                        optionGroups = it
                        showOptionErrors = true
                    }
                )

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
                        val offerPriceErr = computeOfferPriceError(priceText, offerPriceText, offerEndsAtText)
                        val offerEndsErr = computeOfferEndsAtError(offerEndsAtText)
                        if (dailyLimitError != null) {
                            showDailyLimitError = true
                            return@Button
                        }
                        if (offerPriceErr != null || offerEndsErr != null) {
                            showOfferErrors = true
                            return@Button
                        }
                        if (optionGroups.any { it.validationError() != null }) {
                            showOptionErrors = true
                            return@Button
                        }
                        onSubmit(
                            name,
                            description,
                            priceText,
                            category,
                            isAvailable,
                            image,
                            selectedAllergens,
                            offerPriceText,
                            offerEndsAtText,
                            dailyBatchLimitText,
                            optionGroups.map { it.toDto() },
                            costPriceText
                        )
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
        onSubmit = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
    )
}

private data class EditableOption(
    val id: Long = 0,
    val name: String = "",
    val extraPriceText: String = "0"
)

private data class EditableOptionGroup(
    val id: Long = 0,
    val name: String = "",
    val isRequired: Boolean = false,
    val minSelectText: String = "0",
    val maxSelectText: String = "1",
    val options: List<EditableOption> = listOf(EditableOption())
) {
    fun validationError(): String? {
        if (name.trim().isEmpty()) return "Group name is required"
        if (options.isEmpty()) return "Add at least one option"
        val min = minSelectText.trim().toIntOrNull() ?: return "Min must be a number"
        val max = maxSelectText.trim().toIntOrNull() ?: return "Max must be a number"
        if (min < 0 || max < 1 || min > max) return "Min must be <= Max and Max >= 1"
        if (isRequired && min < 1) return "Required group needs Min >= 1"
        if (max > options.size) return "Max cannot exceed ${options.size} options"
        options.forEach { opt ->
            if (opt.name.trim().isEmpty()) return "Each option needs a name"
            val extra = opt.extraPriceText.trim().ifEmpty { "0" }.toDoubleOrNull()
                ?: return "Invalid extra price"
            if (extra < 0.0) return "Extra price cannot be negative"
        }
        return null
    }

    fun toDto(): VendorOptionGroupDto = VendorOptionGroupDto(
        id = id,
        name = name.trim(),
        isRequired = isRequired,
        minSelect = minSelectText.trim().toIntOrNull() ?: 0,
        maxSelect = maxSelectText.trim().toIntOrNull() ?: 1,
        options = options.map { opt ->
            VendorOptionDto(
                id = opt.id,
                name = opt.name.trim(),
                extraPrice = opt.extraPriceText.trim().ifEmpty { "0" }.toDoubleOrNull() ?: 0.0
            )
        }
    )
}

private fun VendorOptionGroupDto.toEditable(): EditableOptionGroup = EditableOptionGroup(
    id = id,
    name = name,
    isRequired = isRequired,
    minSelectText = minSelect.toString(),
    maxSelectText = maxSelect.toString(),
    options = options.map { opt ->
        EditableOption(
            id = opt.id,
            name = opt.name,
            extraPriceText = if (opt.extraPrice % 1.0 == 0.0) {
                opt.extraPrice.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", opt.extraPrice)
            }
        )
    }
)

@Composable
private fun DishOptionsSection(
    groups: List<EditableOptionGroup>,
    isLoading: Boolean,
    showErrors: Boolean,
    enabled: Boolean,
    onGroupsChange: (List<EditableOptionGroup>) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Options (Optional)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            TextButton(
                onClick = { onGroupsChange(groups + EditableOptionGroup()) },
                enabled = enabled
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = HarissaRed)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Group", color = HarissaRed, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = HarissaRed)
        }

        groups.forEachIndexed { groupIdx, group ->
            val groupError = if (showErrors) group.validationError() else null
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (groupError != null) Tab5aOnError else FormWarmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedTextField(
                            value = group.name,
                            onValueChange = { newName ->
                                onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(name = newName) else g })
                            },
                            enabled = enabled,
                            label = { Text("Group Name (e.g. Size)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (groupIdx > 0) {
                                    val mutable = groups.toMutableList()
                                    val item = mutable.removeAt(groupIdx)
                                    mutable.add(groupIdx - 1, item)
                                    onGroupsChange(mutable)
                                }
                            },
                            enabled = enabled && groupIdx > 0
                        ) {
                            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move group up")
                        }
                        IconButton(
                            onClick = {
                                if (groupIdx < groups.lastIndex) {
                                    val mutable = groups.toMutableList()
                                    val item = mutable.removeAt(groupIdx)
                                    mutable.add(groupIdx + 1, item)
                                    onGroupsChange(mutable)
                                }
                            },
                            enabled = enabled && groupIdx < groups.lastIndex
                        ) {
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move group down")
                        }
                        IconButton(
                            onClick = { onGroupsChange(groups.filterIndexed { i, _ -> i != groupIdx }) },
                            enabled = enabled
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove group", tint = Tab5aTextSecondary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(
                                checked = group.isRequired,
                                onCheckedChange = { req ->
                                    val updatedMin = if (req && (group.minSelectText.toIntOrNull() ?: 0) < 1) "1" else group.minSelectText
                                    onGroupsChange(groups.mapIndexed { i, g ->
                                        if (i == groupIdx) g.copy(isRequired = req, minSelectText = updatedMin) else g
                                    })
                                },
                                enabled = enabled
                            )
                            Text("Required", fontSize = 13.sp, color = Tab5aTextPrimary)
                        }
                        OutlinedTextField(
                            value = group.minSelectText,
                            onValueChange = { v ->
                                onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(minSelectText = v) else g })
                            },
                            enabled = enabled,
                            label = { Text("Min") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(72.dp)
                        )
                        OutlinedTextField(
                            value = group.maxSelectText,
                            onValueChange = { v ->
                                onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(maxSelectText = v) else g })
                            },
                            enabled = enabled,
                            label = { Text("Max") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(72.dp)
                        )
                    }

                    group.options.forEachIndexed { optIdx, option ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = option.name,
                                onValueChange = { v ->
                                    val updatedOpts = group.options.mapIndexed { j, o -> if (j == optIdx) o.copy(name = v) else o }
                                    onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(options = updatedOpts) else g })
                                },
                                enabled = enabled,
                                label = { Text("Option") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = option.extraPriceText,
                                onValueChange = { v ->
                                    val updatedOpts = group.options.mapIndexed { j, o -> if (j == optIdx) o.copy(extraPriceText = v) else o }
                                    onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(options = updatedOpts) else g })
                                },
                                enabled = enabled,
                                label = { Text("+EGP") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.width(88.dp)
                            )
                            IconButton(
                                onClick = {
                                    val updatedOpts = group.options.filterIndexed { j, _ -> j != optIdx }
                                    onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(options = updatedOpts) else g })
                                },
                                enabled = enabled
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Remove option", modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            val updatedOpts = group.options + EditableOption()
                            onGroupsChange(groups.mapIndexed { i, g -> if (i == groupIdx) g.copy(options = updatedOpts) else g })
                        },
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("+ Add Option", color = HarissaRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    if (groupError != null) {
                        Text(text = groupError, color = Tab5aOnError, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

private fun computeOfferPriceError(
    priceText: String,
    offerPriceText: String,
    offerEndsAtText: String
): String? {
    val trimmedOffer = offerPriceText.trim()
    if (trimmedOffer.isEmpty()) {
        return if (offerEndsAtText.isNotBlank()) "Enter an offer price or clear the end time" else null
    }
    val offerPrice = trimmedOffer.toDoubleOrNull()
        ?: return "Enter a valid offer price greater than 0"
    if (offerPrice <= 0.0) return "Offer price must be greater than 0"
    val regularPrice = priceText.trim().toDoubleOrNull()
    if (regularPrice != null && regularPrice > 0.0 && offerPrice >= regularPrice) {
        return "Offer price must be lower than regular price"
    }
    return null
}

private fun computeOfferEndsAtError(offerEndsAtText: String): String? {
    val trimmed = offerEndsAtText.trim()
    if (trimmed.isEmpty()) return null
    val parsed = runCatching { Instant.parse(trimmed) }.getOrNull()
        ?: return "Invalid offer end time"
    return if (!parsed.isAfter(Instant.now())) "Offer end time must be in the future" else null
}

private fun formatOfferEndsAtDisplay(offerEndsAtText: String): String {
    val parsed = runCatching { Instant.parse(offerEndsAtText.trim()) }.getOrNull() ?: return ""
    val local = parsed.atZone(ZoneId.systemDefault())
    return local.format(DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm", Locale.US))
}

@Composable
private fun OfferSectionCard(
    offerPriceText: String,
    offerEndsAtText: String,
    offerPriceError: String?,
    offerEndsAtError: String?,
    enabled: Boolean,
    onOfferPriceChange: (String) -> Unit,
    onPickEndDateTime: () -> Unit,
    onClearOffer: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, FormWarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offer (Optional)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                if (offerPriceText.isNotBlank() || offerEndsAtText.isNotBlank()) {
                    TextButton(
                        onClick = onClearOffer,
                        enabled = enabled,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            text = "Clear Offer",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HarissaRed
                        )
                    }
                }
            }

            OutlinedTextField(
                value = offerPriceText,
                onValueChange = onOfferPriceChange,
                enabled = enabled,
                isError = offerPriceError != null,
                label = { Text("Offer Price (EGP)") },
                placeholder = { Text("150") },
                prefix = {
                    Text(
                        text = "EGP ",
                        color = HarissaRed,
                        fontWeight = FontWeight.Bold
                    )
                },
                supportingText = offerPriceError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = HarissaRed,
                    unfocusedBorderColor = FormWarmBorder
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Offer End Date & Time (Optional)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tab5aTextSecondary
                )
                OutlinedButton(
                    onClick = onPickEndDateTime,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (offerEndsAtError != null) Tab5aOnError else FormWarmBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val label = if (offerEndsAtText.isBlank()) {
                        "Set end date & time (leave empty for no expiry)"
                    } else {
                        "Ends: ${formatOfferEndsAtDisplay(offerEndsAtText)}"
                    }
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        color = if (offerEndsAtText.isBlank()) Tab5aTextSecondary else Tab5aTextPrimary
                    )
                }
                if (offerEndsAtError != null) {
                    Text(
                        text = offerEndsAtError,
                        fontSize = 12.sp,
                        color = Tab5aOnError
                    )
                }
            }
        }
    }
}
