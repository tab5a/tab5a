package com.tab5a.mobile.feature.kitchen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.CustomerMenuItemDto
import com.tab5a.mobile.core.network.MenuOptionGroupDto
import com.tab5a.mobile.feature.kitchen.CartSelection
import com.tab5a.mobile.feature.kitchen.ItemSelection
import com.tab5a.mobile.feature.kitchen.KitchenFormatters
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.PotBrown
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.TahiniIvory
import java.util.Locale

/**
 * Item page for dishes with options (KIT-03.2 / TAB-226): photo header, option groups and a pinned
 * quantity + Add to cart bar. Add to cart is enabled once every required group is filled.
 */
@Composable
fun ItemOptionsPage(
    item: CustomerMenuItemDto,
    onClose: () -> Unit,
    onAddToCart: (CartSelection) -> Unit,
    isAddingToCart: Boolean = false,
    // ORD-01 (TAB-311): the kitchen isn't taking orders; Add to cart is disabled and shows this
    closedLabel: String? = null,
    modifier: Modifier = Modifier
) {
    var selection by rememberSaveable(item.id, stateSaver = selectionSaver(item)) { mutableStateOf(ItemSelection(item)) }

    Column(modifier = modifier.background(Tab5aBackground)) {
        LazyColumn(modifier = Modifier.weight(1f)) {
            item(key = "photo") {
                Box {
                    ItemPhoto(item = item, height = 240)
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(40.dp)
                    ) {
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                    }
                }
            }
            item(key = "info") {
                ItemInfo(item = item, modifier = Modifier.padding(16.dp))
                HorizontalDivider(color = Tab5aBorder, thickness = 6.dp)
            }
            items(item.optionGroups, key = { "group-${it.id}" }) { group ->
                OptionGroupSection(
                    group = group,
                    selection = selection,
                    onToggle = { optionId -> selection = selection.toggle(group.id, optionId) }
                )
                HorizontalDivider(color = Tab5aBorder, thickness = 6.dp)
            }
        }
        AddToCartBar(
            selection = selection,
            onQuantityChange = { selection = it },
            isAdding = isAddingToCart,
            closedLabel = closedLabel,
            onAddToCart = { selection.toCartSelection()?.let(onAddToCart) }
        )
    }
}

/** Bottom sheet for dishes without options (KIT-03.1 / TAB-225). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemBottomSheet(
    item: CustomerMenuItemDto,
    onDismiss: () -> Unit,
    onAddToCart: (CartSelection) -> Unit,
    isAddingToCart: Boolean = false,
    // ORD-01 (TAB-311): the kitchen isn't taking orders; Add to cart is disabled and shows this
    closedLabel: String? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selection by rememberSaveable(item.id, stateSaver = selectionSaver(item)) { mutableStateOf(ItemSelection(item)) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Tab5aBackground
    ) {
        Column {
            ItemPhoto(
                item = item,
                height = 200,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            ItemInfo(item = item, modifier = Modifier.padding(16.dp))
            AddToCartBar(
                selection = selection,
                onQuantityChange = { selection = it },
                isAdding = isAddingToCart,
                closedLabel = closedLabel,
                onAddToCart = { selection.toCartSelection()?.let(onAddToCart) }
            )
        }
    }
}

/** Keeps the picked options and quantity across a rotation (stored as plain numbers). */
private fun selectionSaver(item: CustomerMenuItemDto): Saver<ItemSelection, LongArray> = Saver(
    save = { it.toSaved() },
    restore = { ItemSelection.fromSaved(item, it) }
)

