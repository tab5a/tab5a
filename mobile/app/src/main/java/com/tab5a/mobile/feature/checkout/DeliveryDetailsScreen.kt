package com.tab5a.mobile.feature.checkout

import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.tab5a.mobile.core.network.SavedAddressDto
import com.tab5a.mobile.feature.kitchen.CustomerLocationProvider
import com.tab5a.mobile.ui.theme.HarissaRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.tab5a.mobile.ui.theme.SteamCream
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import kotlinx.coroutines.launch

private val DeliveryScreenBg = Tab5aBackground
private val DeliveryOrange = PomegranateRuby

/**
 * Delivery Details Screen (CART-02 / TAB-186).
 * Fields: Phone (+20 Egyptian), Address (area picker), Building/Floor, Notes (optional).
 */
@Composable
fun DeliveryDetailsScreen(
    viewModel: DeliveryDetailsViewModel,
    onBackClick: () -> Unit,
    onDeliveryDetailsSubmitted: (DeliveryDetailsResponseDto) -> Unit,
    // TAB-307: reloads the cart so the unavailable dishes show
    onBackToCart: () -> Unit = onBackClick
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showAreaPicker by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }
    var errorTitle by remember { mutableStateOf("Error") }
    var errorAction by remember { mutableStateOf(CheckoutErrorAction.NONE) }

    LaunchedEffect(Unit) {
        viewModel.loadSavedAddresses()
    }

    val fetchCurrentLocation: () -> Unit = {
        coroutineScope.launch {
            viewModel.setFetchingLocation(true)
            val loc = CustomerLocationProvider.currentLocation(context)
            if (loc == null) {
                viewModel.setFetchingLocation(false)
                errorMessage = "Could not get your GPS location. Please enable location or enter your address."
                errorTitle = "Error"
                errorAction = CheckoutErrorAction.NONE
                showErrorDialog = true
            } else {
                val resolved = withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        Geocoder(context, Locale.getDefault())
                            .getFromLocation(loc.latitude, loc.longitude, 1)
                            ?.firstOrNull()
                            ?.let(::formatReadableAddress)
                    }.getOrNull()
                } ?: String.format(Locale.US, "Current Location (%.4f, %.4f)", loc.latitude, loc.longitude)
                viewModel.setGpsLocation(loc.latitude, loc.longitude, resolved)
                showAreaPicker = false
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        if (perms.values.any { it }) {
            fetchCurrentLocation()
        } else {
            errorMessage = "Location permission is required to use your current GPS location."
            errorTitle = "Error"
            errorAction = CheckoutErrorAction.NONE
            showErrorDialog = true
        }
    }

    // Initialize callbacks
    androidx.compose.runtime.DisposableEffect(Unit) {
        viewModel.setOnDeliveryDetailsSubmitted(onDeliveryDetailsSubmitted)
        onDispose { }
    }

    // Show error dialog when error message changes
    LaunchedEffect(uiState.errorMessage) {
        if (uiState.errorMessage != null) {
            errorMessage = uiState.errorMessage!!
            errorTitle = uiState.errorTitle ?: "Error"
            errorAction = uiState.errorAction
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

    // Location picker dialog: Open GPS Location + Saved Previous Locations + Custom Address
    if (showAreaPicker) {
        LocationPickerDialog(
            savedAddresses = uiState.savedAddresses,
            isFetchingLocation = uiState.isFetchingLocation,
            onUseCurrentLocation = {
                if (CustomerLocationProvider.hasPermission(context)) {
                    fetchCurrentLocation()
                } else {
                    locationPermissionLauncher.launch(CustomerLocationProvider.permissions)
                }
            },
            onAddressSelected = { saved ->
                viewModel.selectSavedAddress(saved)
                showAreaPicker = false
            },
            onDismiss = { showAreaPicker = false }
        )
    }

    // Error dialog
    if (showErrorDialog) {
        AlertDialog(
            onDismissRequest = { showErrorDialog = false },
            title = { Text(errorTitle, fontWeight = FontWeight.Bold) },
            text = { Text(errorMessage) },
            confirmButton = {
                // TAB-307: a dish that's gone sends the customer back to the cart to remove it
                if (errorAction == CheckoutErrorAction.BACK_TO_CART) {
                    TextButton(onClick = { showErrorDialog = false; onBackToCart() }) {
                        Text("Back to cart", fontWeight = FontWeight.Bold, color = HarissaRed)
                    }
                } else {
                    TextButton(onClick = { showErrorDialog = false }) {
                        Text("OK", fontWeight = FontWeight.Bold, color = HarissaRed)
                    }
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
private fun LocationPickerDialog(
    savedAddresses: List<SavedAddressDto>,
    isFetchingLocation: Boolean,
    onUseCurrentLocation: () -> Unit,
    onAddressSelected: (SavedAddressDto) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedSavedAddress by remember { mutableStateOf<SavedAddressDto?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose Delivery Location", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onUseCurrentLocation,
                    enabled = !isFetchingLocation,
                    colors = ButtonDefaults.buttonColors(containerColor = DeliveryOrange),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isFetchingLocation) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Getting GPS location...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Location (Use Current GPS)", fontWeight = FontWeight.Bold)
                    }
                }

                if (savedAddresses.isNotEmpty()) {
                    Text(
                        text = "Previous Locations",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextSecondary
                    )
                    savedAddresses.forEach { saved ->
                        val isSelected = selectedSavedAddress == saved
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) DeliveryOrange.copy(alpha = 0.14f) else SteamCream.copy(alpha = 0.25f),
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, DeliveryOrange) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedSavedAddress = saved }
                        ) {
                            Text(
                                text = saved.address,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = Tab5aTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selectedSavedAddress != null,
                onClick = {
                    selectedSavedAddress?.let(onAddressSelected)
                }
            ) {
                Text(
                    "Use Address",
                    fontWeight = FontWeight.Bold,
                    color = if (selectedSavedAddress != null) HarissaRed else Tab5aTextSecondary.copy(alpha = 0.4f)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontWeight = FontWeight.Bold, color = Tab5aTextSecondary)
            }
        }
    )
}

private val PLUS_CODE_TOKEN_REGEX = Regex("^[A-Z0-9]{2,8}\\+[A-Z0-9]{2,4}$", RegexOption.IGNORE_CASE)
private val LEADING_PLUS_CODE_REGEX = Regex("^[A-Z0-9]{2,8}\\+[A-Z0-9]{2,4},?\\s*", RegexOption.IGNORE_CASE)

private fun formatReadableAddress(address: android.location.Address?): String? {
    if (address == null) return null
    val parts = listOfNotNull(
        address.thoroughfare,
        address.subLocality,
        address.locality ?: address.subAdminArea ?: address.adminArea
    )
        .map { it.trim() }
        .filter { it.isNotBlank() && !PLUS_CODE_TOKEN_REGEX.matches(it) }
        .distinct()
    if (parts.isNotEmpty()) {
        return parts.joinToString(", ")
    }
    val line = address.getAddressLine(0)
        ?.replace(LEADING_PLUS_CODE_REGEX, "")
        ?.trim()
    return line?.takeIf { it.isNotBlank() }
}

