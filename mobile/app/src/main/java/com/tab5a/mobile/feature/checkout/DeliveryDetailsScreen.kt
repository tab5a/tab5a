package com.tab5a.mobile.feature.checkout

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.DeliveryDetailsResponseDto
import com.tab5a.mobile.ui.theme.HarissaRed
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import kotlinx.coroutines.launch

private val DeliveryScreenBg = Color(0xFFFAF8F5)
private val DeliveryOrange = Color(0xFFFF5A00)

/**
 * Delivery Details Screen (CART-02 / TAB-186).
 * Fields: Phone (+20 Egyptian), Address (area picker), Building/Floor, Notes (optional).
 */
@Composable
fun DeliveryDetailsScreen(
    viewModel: DeliveryDetailsViewModel,
    onBackClick: () -> Unit,
    onDeliveryDetailsSubmitted: (DeliveryDetailsResponseDto) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showAreaPicker by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    // Initialize callbacks
    androidx.compose.runtime.DisposableEffect(Unit) {
        viewModel.setOnDeliveryDetailsSubmitted(onDeliveryDetailsSubmitted)
        onDispose { }
    }

    // Show error dialog when error message changes
    LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) {
            errorMessage = uiState.errorMessage!!
            showErrorDialog = true
        }
    }

    Tab5aTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DeliveryScreenBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Progress indicator
                if (uiState.isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = DeliveryOrange)
                    }
                }

                // Phone field
                PhoneInputField(
                    value = uiState.phone,
                    error = uiState.phoneError,
                    onValueChange = viewModel::onPhoneChange,
                    modifier = Modifier.fillMaxWidth()
                )

                // Address field with area picker
                AddressInputField(
                    value = uiState.address,
                    onClick = { showAreaPicker = true },
                    modifier = Modifier.fillMaxWidth()
                )

                // Building/Floor field
                OutlinedTextField(
                    value = uiState.buildingFloor,
                    onValueChange = viewModel::onBuildingFloorChange,
                    label = { Text("Building, Floor, Apartment (Optional)", fontSize = 13.sp, color = Tab5aTextSecondary) },
                    placeholder = { Text("e.g., Building 5, Floor 3, Apt 12", fontSize = 13.sp, color = Tab5aTextSecondary.copy(alpha = 0.6f)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = DeliveryOrange,
                        unfocusedBorderColor = Tab5aBorder,
                        focusedLabelColor = Tab5aTextSecondary,
                        unfocusedLabelColor = Tab5aTextSecondary
                    )
                )

                // Notes field
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("Special Instructions (Optional)", fontSize = 13.sp, color = Tab5aTextSecondary) },
                    placeholder = { Text("e.g., Ring doorbell twice, leave at door", fontSize = 13.sp, color = Tab5aTextSecondary.copy(alpha = 0.6f)) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = DeliveryOrange,
                        unfocusedBorderColor = Tab5aBorder,
                        focusedLabelColor = Tab5aTextSecondary,
                        unfocusedLabelColor = Tab5aTextSecondary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Continue button
                Button(
                    onClick = { viewModel.submitDeliveryDetails() },
                    enabled = uiState.isValid && !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DeliveryOrange,
                        disabledContainerColor = DeliveryOrange.copy(alpha = 0.4f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Continue to Payment",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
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

    // Area picker dialog
    if (showAreaPicker) {
        AreaPickerDialog(
            onAreaSelected = { area ->
                viewModel.onAddressChange(area)
                showAreaPicker = false
            },
            onDismiss = { showAreaPicker = false }
        )
    }

    // Error dialog
    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            title = { Text("Error", fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage) },
            confirmButton = {
                TextButton(onClick = { showErrorDialog = false }) {
                    Text("OK", fontWeight = FontWeight.Bold, color = HarissaRed)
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
private fun PhoneInputField(
    value: String,
    error: String?,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var formattedValue by remember { mutableStateOf(value) }

    LaunchedEffect(value) {
        formattedValue = value
    }

    OutlinedTextField(
        value = formattedValue,
        onValueChange = { newValue ->
            // Allow empty value (user can clear the field)
            if (newValue.isBlank()) {
                formattedValue = ""
                onValueChange("")
            } else {
                // Keep only digits
                val digitsOnly = newValue.replace("\\D".toRegex(), "")

                // Format for display: local Egyptian format (010 xxx xxx xxx)
                var formatted = ""
                if (digitsOnly.isNotEmpty()) {
                    if (digitsOnly.startsWith("20")) {
                        // Convert +20 format to local format for display
                        val localNumber = "0${digitsOnly.substring(2)}"
                        formatted = formatLocalEgyptianPhone(localNumber)
                    } else if (digitsOnly.startsWith("0")) {
                        formatted = formatLocalEgyptianPhone(digitsOnly)
                    } else {
                        // Assume local format without leading 0
                        formatted = formatLocalEgyptianPhone("0$digitsOnly")
                    }
                }
                formattedValue = formatted
                // Send the raw digits to ViewModel for validation (will convert to +20 for backend)
                onValueChange(digitsOnly)
            }
        },
        label = { Text("Phone Number", fontSize = 13.sp, color = Tab5aTextSecondary) },
        placeholder = { Text("010 xxx xxx xxx", fontSize = 13.sp, color = Tab5aTextSecondary.copy(alpha = 0.6f)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Phone,
                contentDescription = null,
                tint = Tab5aTextSecondary,
                modifier = Modifier.padding(start = 8.dp)
            )
        },
        trailingIcon = {
            if (error != null) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Error",
                    tint = Tab5aOnError,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        },
        modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedBorderColor = if (error != null) Tab5aOnError else DeliveryOrange,
            unfocusedBorderColor = if (error != null) Tab5aOnError else Tab5aBorder,
            focusedLabelColor = if (error != null) Tab5aOnError else Tab5aTextSecondary,
            unfocusedLabelColor = if (error != null) Tab5aOnError else Tab5aTextSecondary
        ),
        isError = error != null
    )

    if (error != null) {
        Text(
            text = error,
            fontSize = 11.sp,
            color = Tab5aOnError,
            modifier = Modifier.padding(start = 12.dp, top = 4.dp)
        )
    }
}

/**
 * Formats a local Egyptian phone number (010xxxxxxxx) as "010 xxx xxx xxx" for display.
 */
private fun formatLocalEgyptianPhone(digits: String): String {
    if (digits.length <= 3) return digits
    val prefix = digits.substring(0, 3)
    val rest = digits.substring(3)
    val grouped = rest.chunked(3).joinToString(" ")
    return "$prefix $grouped"
}

@Composable
private fun AddressInputField(
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Tab5aBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Delivery Area",
                    fontSize = 11.sp,
                    color = Tab5aTextSecondary
                )
                Text(
                    text = if (value.isNotBlank()) value else "Select your area",
                    fontSize = 15.sp,
                    color = if (value.isNotBlank()) Tab5aTextPrimary else Tab5aTextSecondary.copy(alpha = 0.6f)
                )
            }
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = "Select area",
                tint = Tab5aTextSecondary
            )
        }
    }
}

@Composable
private fun AreaPickerDialog(
    onAreaSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val areas = listOf(
        "Sidi Gaber", "Smouha", "Rushdy", "Miami", "San Stefano",
        "Gleem", "Camp Caesar", "Stanley", "Mandara", "Abu Qir",
        "Kafr Abdu", "Zizinia", "Ras El Tin", "Anfoushi", "El Max",
        "Dekheila", "Agami", "Borg El Arab", "New Borg El Arab", "King Mariout"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Delivery Area", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                areas.forEach { area ->
                    Text(
                        text = area,
                        fontSize = 15.sp,
                        color = Tab5aTextPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                            .clickable { onAreaSelected(area) }
                            .background(
                                color = SteamCream.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(12.dp)
                            )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = HarissaRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontWeight = FontWeight.Bold, color = HarissaRed)
            }
        }
    )
}

