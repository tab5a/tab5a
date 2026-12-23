package com.tab5a.mobile.feature.cart.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.tab5a.mobile.core.network.MediaUrlResolver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.CartDto
import com.tab5a.mobile.core.network.CartItemDto
import com.tab5a.mobile.feature.cart.CartViewModel
import com.tab5a.mobile.feature.discovery.KitchenAvailabilityLabels
import com.tab5a.mobile.feature.checkout.DeliveryDetailsViewModel
import com.tab5a.mobile.feature.checkout.DeliveryDetailsScreen
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio
import kotlinx.coroutines.launch
import java.util.Locale

private val CartWarmBg = Tab5aBackground
private val CartOrange = PomegranateRuby
private val CartOrangeSoft = RosewaterWash
private val CartVerifiedGreen = ToastedPistachio
private val CartFreshBg = PistachioWash
private val CartFreshText = ToastedPistachio

/** Format price with exactly 2 decimal places (e.g., 12.50 EGP) */
fun formatPrice(price: Double): String {
    return "%.2f".format(price)
}

/**
 * Customer Cart Screen (CART-01 / TAB-185).
 * Styled after the Cart & Checkout mockup:
 * - Kitchen header card with ETA and "+ Add items" CTA
 * - Item rows with quantity stepper (- / +), remove button (×), and batch-limit warnings
 * - Empty state, single-kitchen warning modal, and subtotal footer
 */
