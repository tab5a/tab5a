package com.tab5a.mobile.feature.kitchen.ui

import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.network.VendorKitchenSettingsDto
import com.tab5a.mobile.feature.kitchen.CustomerLocationProvider
import com.tab5a.mobile.feature.kitchen.VendorKitchenSettingsUiState
import com.tab5a.mobile.feature.kitchen.VendorKitchenSettingsViewModel
import com.tab5a.mobile.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

private val SettingsWarmBg = Color(0xFFFAF8F5)
private val SettingsWarmBorder = Color(0xFFECE6DF)
private val SettingsGreen = Color(0xFF15803D)
private val SettingsGreenSoft = Color(0xFFDCFCE7)

// kit-06: vendor kitchen profile, location, delivery pricing, and opening hours screen
@Composable
fun VendorKitchenSettingsScreen(
    viewModel: VendorKitchenSettingsViewModel,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()

    VendorKitchenSettingsContent(
        uiState = uiState,
        onRetry = viewModel::loadSettings,
        onLogout = onLogout,
        onSave = { name, bio, phone, area, imageUrl, lat, lng, baseFee, perKmFee, maxKm, prepTime, opensAt, closesAt, paymentMethods ->
            viewModel.saveSettings(
                name = name,
                bio = bio,
                phoneNumber = phone,
                neighborhoodArea = area,
                imageUrl = imageUrl,
                latitudeText = lat,
                longitudeText = lng,
                baseFeeText = baseFee,
                perKmFeeText = perKmFee,
                maxDistanceText = maxKm,
                prepTimeText = prepTime,
                opensAtText = opensAt,
                closesAtText = closesAt,
                acceptedPaymentMethods = paymentMethods
            )
        },
        modifier = modifier
    )
}

