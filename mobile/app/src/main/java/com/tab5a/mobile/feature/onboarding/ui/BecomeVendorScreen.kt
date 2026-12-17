package com.tab5a.mobile.feature.onboarding.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tab5a.mobile.core.location.EgyptLocations
import com.tab5a.mobile.core.network.CulinaryCategoryOption
import com.tab5a.mobile.core.network.VendorApplicationStatuses
import com.tab5a.mobile.feature.onboarding.VendorOnboardingUiState
import com.tab5a.mobile.feature.onboarding.VendorOnboardingViewModel
import com.tab5a.mobile.ui.theme.Tab5aErrorContainer
import com.tab5a.mobile.ui.theme.Tab5aOnError
import com.tab5a.mobile.ui.theme.Tab5aTextPrimary
import com.tab5a.mobile.ui.theme.PistachioWash
import com.tab5a.mobile.ui.theme.PomegranateLight
import com.tab5a.mobile.ui.theme.PomegranateRuby
import com.tab5a.mobile.ui.theme.RosewaterWash
import com.tab5a.mobile.ui.theme.Tab5aBackground
import com.tab5a.mobile.ui.theme.Tab5aBorder
import com.tab5a.mobile.ui.theme.Tab5aFieldBackground
import com.tab5a.mobile.ui.theme.Tab5aTextSecondary
import com.tab5a.mobile.ui.theme.Tab5aTheme
import com.tab5a.mobile.ui.theme.ToastedPistachio

// Exact Stitch palette tokens extracted from TAB-53_become-a-vendor.png
private val StitchWarmBg = Tab5aBackground
private val StitchBurntOrange = PomegranateRuby
private val StitchDotOrange = PomegranateRuby
private val StitchHeroTop = RosewaterWash
private val StitchHeroBottom = Tab5aBackground
private val StitchPillPeach = RosewaterWash
private val StitchCardBorder = Tab5aBorder
private val StitchInputFill = Tab5aFieldBackground
private val StitchPhonePrefixBg = Tab5aFieldBackground
private val StitchPrivacyBg = Color(0xFFFEF3D8)
private val StitchPrivacyIcon = Color(0xFF92600A)
private val StitchSelectedCategoryBg = RosewaterWash
private val StitchSelectedCategoryBorder = PomegranateLight
private val StitchVerifyMintBg = PistachioWash
private val StitchVerifyEmerald = ToastedPistachio
private val StitchStepPillBg = Tab5aFieldBackground