@Composable
private fun ItemPhoto(item: CustomerMenuItemDto, height: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp)
            .background(TahiniIvory),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = item.name.take(1).uppercase(Locale.getDefault()),
            fontSize = 56.sp,
            fontWeight = FontWeight.Bold,
            color = PotBrown.copy(alpha = 0.4f)
        )
        if (!item.imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ItemInfo(item: CustomerMenuItemDto, modifier: Modifier = Modifier) {
    val hasOffer = item.offerPrice != null && item.offerPrice < item.price
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = item.name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
        if (item.description.isNotBlank()) {
            Text(text = item.description, fontSize = 14.sp, lineHeight = 20.sp, color = Tab5aTextSecondary)
        }
        KitchenFormatters.allergens(item.allergens)?.let {
            Text(text = it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PotBrown)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = KitchenFormatters.money(if (hasOffer) item.offerPrice!! else item.price),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = if (hasOffer) HarissaRed else Tab5aTextPrimary
            )
            if (hasOffer) {
                Text(
                    text = KitchenFormatters.money(item.price),
                    fontSize = 14.sp,
                    color = Tab5aTextSecondary,
                    textDecoration = TextDecoration.LineThrough
                )
            }
            val soldOut = item.isSoldOut || (item.remainingDailyPortions != null && item.remainingDailyPortions <= 0)
            if (soldOut) {
                Surface(color = Tab5aFieldBackground, shape = RoundedCornerShape(50)) {
                    Text(
                        text = "Sold out",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            } else if (item.dailyBatchLimit != null && item.remainingDailyPortions != null) {
                Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(50)) {
                    Text(
                        text = "${item.remainingDailyPortions} left today",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF92400E),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OptionGroupSection(
    group: MenuOptionGroupDto,
    selection: ItemSelection,
    onToggle: (Long) -> Unit
) {
    val satisfied = (selection.chosen[group.id]?.size ?: 0) >= group.minSelect
    val full = selection.isGroupFull(group)

    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = group.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                Text(text = groupHint(group), fontSize = 12.sp, color = Tab5aTextSecondary)
            }
            if (group.isRequired) {
                RequiredBadge(satisfied = satisfied)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        group.options.forEach { option ->
            val chosen = selection.isChosen(group.id, option.id)
            val enabled = chosen || !full
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled) { onToggle(option.id) }
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (group.maxSelect == 1) {
                    RadioButton(
                        selected = chosen,
                        onClick = { onToggle(option.id) },
                        colors = RadioButtonDefaults.colors(selectedColor = HarissaRed)
                    )
                } else {
                    Checkbox(
                        checked = chosen,
                        onCheckedChange = { onToggle(option.id) },
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(checkedColor = HarissaRed)
                    )
                }
                Text(
                    text = option.name,
                    fontSize = 15.sp,
                    color = if (enabled) Tab5aTextPrimary else Tab5aTextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (option.extraPrice > 0) {
                    Text(
                        text = "+${KitchenFormatters.money(option.extraPrice)}",
                        fontSize = 14.sp,
                        color = Tab5aTextSecondary,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                }
            }
        }
    }
}

private fun groupHint(group: MenuOptionGroupDto): String = when {
    group.isRequired && group.minSelect == group.maxSelect -> "Choose ${group.maxSelect}"
    group.isRequired -> "Choose ${group.minSelect} to ${group.maxSelect}"
    group.maxSelect == 1 -> "Optional · Choose up to 1"
    else -> "Optional · Choose up to ${group.maxSelect}"
}

@Composable
private fun RequiredBadge(satisfied: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (satisfied) Tab5aFieldBackground else HarissaRed.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (satisfied) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Tab5aTextSecondary, modifier = Modifier.size(14.dp))
            }
            Text(
                text = "Required",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (satisfied) Tab5aTextSecondary else HarissaRed
            )
        }
    }
}

/** Pinned bottom bar: quantity stepper and Add to cart with the total (KIT-03.3 / 03.4). */
@Composable
private fun AddToCartBar(
    selection: ItemSelection,
    onQuantityChange: (ItemSelection) -> Unit,
    isAdding: Boolean = false,
    closedLabel: String? = null,
    onAddToCart: () -> Unit
) {
    Surface(color = Color.White, shadowElevation = 8.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!selection.isValid) {
                Text(
                    text = "Choose " + selection.missingGroups.joinToString(", ") { it.name.lowercase(Locale.getDefault()) } + " to continue",
                    fontSize = 12.sp,
                    color = HarissaRed
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuantityStepper(
                    quantity = selection.quantity,
                    max = selection.maxQuantity,
                    onDecrement = { onQuantityChange(selection.decrement()) },
                    onIncrement = { onQuantityChange(selection.increment()) }
                )
                Button(
                    onClick = onAddToCart,
                    enabled = closedLabel == null && !selection.isSoldOut && selection.isValid && !isAdding,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed, contentColor = Color.White),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    if (closedLabel != null) {
                        Text(text = closedLabel, fontWeight = FontWeight.Bold)
                    } else if (selection.isSoldOut) {
                        Text(text = "Sold out", fontWeight = FontWeight.Bold)
                    } else {
                        Text(text = if (isAdding) "Adding..." else "Add to cart", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = KitchenFormatters.money(selection.total), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** − / number / + control; − is disabled at 1 and + at [max] (KIT-03.3 / TAB-227). */
@Composable
fun QuantityStepper(
    quantity: Int,
    max: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Surface(shape = RoundedCornerShape(50), color = Tab5aFieldBackground) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement, enabled = quantity > 1) {
                Text(
                    text = "−",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (quantity > 1) HarissaRed else Tab5aBorder
                )
            }
            Text(
                text = quantity.toString(),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                modifier = Modifier.width(24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            IconButton(onClick = onIncrement, enabled = quantity < max) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase quantity",
                    tint = if (quantity < max) HarissaRed else Tab5aBorder
                )
            }
        }
    }
}
