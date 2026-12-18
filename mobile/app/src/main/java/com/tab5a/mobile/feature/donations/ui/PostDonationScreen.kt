package com.tab5a.mobile.feature.donations.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.R
import com.tab5a.mobile.core.network.MenuItemDto
import com.tab5a.mobile.feature.donations.DonationFormDraft
import com.tab5a.mobile.feature.donations.DonationPhotoData
import com.tab5a.mobile.feature.donations.DonationSource
import com.tab5a.mobile.feature.donations.DonationUnitOption
import com.tab5a.mobile.feature.donations.VendorDonationsViewModel
import com.tab5a.mobile.feature.menu.DishImageValidator
import com.tab5a.mobile.feature.menu.ImageValidationResult
import com.tab5a.mobile.ui.components.DishImage
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TIME_DISPLAY_FMT = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostDonationScreen(
    viewModel: VendorDonationsViewModel,
    menuItems: List<MenuItemDto>,
    onBackClick: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val draft = state.draft
    val isEditing = draft.editingDonationId != null
    val context = LocalContext.current

    var selectedPhotoUri by rememberSaveable(draft.editingDonationId) { mutableStateOf<Uri?>(null) }
    var selectedPhotoMime by rememberSaveable(draft.editingDonationId) { mutableStateOf<String?>(null) }
    var photoError by rememberSaveable(draft.editingDonationId) { mutableStateOf<String?>(null) }
    var dishMenuExpanded by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            when (val res = DishImageValidator.validate(context, uri)) {
                is ImageValidationResult.Valid -> {
                    selectedPhotoUri = res.uri
                    selectedPhotoMime = res.mimeType
                    photoError = null
                    viewModel.updateDraft { it.copy(clearPhoto = false) }
                }
                is ImageValidationResult.Invalid -> {
                    selectedPhotoUri = null
                    photoError = res.message
                }
            }
        }
    }

    val todayCairo = remember { LocalDate.now(DonationFormDraft.CAIRO_ZONE) }
    val selectedDate = remember(draft.pickupDateIso) {
        runCatching { LocalDate.parse(draft.pickupDateIso) }.getOrDefault(todayCairo)
    }

    Tab5aTheme {
        Scaffold(
            containerColor = Tab5aBackground,
            topBar = {
                Surface(color = Tab5aSurface, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(60.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = onBackClick, enabled = !state.isSubmitting) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back", tint = Tab5aTextPrimary)
                            }
                            Text(
                                text = if (isEditing) "Edit Donation" else "Donate Extra Meals",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(color = PistachioWash, shape = CircleShape, modifier = Modifier.padding(end = 8.dp)) {
                            Text(
                                text = "Tab5a Bzyada",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ToastedPistachio,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(color = Tab5aSurface, shadowElevation = 6.dp) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = Tab5aBorder)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Button(
                                enabled = !state.isSubmitting,
                                onClick = {
                                    var photo: DonationPhotoData? = null
                                    val uri = selectedPhotoUri
                                    val mime = selectedPhotoMime
                                    if (uri != null && mime != null) {
                                        val bytes = runCatching {
                                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                        }.getOrNull()
                                        if (bytes == null) {
                                            photoError = "Could not read selected photo. Please pick it again."
                                            return@Button
                                        }
                                        photo = DonationPhotoData(bytes, mime)
                                    }
                                    viewModel.submitDraft(photo, onSuccess = onSaved)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PomegranateRuby),
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                            ) {
                                if (state.isSubmitting) {
                                    CircularProgressIndicator(color = Tab5aSurface, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_volunteer_activism),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isEditing) "Save Changes" else "Publish Donation Batch",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                state.formError?.let { err ->
                    Surface(color = Tab5aErrorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = err,
                            color = Tab5aOnError,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // 1. Source Toggle Pill
                Surface(color = Tab5aFieldBackground, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(
                            DonationSource.MENU to "Pick from My Menu",
                            DonationSource.CUSTOM to "Custom Extra Meal"
                        ).forEach { (source, label) ->
                            val selected = draft.source == source
                            Surface(
                                color = if (selected) PomegranateRuby else Color.Transparent,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !state.isSubmitting) {
                                        viewModel.updateDraft { cur ->
                                            if (source == DonationSource.CUSTOM) {
                                                cur.copy(source = source, menuDishId = null)
                                            } else {
                                                cur.copy(source = source)
                                            }
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Tab5aSurface else Tab5aTextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Meal Photo Upload Box
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, if (photoError != null) Tab5aOnError else Tab5aBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !state.isSubmitting) {
                            imagePicker.launch(arrayOf("image/jpeg", "image/png"))
                        }
                ) {
                    val existingUrl = draft.existingPhotoUrl.takeIf { !draft.clearPhoto }
                    when {
                        selectedPhotoUri != null -> {
                            AsyncImage(
                                model = selectedPhotoUri,
                                contentDescription = "Selected meal photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                            )
                        }
                        !existingUrl.isNullOrBlank() -> {
                            DishImage(
                                imageUrl = existingUrl,
                                contentDescription = "Meal photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                            )
                        }
                        else -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(RosewaterWash),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_add_a_photo),
                                        contentDescription = null,
                                        tint = PomegranateRuby,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Text(
                                    text = "Add a quick photo of packaged meals",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Text(
                                    text = "Optional • JPEG/PNG, max 5 MB",
                                    fontSize = 11.5.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                    }
                }
                photoError?.let { Text(it, color = Tab5aOnError, fontSize = 12.sp) }

                // 3. Meal Details Card
                Surface(
                    color = Tab5aSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Dish Name *", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            if (draft.source == DonationSource.MENU && menuItems.isNotEmpty()) {
                                Box {
                                    Surface(
                                        color = Tab5aFieldBackground,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable(enabled = !state.isSubmitting) { dishMenuExpanded = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_restaurant_menu),
                                                contentDescription = null,
                                                tint = PomegranateRuby,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = draft.title.ifBlank { "Choose a dish from your menu" },
                                                fontSize = 14.sp,
                                                color = if (draft.title.isBlank()) Tab5aTextSecondary else Tab5aTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Tab5aTextSecondary)
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = dishMenuExpanded,
                                        onDismissRequest = { dishMenuExpanded = false },
                                        modifier = Modifier.fillMaxWidth(0.86f)
                                    ) {
                                        menuItems.forEach { dish ->
                                            DropdownMenuItem(
                                                text = { Text(dish.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                onClick = {
                                                    dishMenuExpanded = false
                                                    selectedPhotoUri = null
                                                    viewModel.updateDraft {
                                                        it.copy(
                                                            menuDishId = dish.id,
                                                            title = dish.name,
                                                            existingPhotoUrl = dish.imageUrl ?: dish.thumbnailUrl,
                                                            clearPhoto = false
                                                        )
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = draft.title,
                                    onValueChange = { if (it.length <= 140) viewModel.updateDraft { d -> d.copy(title = it) } },
                                    placeholder = { Text("e.g. Molokhia & Vermicelli Rice Bowls") },
                                    singleLine = true,
                                    enabled = !state.isSubmitting,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = Tab5aFieldBackground,
                                        unfocusedContainerColor = Tab5aFieldBackground,
                                        focusedBorderColor = PomegranateRuby,
                                        unfocusedBorderColor = Color.Transparent
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        // Quantity stepper & unit pills
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Quantity & Unit", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(color = Tab5aFieldBackground, shape = CircleShape) {
                                    Row(
                                        modifier = Modifier.padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            color = Tab5aSurface,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !state.isSubmitting && draft.quantity > 1) {
                                                    viewModel.updateDraft { it.copy(quantity = (it.quantity - 1).coerceAtLeast(1)) }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                                            }
                                        }
                                        Text(
                                            text = draft.quantity.toString(),
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Tab5aTextPrimary,
                                            modifier = Modifier.widthIn(min = 26.dp),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                        )
                                        Surface(
                                            color = PomegranateRuby,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !state.isSubmitting) {
                                                    viewModel.updateDraft { it.copy(quantity = it.quantity + 1) }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("+", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Tab5aSurface)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    DonationUnitOption.entries.forEach { unit ->
                                        val selected = draft.unit == unit
                                        Surface(
                                            color = if (selected) PomegranateRuby else Tab5aFieldBackground,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .heightIn(min = 38.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = !state.isSubmitting) {
                                                    viewModel.updateDraft { it.copy(unit = unit) }
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = unit.label,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) Tab5aSurface else Tab5aTextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Notes
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Notes (Optional)", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            OutlinedTextField(
                                value = draft.notes,
                                onValueChange = { if (it.length <= 500) viewModel.updateDraft { d -> d.copy(notes = it) } },
                                placeholder = { Text("Allergens, reheating instructions, or packaging notes...") },
                                maxLines = 3,
                                enabled = !state.isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Tab5aFieldBackground,
                                    unfocusedContainerColor = Tab5aFieldBackground,
                                    focusedBorderColor = PomegranateRuby,
                                    unfocusedBorderColor = Color.Transparent
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 4. Dietary & Packaging Chips
                Surface(
                    color = Tab5aSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Dietary & Packaging", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DonationFormDraft.ALL_TAGS.forEach { tag ->
                                val active = tag in draft.tags
                                Surface(
                                    color = if (active) PistachioWash else Tab5aFieldBackground,
                                    shape = CircleShape,
                                    border = if (active) BorderStroke(1.dp, ToastedPistachio.copy(alpha = 0.4f)) else null,
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !state.isSubmitting) {
                                            viewModel.updateDraft { d ->
                                                d.copy(tags = if (active) d.tags - tag else d.tags + tag)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (active) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = ToastedPistachio, modifier = Modifier.size(15.dp))
                                        }
                                        Text(
                                            text = tag,
                                            fontSize = 12.sp,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            color = if (active) ToastedPistachio else Tab5aTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Recipient Selection
                Surface(
                    color = Tab5aSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Select Recipient", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                        RecipientRadioRow(
                            title = "Nearest Verified Charity (Recommended)",
                            subtitle = "Auto-matches the closest verified Alexandria hub",
                            trailing = null,
                            verified = true,
                            selected = draft.recipientType == "NEAREST_CHARITY",
                            onClick = { viewModel.updateDraft { it.copy(recipientType = "NEAREST_CHARITY", partnerId = null) } }
                        )
                        state.partners.forEach { partner ->
                            val selected = draft.recipientType == "SPECIFIC_PARTNER" && draft.partnerId == partner.id
                            RecipientRadioRow(
                                title = "${partner.name} – ${partner.branchArea}",
                                subtitle = null,
                                trailing = partner.distanceKm?.let { String.format(Locale.US, "%.1f km", it) },
                                verified = false,
                                selected = selected,
                                onClick = { viewModel.updateDraft { it.copy(recipientType = "SPECIFIC_PARTNER", partnerId = partner.id) } }
                            )
                        }
                        RecipientRadioRow(
                            title = "Verified Local Neighbors",
                            subtitle = null,
                            trailing = "Nearby",
                            verified = false,
                            selected = draft.recipientType == "LOCAL_NEIGHBORS",
                            onClick = { viewModel.updateDraft { it.copy(recipientType = "LOCAL_NEIGHBORS", partnerId = null) } }
                        )
                    }
                }

                // 6. Pickup Window & Handoff
                Surface(
                    color = Tab5aSurface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Pickup Window", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                            Surface(color = Tab5aFieldBackground, shape = CircleShape) {
                                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    listOf(
                                        todayCairo to "Today",
                                        todayCairo.plusDays(1) to "Tomorrow"
                                    ).forEach { (date, label) ->
                                        val active = selectedDate == date
                                        Surface(
                                            color = if (active) PomegranateRuby else Color.Transparent,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable(enabled = !state.isSubmitting) {
                                                    viewModel.updateDraft { it.copy(pickupDateIso = date.toString()) }
                                                }
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (active) Tab5aSurface else Tab5aTextSecondary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                    val isCustom = selectedDate != todayCairo && selectedDate != todayCairo.plusDays(1)
                                    Surface(
                                        color = if (isCustom) PomegranateRuby else Color.Transparent,
                                        shape = CircleShape,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(enabled = !state.isSubmitting) {
                                                DatePickerDialog(context, { _, y, m, d ->
                                                    viewModel.updateDraft { it.copy(pickupDateIso = LocalDate.of(y, m + 1, d).toString()) }
                                                }, selectedDate.year, selectedDate.monthValue - 1, selectedDate.dayOfMonth).show()
                                            }
                                    ) {
                                        Text(
                                            text = if (isCustom) DateTimeFormatter.ofPattern("MMM d", Locale.US).format(selectedDate) else "Date",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCustom) Tab5aSurface else Tab5aTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            TimePickerTile(
                                label = "FROM",
                                hm = draft.startTimeHm,
                                enabled = !state.isSubmitting,
                                onPicked = { picked -> viewModel.updateDraft { it.copy(startTimeHm = picked) } },
                                modifier = Modifier.weight(1f)
                            )
                            TimePickerTile(
                                label = "TO",
                                hm = draft.endTimeHm,
                                enabled = !state.isSubmitting,
                                onPicked = { picked -> viewModel.updateDraft { it.copy(endTimeHm = picked) } },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(color = Tab5aFieldBackground, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    "PICKUP" to "Volunteer Pickup",
                                    "DROP_OFF" to "I'll Drop Off"
                                ).forEach { (mode, label) ->
                                    val active = draft.handoffMode == mode
                                    Surface(
                                        color = if (active) Tab5aSurface else Color.Transparent,
                                        shape = CircleShape,
                                        shadowElevation = if (active) 1.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp)
                                            .clip(CircleShape)
                                            .clickable(enabled = !state.isSubmitting) {
                                                viewModel.updateDraft { it.copy(handoffMode = mode) }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                color = if (active) Tab5aTextPrimary else Tab5aTextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Required Food Safety Checkbox
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Tab5aBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !state.isSubmitting) {
                            viewModel.updateDraft { it.copy(safetyConfirmed = !it.safetyConfirmed) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Checkbox(
                            checked = draft.safetyConfirmed,
                            onCheckedChange = { checked -> viewModel.updateDraft { it.copy(safetyConfirmed = checked) } },
                            enabled = !state.isSubmitting,
                            colors = CheckboxDefaults.colors(checkedColor = ToastedPistachio)
                        )
                        Text(
                            text = "I confirm these meals were freshly prepared today and safely sealed for consumption.",
                            fontSize = 12.5.sp,
                            color = Tab5aTextPrimary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun RecipientRadioRow(
    title: String,
    subtitle: String?,
    trailing: String?,
    verified: Boolean,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) PistachioWash.copy(alpha = 0.6f) else Tab5aFieldBackground,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) BorderStroke(1.dp, ToastedPistachio) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = ToastedPistachio)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = Tab5aTextPrimary,
                    maxLines = 2
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, fontSize = 11.sp, color = Tab5aTextSecondary)
                }
            }
            if (verified) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_verified),
                    contentDescription = null,
                    tint = ToastedPistachio,
                    modifier = Modifier.size(18.dp).padding(end = 4.dp)
                )
            } else if (!trailing.isNullOrBlank()) {
                Text(
                    text = trailing,
                    fontSize = 11.5.sp,
                    color = Tab5aTextSecondary,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun TimePickerTile(
    label: String,
    hm: String,
    enabled: Boolean,
    onPicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val parsed = runCatching { LocalTime.parse(hm) }.getOrElse { LocalTime.of(16, 30) }
    Surface(
        color = Tab5aFieldBackground,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) {
                TimePickerDialog(context, { _, h, m ->
                    onPicked(String.format(Locale.US, "%02d:%02d", h, m))
                }, parsed.hour, parsed.minute, false).show()
            }
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
            Text(TIME_DISPLAY_FMT.format(parsed), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
        }
    }
}