@Composable
private fun VendorKitchenSettingsContent(
    uiState: VendorKitchenSettingsUiState,
    onRetry: () -> Unit,
    onLogout: () -> Unit = {},
    onSave: (
        name: String,
        bio: String,
        phone: String,
        area: String,
        imageUrl: String,
        lat: String,
        lng: String,
        baseFee: String,
        perKmFee: String,
        maxKm: String,
        prepTime: String,
        opensAt: String,
        closesAt: String,
        paymentMethods: List<String>
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings = uiState.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by rememberSaveable(settings?.id) { mutableStateOf(settings?.name ?: "") }
    var bio by rememberSaveable(settings?.id) { mutableStateOf(settings?.bio ?: "") }
    var phone by rememberSaveable(settings?.id) { mutableStateOf(settings?.phoneNumber ?: "") }
    var area by rememberSaveable(settings?.id) { mutableStateOf(settings?.neighborhoodArea ?: "") }
    var imageUrl by rememberSaveable(settings?.id) { mutableStateOf(settings?.imageUrl ?: "") }
    var latText by rememberSaveable(settings?.id) { mutableStateOf(settings?.latitude?.toString() ?: "") }
    var lngText by rememberSaveable(settings?.id) { mutableStateOf(settings?.longitude?.toString() ?: "") }
    var baseFeeText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.baseDeliveryFee?.let(::formatNum) ?: "15")
    }
    var perKmFeeText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.deliveryFeePerKm?.let(::formatNum) ?: "5")
    }
    var maxKmText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.maxDeliveryKm?.let(::formatNum) ?: "10")
    }
    var prepTimeText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.prepTimeMinutes?.toString() ?: "30")
    }
    var opensAtText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.opensAt?.take(5) ?: "")
    }
    var closesAtText by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.closesAt?.take(5) ?: "")
    }
    var selectedPaymentMethods by rememberSaveable(settings?.id) {
        mutableStateOf(settings?.acceptedPaymentMethods?.ifEmpty { listOf("CASH_ON_DELIVERY") } ?: listOf("CASH_ON_DELIVERY"))
    }
    var locationLookupMessage by remember { mutableStateOf<String?>(null) }

    val fetchCurrentLocation = {
        scope.launch {
            locationLookupMessage = null
            val loc = CustomerLocationProvider.currentLocation(context)
            if (loc != null) {
                latText = String.format(Locale.US, "%.6f", loc.latitude)
                lngText = String.format(Locale.US, "%.6f", loc.longitude)
            } else {
                locationLookupMessage = "Couldn't read GPS location. Check permissions or enter coordinates."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            fetchCurrentLocation()
        } else {
            locationLookupMessage = "Location permission denied. You can still enter coordinates manually."
        }
    }

    Tab5aTheme {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(SettingsWarmBg)
        ) {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Kitchen Settings",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Tab5aTextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onRetry, enabled = !uiState.isLoading) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reload settings",
                                tint = Tab5aTextSecondary
                            )
                        }
                        IconButton(onClick = onLogout) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Log out",
                                tint = HarissaRed
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading && settings == null -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = HarissaRed)
                    }
                }
                uiState.errorMessage != null && settings == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = uiState.errorMessage, color = Tab5aOnError, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = HarissaRed)) {
                            Text("Retry")
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (uiState.formErrorMessage != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = uiState.formErrorMessage,
                                    color = Tab5aOnError,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        if (uiState.saveSuccess) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = SettingsGreenSoft),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Kitchen settings saved",
                                    color = SettingsGreen,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        SettingsSectionCard(title = "Profile") {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Kitchen Name *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bio,
                                onValueChange = { if (it.length <= 180) bio = it },
                                label = { Text("Bio (${bio.length}/180)") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Phone (Egyptian mobile) *") },
                                placeholder = { Text("01012345678") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = area,
                                onValueChange = { area = it },
                                label = { Text("Neighborhood Area *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = imageUrl,
                                onValueChange = { imageUrl = it },
                                label = { Text("Photo URL (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        SettingsSectionCard(title = "Location") {
                            OutlinedButton(
                                onClick = {
                                    if (CustomerLocationProvider.hasPermission(context)) {
                                        fetchCurrentLocation()
                                    } else {
                                        permissionLauncher.launch(CustomerLocationProvider.permissions)
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, HarissaRed),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = HarissaRed)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Use my location", color = HarissaRed, fontWeight = FontWeight.SemiBold)
                            }
                            if (locationLookupMessage != null) {
                                Text(text = locationLookupMessage!!, color = Tab5aOnError, fontSize = 12.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latText,
                                    onValueChange = { latText = it },
                                    label = { Text("Latitude") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = lngText,
                                    onValueChange = { lngText = it },
                                    label = { Text("Longitude") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        SettingsSectionCard(title = "Delivery") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = baseFeeText,
                                    onValueChange = { baseFeeText = it },
                                    label = { Text("Base Fee (EGP)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = perKmFeeText,
                                    onValueChange = { perKmFeeText = it },
                                    label = { Text("Per km (EGP)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = maxKmText,
                                    onValueChange = { maxKmText = it },
                                    label = { Text("Max Distance (1-50 km)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = prepTimeText,
                                    onValueChange = { prepTimeText = it },
                                    label = { Text("Prep Time (5-180 min)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        SettingsSectionCard(title = "Opening Hours (Optional)") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val (h, m) = parseHourMinute(opensAtText, 9, 0)
                                        TimePickerDialog(
                                            context,
                                            { _, hour, min -> opensAtText = String.format(Locale.US, "%02d:%02d", hour, min) },
                                            h,
                                            m,
                                            true
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (opensAtText.isBlank()) "Opens at: Any" else "Opens: $opensAtText",
                                        color = Tab5aTextPrimary
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val (h, m) = parseHourMinute(closesAtText, 23, 0)
                                        TimePickerDialog(
                                            context,
                                            { _, hour, min -> closesAtText = String.format(Locale.US, "%02d:%02d", hour, min) },
                                            h,
                                            m,
                                            true
                                        ).show()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = if (closesAtText.isBlank()) "Closes at: Any" else "Closes: $closesAtText",
                                        color = Tab5aTextPrimary
                                    )
                                }
                            }
                            if (opensAtText.isNotBlank() || closesAtText.isNotBlank()) {
                                TextButton(
                                    onClick = {
                                        opensAtText = ""
                                        closesAtText = ""
                                    },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Clear opening hours (no fixed hours)", color = HarissaRed, fontSize = 12.sp)
                                }
                            }
                        }

                        SettingsSectionCard(title = "Accepted Payment Methods") {
                            PAYMENT_METHOD_OPTIONS.forEach { (code, label) ->
                                val checked = code in selectedPaymentMethods
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isChecked ->
                                            selectedPaymentMethods = if (isChecked) {
                                                (selectedPaymentMethods + code).distinct()
                                            } else {
                                                selectedPaymentMethods - code
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = HarissaRed)
                                    )
                                    Text(text = label, fontSize = 14.sp, color = Tab5aTextPrimary)
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSave(
                                    name,
                                    bio,
                                    phone,
                                    area,
                                    imageUrl,
                                    latText,
                                    lngText,
                                    baseFeeText,
                                    perKmFeeText,
                                    maxKmText,
                                    prepTimeText,
                                    opensAtText,
                                    closesAtText,
                                    selectedPaymentMethods
                                )
                            },
                            enabled = !uiState.isSaving,
                            colors = ButtonDefaults.buttonColors(containerColor = HarissaRed),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            if (uiState.isSaving) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                            } else {
                                Text("Save Kitchen Settings", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = onLogout,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, HarissaRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HarissaRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Out", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SettingsWarmBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)
            content()
        }
    }
}

private fun formatNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value)

private fun parseHourMinute(value: String, defaultHour: Int, defaultMinute: Int): Pair<Int, Int> {
    val parts = value.trim().split(":")
    if (parts.size < 2) return defaultHour to defaultMinute
    val h = parts[0].toIntOrNull() ?: return defaultHour to defaultMinute
    val m = parts[1].toIntOrNull() ?: return defaultHour to defaultMinute
    return h.coerceIn(0, 23) to m.coerceIn(0, 59)
}

private val PAYMENT_METHOD_OPTIONS = listOf(
    "CASH_ON_DELIVERY" to "Cash on Delivery",
    "VODAFONE_CASH" to "Vodafone Cash",
    "INSTAPAY" to "InstaPay"
)

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun VendorKitchenSettingsScreenPreview() {
    VendorKitchenSettingsContent(
        uiState = VendorKitchenSettingsUiState(
            settings = VendorKitchenSettingsDto(
                id = 1L,
                name = "Mama's Homemade Kitchen",
                bio = "Authentic Alexandrian dishes prepared fresh daily.",
                phoneNumber = "01012345678",
                neighborhoodArea = "Sidi Gaber",
                latitude = 31.2156,
                longitude = 29.9553,
                baseDeliveryFee = 15.0,
                deliveryFeePerKm = 5.0,
                maxDeliveryKm = 10.0,
                prepTimeMinutes = 35,
                opensAt = "18:00",
                closesAt = "02:00",
                acceptedPaymentMethods = listOf("CASH_ON_DELIVERY", "INSTAPAY")
            )
        ),
        onRetry = {},
        onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> }
    )
}