// vend-01 (TAB-53 / TAB-162), vend-03 (TAB-55 / TAB-164), vend-06 (TAB-58 / TAB-168)
@Composable
fun BecomeVendorScreen(
    viewModel: VendorOnboardingViewModel,
    onBackClick: () -> Unit,
    onEnterVendorMode: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadLatestApplication()
    }

    BecomeVendorContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onRefreshStatus = { viewModel.loadLatestApplication() },
        onSubmit = { name, phone, neighborhood, exactAddress, category, bio, acceptedTerms ->
            viewModel.submitApplication(
                kitchenName = name,
                phoneInput = phone,
                neighborhoodArea = neighborhood,
                exactAddress = exactAddress,
                primaryCategory = category,
                kitchenBio = bio,
                acceptedTerms = acceptedTerms
            )
        },
        onWithdrawConfirm = { appId -> viewModel.withdrawApplication(appId) },
        onStartReapply = { viewModel.startReapply() },
        onCancelReapply = { viewModel.cancelReapply() },
        onClearFieldError = viewModel::clearFieldError,
        onEnterVendorMode = onEnterVendorMode
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BecomeVendorContent(
    uiState: VendorOnboardingUiState,
    onBackClick: () -> Unit,
    onRefreshStatus: () -> Unit = {},
    onSubmit: (
        kitchenName: String,
        phoneInput: String,
        neighborhoodArea: String,
        exactAddress: String,
        primaryCategory: CulinaryCategoryOption,
        kitchenBio: String,
        acceptedTerms: Boolean
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onWithdrawConfirm: (Long) -> Unit = {},
    onStartReapply: () -> Unit = {},
    onCancelReapply: () -> Unit = {},
    onClearFieldError: (String) -> Unit = {},
    onEnterVendorMode: () -> Unit = {}
) {
    var showWithdrawDialog by remember { mutableStateOf(false) }

    // Form state (pre-filled when reapplying from a rejected/withdrawn application)
    val seedApp = if (uiState.isReapplying) uiState.latestApplication else null
    var kitchenName by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedApp?.kitchenName ?: "")
    }
    var phoneInput by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedApp?.phoneNumber?.removePrefix("+20") ?: "")
    }
    val (seedArea, seedGov) = remember(seedApp?.neighborhoodArea) {
        EgyptLocations.parse(seedApp?.neighborhoodArea)
    }
    var selectedGovernorate by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedGov)
    }
    var areaInput by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedArea)
    }
    var exactAddress by rememberSaveable(uiState.isReapplying) {
        mutableStateOf("")
    }
    var selectedCategoryName by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedApp?.primaryCategory ?: CulinaryCategoryOption.SAVORY_HOME_FEASTS.apiValue)
    }
    var kitchenBio by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(seedApp?.kitchenBio ?: "")
    }
    var acceptedTerms by rememberSaveable(uiState.isReapplying) {
        mutableStateOf(true)
    }
    var neighborhoodExpanded by remember { mutableStateOf(false) }

    val selectedCategory = CulinaryCategoryOption.fromApiValue(selectedCategoryName)
    val showForm = uiState.latestApplication == null || uiState.isReapplying

    Tab5aTheme {
        Scaffold(
            containerColor = StitchWarmBg,
            topBar = {
                Surface(color = Color.White, shadowElevation = 1.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (uiState.isReapplying) onCancelReapply() else onBackClick()
                            },
                            enabled = !uiState.isSubmitting
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Tab5aTextPrimary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Become A Vendor",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Tab5aTextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(StitchBurntOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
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
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BecomeVendorHeroCard()

                if (uiState.successMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StitchVerifyMintBg),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.successMessage,
                            color = StitchVerifyEmerald,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (uiState.isLoadingStatus && uiState.latestApplication == null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, StitchCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = StitchBurntOrange)
                            Text(
                                text = "Checking your vendor application...",
                                fontSize = 13.sp,
                                color = Tab5aTextSecondary
                            )
                        }
                    }
                } else {
                    if (uiState.statusErrorMessage != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Tab5aErrorContainer),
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
                                    text = uiState.statusErrorMessage,
                                    color = Tab5aOnError,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onRefreshStatus) {
                                    Text("Retry", color = Tab5aOnError, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    val statusApp = uiState.latestApplication?.takeIf { !showForm }
                    if (statusApp != null) {
                        val app = statusApp

                        if (app.status.equals(VendorApplicationStatuses.APPROVED, ignoreCase = true) ||
                            app.status.equals(VendorApplicationStatuses.REJECTED, ignoreCase = true)
                        ) {
                            VendorDecisionBanner(
                                application = app,
                                onEnterVendorMode = onEnterVendorMode,
                                onReapplyClick = onStartReapply
                            )
                        }

                        ApplicationStatusCard(
                            application = app,
                            isWithdrawing = uiState.isWithdrawing,
                            onRefreshClick = onRefreshStatus,
                            onWithdrawClick = { showWithdrawDialog = true },
                            onReapplyClick = onStartReapply,
                            onEnterVendorMode = onEnterVendorMode
                        )
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, StitchCardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Kitchen Details",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Tab5aTextPrimary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(StitchDotOrange)
                                        )
                                    }
                                    Surface(
                                        color = StitchStepPillBg,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "Step 1 of 2",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Tab5aTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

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
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RequiredFieldLabel(text = "Kitchen / Restaurant Name")
                                    val nameError = uiState.fieldErrors["kitchenName"]
                                    OutlinedTextField(
                                        value = kitchenName,
                                        onValueChange = {
                                            if (it.length <= 120) {
                                                kitchenName = it
                                                onClearFieldError("kitchenName")
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                text = "e.g., Mama Nadia's Tagines & Mahshi",
                                                color = Color(0xFF9C948E),
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Text(text = "\uD83C\uDF72", fontSize = 16.sp)
                                        },
                                        singleLine = true,
                                        isError = nameError != null,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Words
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = stitchFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (nameError != null) {
                                        FieldErrorText(nameError)
                                    } else {
                                        Text(
                                            text = "This will be displayed as your brand name on tab5a.",
                                            fontSize = 11.5.sp,
                                            color = Tab5aTextSecondary
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RequiredFieldLabel(text = "Kitchen Phone Number")
                                    val phoneError = uiState.fieldErrors["phoneNumber"]
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = StitchPhonePrefixBg,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.height(56.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "EG",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = Tab5aTextSecondary
                                                )
                                                Text(
                                                    text = "+20",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Tab5aTextPrimary
                                                )
                                            }
                                        }
                                        OutlinedTextField(
                                            value = phoneInput,
                                            onValueChange = {
                                                if (it.length <= 16) {
                                                    phoneInput = it
                                                    onClearFieldError("phoneNumber")
                                                }
                                            },
                                            placeholder = {
                                                Text(
                                                    text = "10 1234 5678",
                                                    color = Color(0xFF9C948E),
                                                    fontSize = 14.sp
                                                )
                                            },
                                            singleLine = true,
                                            isError = phoneError != null,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = stitchFieldColors(),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (phoneError != null) {
                                        FieldErrorText(phoneError)
                                    } else {
                                        Text(
                                            text = "Used for delivery driver coordinates and customer order WhatsApp alerts.",
                                            fontSize = 11.5.sp,
                                            color = Tab5aTextSecondary
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RequiredFieldLabel(text = "Governorate")
                                    val areaError = uiState.fieldErrors["neighborhoodArea"]
                                    ExposedDropdownMenuBox(
                                        expanded = neighborhoodExpanded,
                                        onExpandedChange = { neighborhoodExpanded = !neighborhoodExpanded }
                                    ) {
                                        OutlinedTextField(
                                            value = selectedGovernorate,
                                            onValueChange = {},
                                            readOnly = true,
                                            placeholder = { Text("Select a governorate", color = Tab5aTextSecondary) },
                                            isError = areaError != null,
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = StitchBurntOrange,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = "Select governorate",
                                                    tint = Tab5aTextSecondary
                                                )
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = stitchFieldColors(),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        )
                                        ExposedDropdownMenu(
                                            expanded = neighborhoodExpanded,
                                            onDismissRequest = { neighborhoodExpanded = false },
                                            containerColor = Color.White
                                        ) {
                                            EgyptLocations.GOVERNORATES.forEach { gov ->
                                                DropdownMenuItem(
                                                    text = { Text(gov, color = Tab5aTextPrimary, fontSize = 14.sp) },
                                                    onClick = {
                                                        selectedGovernorate = gov
                                                        neighborhoodExpanded = false
                                                        onClearFieldError("neighborhoodArea")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    RequiredFieldLabel(text = "Area / Neighborhood")
                                    OutlinedTextField(
                                        value = areaInput,
                                        onValueChange = {
                                            areaInput = it
                                            onClearFieldError("neighborhoodArea")
                                        },
                                        placeholder = { Text("e.g. Maadi, Dokki, Mansoura", color = Tab5aTextSecondary) },
                                        singleLine = true,
                                        isError = areaError != null,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = stitchFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (areaError != null) {
                                        FieldErrorText(areaError)
                                    }
                                }

                                Surface(
                                    color = StitchPrivacyBg,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = "\uD83D\uDEE1\uFE0F",
                                            fontSize = 16.sp,
                                            color = StitchPrivacyIcon
                                        )
                                        Text(
                                            text = buildAnnotatedString {
                                                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Tab5aTextPrimary)) {
                                                    append("Privacy Guarantee: ")
                                                }
                                                withStyle(SpanStyle(color = Color(0xFF4B433C))) {
                                                    append("Only your general area is shown to customers. Your exact home address stays private.")
                                                }
                                            },
                                            fontSize = 12.5.sp,
                                            lineHeight = 18.sp
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RequiredFieldLabel(text = "Private Exact Address")
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = null,
                                                tint = Tab5aTextSecondary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Private",
                                                fontSize = 11.sp,
                                                color = Tab5aTextSecondary,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    val addressError = uiState.fieldErrors["exactAddress"]
                                    OutlinedTextField(
                                        value = exactAddress,
                                        onValueChange = {
                                            if (it.length <= 255) {
                                                exactAddress = it
                                                onClearFieldError("exactAddress")
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                text = "Street, building number, floor & apartment",
                                                color = Color(0xFF9C948E),
                                                fontSize = 14.sp
                                            )
                                        },
                                        singleLine = true,
                                        isError = addressError != null,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = stitchFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (addressError != null) {
                                        FieldErrorText(addressError)
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    RequiredFieldLabel(text = "Primary Culinary Category")
                                    CulinaryCategoryOption.entries.forEach { option ->
                                        CulinaryCategoryRadioCard(
                                            option = option,
                                            selected = selectedCategory == option,
                                            onClick = { selectedCategoryName = option.apiValue }
                                        )
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Kitchen Bio (Optional)",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Tab5aTextPrimary
                                        )
                                        Text(
                                            text = "${kitchenBio.length}/180",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (kitchenBio.length >= 180) StitchBurntOrange else Tab5aTextSecondary
                                        )
                                    }
                                    val bioError = uiState.fieldErrors["kitchenBio"]
                                    OutlinedTextField(
                                        value = kitchenBio,
                                        onValueChange = {
                                            if (it.length <= 180) {
                                                kitchenBio = it
                                                onClearFieldError("kitchenBio")
                                            }
                                        },
                                        placeholder = {
                                            Text(
                                                text = "Tell neighbors about your culinary story, secret spice blends, or signature dishes prepared fresh daily...",
                                                color = Color(0xFF9C948E),
                                                fontSize = 13.5.sp,
                                                lineHeight = 19.sp
                                            )
                                        },
                                        minLines = 3,
                                        maxLines = 4,
                                        isError = bioError != null,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = stitchFieldColors(),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (bioError != null) {
                                        FieldErrorText(bioError)
                                    }
                                }

                                Surface(
                                    color = StitchVerifyMintBg,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(StitchVerifyEmerald),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "Quick Kitchen Verification",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF065F46)
                                            )
                                            Text(
                                                text = "The tab5a culinary team will reach out via WhatsApp to schedule a friendly 10-minute hygiene check before publishing your live menu.",
                                                fontSize = 12.5.sp,
                                                lineHeight = 18.sp,
                                                color = Color(0xFF065F46)
                                            )
                                        }
                                    }
                                }

                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                acceptedTerms = !acceptedTerms
                                                onClearFieldError("acceptedTerms")
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = acceptedTerms,
                                            onCheckedChange = {
                                                acceptedTerms = it
                                                onClearFieldError("acceptedTerms")
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = StitchBurntOrange,
                                                checkmarkColor = Color.White
                                            )
                                        )
                                        Text(
                                            text = "I accept the tab5a Partner Terms and Food Quality Standards.",
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.sp,
                                            color = Tab5aTextPrimary
                                        )
                                    }
                                    uiState.fieldErrors["acceptedTerms"]?.let { termsErr ->
                                        FieldErrorText(termsErr)
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                onSubmit(
                                    kitchenName,
                                    phoneInput,
                                    EgyptLocations.format(area = areaInput, governorate = selectedGovernorate).take(100),
                                    exactAddress,
                                    selectedCategory,
                                    kitchenBio,
                                    acceptedTerms
                                )
                            },
                            enabled = !uiState.isSubmitting,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StitchBurntOrange,
                                contentColor = Color.White,
                                disabledContainerColor = StitchBurntOrange.copy(alpha = 0.6f),
                                disabledContentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            if (uiState.isSubmitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                Text(
                                    text = "Launch My Kitchen",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Text(
                            text = "By continuing, you agree to tab5a Partner Terms and Food Quality Standards.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = Tab5aTextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    if (showWithdrawDialog && uiState.latestApplication != null) {
        WithdrawApplicationDialog(
            kitchenName = uiState.latestApplication.kitchenName,
            isWithdrawing = uiState.isWithdrawing,
            onConfirm = {
                onWithdrawConfirm(uiState.latestApplication.applicationId)
                showWithdrawDialog = false
            },
            onDismiss = { showWithdrawDialog = false }
        )
    }
}

@Composable
private fun BecomeVendorHeroCard() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(StitchHeroTop, StitchHeroBottom)
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                color = StitchPillPeach,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "\uD83C\uDF72  TAB5A PARTNER",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = StitchBurntOrange,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Text(
                text = "Turn Your Passion Into a Home Kitchen Business",
                fontSize = 23.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1A1614)
            )

            Text(
                text = "Share your authentic home recipes and homemade dishes with food lovers across Egypt.",
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                color = Color(0xFF5C534E)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatCard(
                    emoji = "\u2728",
                    title = "Keep 88%",
                    subtitle = "Earnings",
                    modifier = Modifier.weight(1f)
                )
                HeroStatCard(
                    emoji = "\uD83D\uDEE1\uFE0F",
                    title = "Hygiene",
                    subtitle = "Verified",
                    modifier = Modifier.weight(1f)
                )
                HeroStatCard(
                    emoji = "\uD83D\uDE80",
                    title = "Fast Alerts",
                    subtitle = "WhatsApp",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatCard(
    emoji: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, Color(0xFFEFE7DF)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = emoji, fontSize = 16.sp)
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Tab5aTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = Tab5aTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CulinaryCategoryRadioCard(
    option: CulinaryCategoryOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) StitchSelectedCategoryBg else StitchInputFill,
        shape = RoundedCornerShape(16.dp),
        border = if (selected) BorderStroke(1.dp, StitchSelectedCategoryBorder) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (selected) StitchBurntOrange else StitchPhonePrefixBg),
                contentAlignment = Alignment.Center
            ) {
                Text(text = option.emoji, fontSize = 19.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = option.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Tab5aTextPrimary
                )
                Text(
                    text = option.subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = Tab5aTextSecondary
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StitchBurntOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RequiredFieldLabel(text: String) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = Tab5aTextPrimary, fontWeight = FontWeight.SemiBold)) {
                append(text)
            }
            withStyle(SpanStyle(color = StitchBurntOrange, fontWeight = FontWeight.Bold)) {
                append(" *")
            }
        },
        fontSize = 13.5.sp
    )
}

@Composable
private fun FieldErrorText(message: String) {
    Text(
        text = message,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        color = Tab5aOnError
    )
}

@Composable
private fun stitchFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = StitchInputFill,
    unfocusedContainerColor = StitchInputFill,
    errorContainerColor = StitchInputFill,
    focusedBorderColor = StitchBurntOrange,
    unfocusedBorderColor = Color.Transparent,
    errorBorderColor = Tab5aOnError,
    focusedTextColor = Tab5aTextPrimary,
    unfocusedTextColor = Tab5aTextPrimary
)

@Preview(showBackground = true)
@Composable
private fun BecomeVendorPreview() {
    BecomeVendorContent(
        uiState = VendorOnboardingUiState(),
        onBackClick = {}
    )
}