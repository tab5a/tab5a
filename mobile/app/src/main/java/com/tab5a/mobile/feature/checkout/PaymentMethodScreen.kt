package com.tab5a.mobile.feature.checkout

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.core.network.PaymentMethodDto
import com.tab5a.mobile.core.network.SelectPaymentMethodResponseDto
import com.tab5a.mobile.ui.theme.HarissaRed
import java.util.Locale
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aSurface
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import kotlinx.coroutines.launch

private val PaymentScreenBg = Tab5aBackground
private val PaymentOrange = PomegranateRuby

/**
 * Payment Method Selection Screen (CART-03 / TAB-187).
 * Shows COD, InstaPay, VF as selectable cards. Exactly one selected.
 * COD is default. Digital payments show redirect URL handling.
 */
@Composable
fun PaymentMethodScreen(
    viewModel: PaymentMethodViewModel,
    deliverySummary: DeliveryDetailsResponseDto? = null,
    onBackClick: () -> Unit,
    onPaymentConfirmed: (SelectPaymentMethodResponseDto) -> Unit,
    // TAB-307: a dish is gone (back to the cart) or the address is too far (back to delivery details)
    onBackToCart: () -> Unit = onBackClick,
    onChangeAddress: () -> Unit = onBackClick
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    // Initialize callbacks
    androidx.compose.runtime.DisposableEffect(Unit) {
        viewModel.setOnPaymentSelected(onPaymentConfirmed)
        viewModel.setOnError { msg ->
            errorMessage = msg
            showErrorDialog = true
        }
        onDispose { }
    }

    // Load payment methods on first composition
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.loadPaymentMethods()
    }

    // Show error dialog when error message changes
    androidx.compose.runtime.LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) {
            errorMessage = uiState.errorMessage!!
            showErrorDialog = true
        }
    }

    Tab5aTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PaymentScreenBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Loading state
                if (uiState.isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = PaymentOrange)
                    }
                } else {
                    // Payment methods list
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        uiState.methods.forEach { method ->
                            PaymentMethodCard(
                                method = method,
                                isSelected = uiState.selectedMethodId == method.id,
                                isSelecting = uiState.isSelecting && uiState.selectedMethodId == method.id,
                                onClick = { viewModel.onMethodSelected(method.id) }
                            )
                        }
                    }

                    // Error message if any
                    if (uiState.errorMessage != null) {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Error",
                                    tint = Tab5aOnError,
                                    modifier = Modifier.size(20.dp).padding(end = 8.dp)
                                )
                                Text(
                                    text = uiState.errorMessage!!,
                                    color = Tab5aOnError,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    if (deliverySummary != null) {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Order Summary",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Tab5aTextPrimary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Subtotal", fontSize = 13.5.sp, color = Tab5aTextSecondary)
                                    Text(
                                        String.format(Locale.US, "%.2f EGP", deliverySummary.subtotal),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Tab5aTextPrimary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Delivery Fee", fontSize = 13.5.sp, color = Tab5aTextSecondary)
                                    Text(
                                        String.format(Locale.US, "%.2f EGP", deliverySummary.deliveryFee),
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Tab5aTextPrimary
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Total", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
                                    Text(
                                        String.format(Locale.US, "%.2f EGP", deliverySummary.total),
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PaymentOrange
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Confirm button
                    Button(
                        onClick = { viewModel.confirmPaymentSelection() },
                        enabled = uiState.selectedMethodId.isNotBlank() && !uiState.isSelecting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PaymentOrange,
                            disabledContainerColor = PaymentOrange.copy(alpha = 0.4f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (uiState.isSelecting) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Confirm & Pay",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Error dialog
    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            title = { Text(uiState.errorTitle ?: "Error", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage) },
            confirmButton = {
                val (label, action) = when (uiState.errorAction) {
                    CheckoutErrorAction.BACK_TO_CART -> "Back to cart" to onBackToCart
                    CheckoutErrorAction.CHANGE_ADDRESS -> "Change address" to onChangeAddress
                    CheckoutErrorAction.NONE -> "OK" to {}
                }
                Button(
                    onClick = { showErrorDialog = false; action() },
                    colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)
                ) {
                    Text(label, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showErrorDialog = false }) {
                    Text("Cancel", fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun PaymentMethodCard(
    method: PaymentMethodDto,
    isSelected: Boolean,
    isSelecting: Boolean,
    onClick: () -> Unit
) {
    val iconVector: androidx.compose.ui.graphics.vector.ImageVector
    val bgColor: Color
    when (method.id) {
        "cod" -> {
            iconVector = Icons.Default.ShoppingCart
            bgColor = PaymentOrange
        }
        "instapay" -> {
            iconVector = Icons.Default.Phone
            bgColor = Color(0xFF0066CC)
        }
        "vf" -> {
            iconVector = Icons.Default.Phone
            bgColor = Color(0xFFE60012)
        }
        else -> {
            iconVector = Icons.Default.ShoppingCart
            bgColor = Tab5aTextSecondary
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) RosewaterWash else Tab5aSurface
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(1.5.dp, PomegranateRuby)
        } else {
            androidx.compose.foundation.BorderStroke(1.dp, Tab5aBorder)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .animateContentSize(),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Method icon
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = method.label,
                    tint = bgColor,
                    modifier = Modifier.size(32.dp)
                )
            }

            // Method info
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
                        text = method.label,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    if (method.isDigital) {
                        Surface(
                            color = bgColor.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Digital",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = bgColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = method.description,
                    fontSize = 12.sp,
                    color = Tab5aTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Radio button indicator
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                // Outer ring with border effect using nested boxes
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(
                            color = if (isSelected) bgColor else Tab5aTextSecondary.copy(alpha = 0.5f),
                            shape = CircleShape
                        )
                        .padding(if (isSelected) 2.dp else 1.5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                color = if (isSelected) bgColor else Color.Transparent,
                                shape = CircleShape
                            )
                    ) {
                        // Inner dot when selected
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .align(Alignment.Center)
                            )
                        }
                    }
                }
                if (isSelecting) {
                    CircularProgressIndicator(
                        color = bgColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}