@Composable
fun CartScreen(
    viewModel: CartViewModel,
    onBackClick: () -> Unit,
    onAddItemsClick: (vendorId: Long?) -> Unit = { onBackClick() },
    onBrowseKitchensClick: () -> Unit = onBackClick,
    onProceedToCheckout: ((CartDto) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val showClearCartDialog = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadCart()
    }

    val pendingReplacement = uiState.pendingReplacement
    if (pendingReplacement != null) {
        SingleKitchenWarningDialog(
            currentKitchenName = pendingReplacement.currentKitchenName,
            isMutating = uiState.isMutating,
            onConfirmReplace = viewModel::confirmReplaceKitchenCart,
            onDismiss = viewModel::dismissReplaceKitchenModal
        )
    }

    if (showClearCartDialog.value) {
        AlertDialog(
            onDismissRequest = { showClearCartDialog.value = false },
            title = { Text("Clear cart?") },
            text = { Text("Remove all items from your cart? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCart()
                        showClearCartDialog.value = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = HarissaRed)
                ) {
                    Text("Clear", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCartDialog.value = false }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    Tab5aTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CartWarmBg)
        ) {
            SnackbarHost(hostState = snackbarHostState)

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                // Main content
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    when {
                        uiState.isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CartOrange)
                            }
                        }

                        uiState.errorMessage != null && uiState.cart.items.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Unable to load your cart",
                                            fontWeight = FontWeight.Bold,
                                            color = Tab5aOnError
                                        )
                                        Text(
                                            text = uiState.errorMessage ?: "Unexpected error",
                                            fontSize = 13.sp,
                                            color = Tab5aOnError
                                        )
                                        Button(
                                            onClick = viewModel::loadCart,
                                            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                }
                            }
                        }

                        uiState.cart.items.isEmpty() -> {
                            EmptyCartState(
                                onBrowseKitchensClick = onBrowseKitchensClick,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                contentPadding = PaddingValues(0.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Kitchen header card with ETA + Add items
                                item {
                                    CartKitchenHeaderCard(
                                        cart = uiState.cart,
                                        onAddItemsClick = { onAddItemsClick(uiState.cart.vendorId) }
                                    )
                                }

                                // Batch-limit or mutation error banner (TAB-239)
                                if (uiState.batchLimitError != null) {
                                    item {
                                        Surface(
                                            color = Tab5aErrorContainer,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = uiState.batchLimitError ?: "",
                                                    color = Tab5aOnError,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                IconButton(
                                                    onClick = viewModel::clearBatchLimitError,
                                                    modifier = Modifier.size(24.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Dismiss",
                                                        tint = Tab5aOnError,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Section header
                                item {
                                    Text(
                                        text = "Your Order (${uiState.cart.itemCount} ${if (uiState.cart.itemCount == 1) "item" else "items"})",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Tab5aTextPrimary
                                    )
                                }

                                // Cart items
                                items(
                                    items = uiState.cart.items,
                                    key = { it.id }
                                ) { item ->
                                    CartItemRowCard(
                                        item = item,
                                        isMutating = uiState.isMutating,
                                        onIncrement = { viewModel.incrementItem(item) },
                                        onDecrement = { viewModel.decrementItem(item) },
                                        onRemove = { viewModel.removeItem(item.id) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom bar - Checkout footer
                if (uiState.cart.items.isNotEmpty()) {
                    CartCheckoutFooter(
                        subtotal = uiState.cart.subtotal,
                        isMutating = uiState.isMutating,
                        closedReason = KitchenAvailabilityLabels.checkoutReason(uiState.cart.availability, uiState.cart.kitchenName),
                        onCheckoutClick = {
                            if (onProceedToCheckout != null) {
                                onProceedToCheckout(uiState.cart)
                            } else {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Delivery & payment checkout coming in CART-02–05")
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CartKitchenHeaderCard(
    cart: CartDto,
    onAddItemsClick: () -> Unit
) {
    val kitchenName = cart.kitchenName ?: "Home Kitchen"
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CartOrangeSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = kitchenName.take(1).uppercase(Locale.getDefault()),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = CartOrange
                        )
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = kitchenName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Tab5aTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Verified",
                                tint = CartVerifiedGreen,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        val displayArea = cart.neighborhoodArea?.trim().orEmpty()
                        if (displayArea.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Tab5aTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = displayArea,
                                    fontSize = 12.sp,
                                    color = Tab5aTextSecondary
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = CartOrangeSoft,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable(onClick = onAddItemsClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = CartOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Add items",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CartOrange
                        )
                    }
                }
            }

            Surface(
                color = CartWarmBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Est. Prep & Delivery: ${cart.etaMinMinutes}–${cart.etaMaxMinutes} mins",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary
                    )
                    Surface(
                        color = CartFreshBg,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "Fresh on order",
                            color = CartFreshText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CartItemRowCard(
    item: CartItemDto,
    isMutating: Boolean,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Tab5aBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val resolvedImageUrl = remember(item.imageKey) { MediaUrlResolver.resolve(item.imageKey) }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SteamCream.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = item.name.take(1).uppercase(Locale.getDefault()),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = HarissaRed
                )
                if (resolvedImageUrl != null) {
                    AsyncImage(
                        model = resolvedImageUrl,
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRemove,
                        enabled = !isMutating,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove ${item.name}",
                            tint = Tab5aTextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // CART-06: the options picked on the dish page, e.g. "Large, Rice"
                val optionsText = item.optionsLabel()
                if (optionsText.isNotEmpty()) {
                    Text(
                        text = optionsText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        fontSize = 12.sp,
                        color = Tab5aTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatPrice(item.lineTotal)} EGP",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = CartOrange
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Tab5aFieldBackground,
                            modifier = Modifier
                                .size(28.dp)
                                .clickable(enabled = !isMutating, onClick = onDecrement)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "−",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                            }
                        }

                        Text(
                            text = "${item.quantity}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary
                        )

                        Surface(
                            shape = CircleShape,
                            color = CartOrange,
                            modifier = Modifier
                                .size(28.dp)
                                .clickable(enabled = !isMutating, onClick = onIncrement)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyCartState(
    onBrowseKitchensClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(CartOrangeSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null,
                    tint = CartOrange,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Your cart is empty",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary
            )
            Text(
                text = "Explore homemade dishes near you and add your favorites to get started.",
                fontSize = 13.5.sp,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onBrowseKitchensClick,
                colors = ButtonDefaults.buttonColors(containerColor = CartOrange),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "Browse Kitchens",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun CartCheckoutFooter(
    subtotal: Double,
    isMutating: Boolean,
    // ORD-01 (TAB-311): the kitchen isn't taking orders; shown instead of the checkout button
    closedReason: String? = null,
    onCheckoutClick: () -> Unit
) {
    Surface(
        color = Color.White,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Subtotal",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Tab5aTextSecondary
                )
                Text(
                    text = "${formatPrice(subtotal)} EGP",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
            }

            if (closedReason != null) {
                Surface(
                    color = Tab5aFieldBackground,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = closedReason,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Tab5aTextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else Button(
                onClick = onCheckoutClick,
                enabled = !isMutating,
                colors = ButtonDefaults.buttonColors(containerColor = CartOrange),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Proceed to Checkout • ${formatPrice(subtotal)} EGP",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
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

/** The line's options in menu order, e.g. "Large, Rice"; empty when none were picked (CART-06). */
internal fun CartItemDto.optionsLabel(): String = options.orEmpty().joinToString(", ") { it.name }
