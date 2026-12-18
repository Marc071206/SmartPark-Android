package com.example.smartpark.ui.screens.tariff

import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.data.model.User
import com.example.smartpark.data.model.UserPaymentProfile
import com.example.smartpark.ui.viewmodel.FPX_BANKS
import com.example.smartpark.ui.viewmodel.PaymentDetailDraft
import com.example.smartpark.ui.viewmodel.TariffUiState
import com.example.smartpark.ui.viewmodel.TariffViewModel
import com.example.smartpark.ui.viewmodel.sanitizeAccountNumberInput
import com.example.smartpark.ui.viewmodel.validatePaymentDetail
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TariffScreen(
    user: User,
    viewModel: TariffViewModel
) {
    LaunchedEffect(user) { viewModel.init(user) }

    val state by viewModel.state.collectAsState()
    // rememberSaveable so the chosen zone chip stays selected across
    // rotation instead of snapping back to the first zone.
    var selectedZoneForPass by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearMessage()
    }

    val zones = state.tariffs.map { it.zone }.ifEmpty { listOf("A", "B", "C") }
    val activeZone = selectedZoneForPass?.takeIf { it in zones } ?: zones.first()

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppHeader(title = "Tariffs & passes", subtitle = "Rates, monthly passes and holidays")
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // --- Section 1: Zone rates ---
            item {
                TariffSectionHeader(Icons.Filled.Sell, BrandPrimary, "Zone rates", "Charged per block of time you park")
                if (state.tariffs.isEmpty()) {
                    AppCard { Text("Loading zone rates…", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
                } else {
                    AppCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        state.tariffs.sortedBy { it.zone }.forEachIndexed { index, tariff ->
                            if (index > 0) HorizontalDivider(color = DividerColor)
                            ZoneRateRow(
                                zone = tariff.zone,
                                rateText = "${formatRm(tariff.rate)} / ${trimZero(tariff.blockHours)} h",
                                isFreeOnHolidays = tariff.holidayFree
                            )
                        }
                    }
                }
            }

            // --- Section 2: Monthly pass ---
            item {
                TariffSectionHeader(
                    Icons.Filled.CardMembership, BrandAccent, "Monthly pass",
                    "RM150 covers unlimited parking in one zone for 30 days"
                )
                AppCard {
                    SectionTitle("Choose a zone")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        zones.forEach { zone ->
                            val owned = state.activePasses.containsKey(zone)
                            AppFilterChip(
                                "Zone $zone",
                                activeZone == zone,
                                icon = if (owned) Icons.Filled.CheckCircle else null,
                                selectedColor = BrandAccent
                            ) { selectedZoneForPass = zone }
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    val activePass = state.activePasses[activeZone]
                    if (activePass != null) {
                        MessageBanner(
                            "Active pass for Zone $activeZone · valid until ${activePass.expiryDate}",
                            StatusAvailable,
                            Icons.Filled.CheckCircle
                        )
                    } else {
                        PrimaryButton(
                            "Buy pass for Zone $activeZone · RM150",
                            { viewModel.openPurchaseFlow(activeZone) },
                            icon = Icons.Filled.CardMembership
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(
                        "Manage saved payment methods",
                        { viewModel.openManagePayments() },
                        icon = Icons.Filled.Payments
                    )
                }
            }

            // --- Section 3: Public holidays ---
            item {
                TariffSectionHeader(
                    Icons.Filled.Event, WarningAmber, "Public holidays",
                    "Zones marked \"free on holidays\" waive fees on these dates"
                )

                val today = LocalDate.now()
                val upcoming = state.holidayDates.entries
                    .filter { !it.key.isBefore(today) }
                    .sortedBy { it.key }
                    .take(3)

                AppCard {
                    SectionTitle("Coming up")
                    when {
                        state.isLoadingHolidays -> Text("Loading holidays…", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                        upcoming.isEmpty() -> Text("No upcoming public holidays.", color = TextMuted, style = MaterialTheme.typography.bodyMedium)
                        else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            upcoming.forEach { (date, holiday) -> HolidayRow(date, holiday.name) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SecondaryButton(
                        "View holiday calendar",
                        { viewModel.openHolidayCalendar() },
                        icon = Icons.Filled.CalendarMonth,
                        contentColor = WarningAmber
                    )
                }
            }
        }
    }

    if (state.showPaymentDialog) {
        PaymentMethodDialog(
            state = state,
            onSelectMethod = viewModel::selectPaymentMethod,
            onDetailChange = viewModel::updateDetailDraft,
            onRememberChange = viewModel::setRememberDetail,
            onDismiss = viewModel::closePaymentDialog,
            onConfirm = viewModel::confirmPurchase
        )
    }

    if (state.showManagePayments) {
        ManagePaymentMethodsDialog(state = state, viewModel = viewModel)
    }

    if (state.showHolidayCalendar) {
        HolidayCalendarDialog(state = state, viewModel = viewModel)
    }
}

/** Renders 2.0 as "2" but 1.5 as "1.5", to match the original hand-written copy. */
private fun trimZero(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

@Composable
private fun TariffSectionHeader(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 10.dp)) {
        IconBadge(icon, tint, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
    }
}

@Composable
private fun ZoneRateRow(zone: String, rateText: String, isFreeOnHolidays: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZoneBadge(zone, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Zone $zone", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(rateText, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        if (isFreeOnHolidays) {
            StatusPill("Free on holidays", WarningAmber, icon = Icons.Filled.Celebration)
        }
    }
}

@Composable
private fun HolidayRow(date: LocalDate, name: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(color = WarningAmber.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small) {
            Column(
                Modifier
                    .width(48.dp)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(date.format(DateTimeFormatter.ofPattern("MMM")).uppercase(), style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = WarningAmber)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy")), style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
    }
}

// ============================================================================
// Payment method icon + shared field-label helpers
// ============================================================================


/** (holder-name label, account/number label, extra-detail label or null if not needed) for a method type. */
private fun detailLabelsFor(type: String): Triple<String, String, String?> = when (type) {
    "card" -> Triple("Cardholder name", "Card number", "Expiry (MM/YY)")
    "bank" -> Triple("Account holder name", "Bank account number", "Bank name")
    "ewallet" -> Triple("Registered name", "Phone number", null)
    "qr" -> Triple("Registered name", "Phone / account number", null)
    else -> Triple("Name", "Account / reference number", null)
}

/** Numeric-friendly keyboard for the account/number field, matching what that field actually holds. */
private fun numericKeyboardOptionsFor(type: String): KeyboardOptions = when (type) {
    "ewallet" -> KeyboardOptions(keyboardType = KeyboardType.Phone)
    "card", "bank", "qr" -> KeyboardOptions(keyboardType = KeyboardType.Number)
    else -> KeyboardOptions.Default
}

private fun maskedSummary(profile: UserPaymentProfile): String {
    val number = profile.accountNumber?.trim().orEmpty()
    val maskedNumber = if (number.length > 4) "•••• ${number.takeLast(4)}" else number
    return listOfNotNull(profile.accountName?.trim()?.ifBlank { null }, maskedNumber.ifBlank { null })
        .joinToString(" · ")
        .ifBlank { "Saved detail" }
}

/**
 * FPX's "Bank name" field must be picked from the real list of participating
 * banks, not typed freely — this renders it as a dropdown-only field (the
 * text box is read-only; tapping it opens the bank list).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankNameDropdown(
    selectedBank: String,
    isError: Boolean,
    errorText: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedBank,
            onValueChange = {},
            readOnly = true,
            label = { Text("Bank name") },
            isError = isError,
            supportingText = { if (isError && errorText != null) Text(errorText, color = MaterialTheme.colorScheme.error) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FPX_BANKS.forEach { bank ->
                DropdownMenuItem(
                    text = { Text(bank) },
                    onClick = {
                        onSelect(bank)
                        expanded = false
                    }
                )
            }
        }
    }
}

// ============================================================================
// "Select Payment Method" dialog — shown when purchasing a monthly pass
// ============================================================================

@Composable
private fun PaymentMethodDialog(
    state: TariffUiState,
    onSelectMethod: (String) -> Unit,
    onDetailChange: ((PaymentDetailDraft.() -> PaymentDetailDraft)) -> Unit,
    onRememberChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    // Base the column count on actual device rotation, not measured dialog width — the dialog's
    // own width doesn't reliably reflect landscape vs portrait, since the platform's default
    // dialog sizing doesn't expand with rotation on its own (see usePlatformDefaultWidth below).
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) 3 else 2

    Dialog(
        onDismissRequest = onDismiss,
        // Default dialog width is capped by the platform regardless of screen
        // orientation/width, which is why it stayed narrow in landscape. Turning this off
        // lets the dialog actually use more of a wide (landscape) screen.
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = CardSurface,
            modifier = Modifier
                // usePlatformDefaultWidth = false above means this now has to size itself
                // explicitly instead of relying on the platform's default dialog width.
                .fillMaxWidth(0.92f)
                .heightIn(max = 600.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Select Payment Method", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Choose your preferred payment method and click 'Proceed'",
                            fontSize = 12.sp, color = TextMuted
                        )
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                Surface(color = BrandPrimaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("Total  ", fontSize = 15.sp, color = TextSecondary)
                        Text(
                            formatRm(state.purchaseAmount),
                            fontSize = 17.sp, fontWeight = FontWeight.Bold, color = BrandPrimary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (state.paymentMethods.isEmpty()) {
                        Text(
                            "No payment methods are set up yet. Please ask the admin to add one.",
                            color = TextMuted, fontSize = 13.sp
                        )
                    } else {
                        state.paymentMethods.chunked(columns).forEach { rowMethods ->
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowMethods.forEach { method ->
                                    PaymentMethodOption(
                                        method = method,
                                        selected = state.selectedMethodId == method.id,
                                        hasSaved = state.savedProfiles.containsKey(method.id),
                                        onClick = { method.id?.let(onSelectMethod) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                }
                                if (rowMethods.size < columns) {
                                    repeat(columns - rowMethods.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }

                        state.selectedMethod?.let { method ->
                            HorizontalDivider()
                            Spacer(Modifier.height(10.dp))
                            val alreadySaved = state.savedProfiles.containsKey(method.id)
                            Text(
                                if (alreadySaved) "Saved detail for ${method.name} (edit if needed)" else "Enter your ${method.name} detail",
                                fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextSecondary
                            )
                            Spacer(Modifier.height(8.dp))

                            val (nameLabel, numberLabel, extraLabel) = detailLabelsFor(method.type)
                            val errors = validatePaymentDetail(method.type, state.detailDraft)
                            val showErrors = state.showValidationErrors

                            OutlinedTextField(
                                value = state.detailDraft.accountName,
                                onValueChange = { text -> onDetailChange { copy(accountName = text) } },
                                label = { Text(nameLabel) },
                                singleLine = true,
                                isError = showErrors && errors.nameError != null,
                                supportingText = {
                                    if (showErrors && errors.nameError != null) Text(errors.nameError, color = MaterialTheme.colorScheme.error)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = state.detailDraft.accountNumber,
                                onValueChange = { text ->
                                    onDetailChange { copy(accountNumber = sanitizeAccountNumberInput(method.type, text)) }
                                },
                                label = { Text(numberLabel) },
                                singleLine = true,
                                keyboardOptions = numericKeyboardOptionsFor(method.type),
                                isError = showErrors && errors.numberError != null,
                                supportingText = {
                                    if (showErrors && errors.numberError != null) Text(errors.numberError, color = MaterialTheme.colorScheme.error)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (extraLabel != null) {
                                Spacer(Modifier.height(8.dp))
                                if (method.type == "bank") {
                                    BankNameDropdown(
                                        selectedBank = state.detailDraft.extraDetail,
                                        isError = showErrors && errors.extraError != null,
                                        errorText = errors.extraError,
                                        onSelect = { bank -> onDetailChange { copy(extraDetail = bank) } }
                                    )
                                } else {
                                    OutlinedTextField(
                                        value = state.detailDraft.extraDetail,
                                        onValueChange = { text -> onDetailChange { copy(extraDetail = text) } },
                                        label = { Text(extraLabel) },
                                        singleLine = true,
                                        isError = showErrors && errors.extraError != null,
                                        supportingText = {
                                            if (showErrors && errors.extraError != null) Text(errors.extraError, color = MaterialTheme.colorScheme.error)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = state.rememberDetail, onCheckedChange = onRememberChange)
                                Text("Remember this detail for next time", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                    }
                }

                state.purchaseError?.let {
                    Spacer(Modifier.height(6.dp))
                    MessageBanner(it, StatusFull, Icons.Filled.ErrorOutline)
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    "This is a class-project payment flow — no real money moves and no bank/e-wallet is contacted.",
                    fontSize = 10.sp, color = TextMuted, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                PrimaryButton(
                    "Pay ${formatRm(state.purchaseAmount)}",
                    onConfirm,
                    enabled = state.selectedMethodId != null,
                    loading = state.isProcessingPurchase,
                    icon = Icons.Filled.Payments
                )
            }
        }
    }
}

@Composable
private fun PaymentMethodOption(
    method: PaymentMethod,
    selected: Boolean,
    hasSaved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) BrandPrimaryContainer else CardSurface),
        border = BorderStroke(1.5.dp, if (selected) BrandPrimary else DividerColor)
    ) {
        Row(
            modifier = Modifier
                .padding(8.dp)
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = BrandPrimary),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(4.dp))
            PaymentMethodIcon(method, size = 26.dp)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(method.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                if (hasSaved) Text("Saved", fontSize = 10.sp, color = BrandAccent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ============================================================================
// "Manage saved payment methods" dialog — user-side CRUD of their own details
// ============================================================================

@Composable
private fun ManagePaymentMethodsDialog(state: TariffUiState, viewModel: TariffViewModel) {
    Dialog(onDismissRequest = viewModel::closeManagePayments) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = CardSurface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Payment Methods", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    IconButton(onClick = viewModel::closeManagePayments) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                }
                Spacer(Modifier.height(4.dp))

                val savedMethods = state.paymentMethods.filter { state.savedProfiles.containsKey(it.id) }

                if (savedMethods.isEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You haven't saved any payment details yet. Enter one next time you purchase a pass and it will show up here.",
                        color = TextMuted, fontSize = 13.sp
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        savedMethods.forEachIndexed { index, method ->
                            val methodId = method.id ?: return@forEachIndexed
                            val profile = state.savedProfiles[methodId] ?: return@forEachIndexed

                            if (index > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp))

                            if (state.editingProfileMethodId == methodId) {
                                val (nameLabel, numberLabel, extraLabel) = detailLabelsFor(method.type)
                                val errors = validatePaymentDetail(method.type, state.detailDraft)
                                val showErrors = state.showValidationErrors
                                Text(method.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = state.detailDraft.accountName,
                                    onValueChange = { text -> viewModel.updateDetailDraft { copy(accountName = text) } },
                                    label = { Text(nameLabel) },
                                    singleLine = true,
                                    isError = showErrors && errors.nameError != null,
                                    supportingText = {
                                        if (showErrors && errors.nameError != null) Text(errors.nameError, color = MaterialTheme.colorScheme.error)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(
                                    value = state.detailDraft.accountNumber,
                                    onValueChange = { text ->
                                        viewModel.updateDetailDraft { copy(accountNumber = sanitizeAccountNumberInput(method.type, text)) }
                                    },
                                    label = { Text(numberLabel) },
                                    singleLine = true,
                                    keyboardOptions = numericKeyboardOptionsFor(method.type),
                                    isError = showErrors && errors.numberError != null,
                                    supportingText = {
                                        if (showErrors && errors.numberError != null) Text(errors.numberError, color = MaterialTheme.colorScheme.error)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (extraLabel != null) {
                                    Spacer(Modifier.height(8.dp))
                                    if (method.type == "bank") {
                                        BankNameDropdown(
                                            selectedBank = state.detailDraft.extraDetail,
                                            isError = showErrors && errors.extraError != null,
                                            errorText = errors.extraError,
                                            onSelect = { bank -> viewModel.updateDetailDraft { copy(extraDetail = bank) } }
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = state.detailDraft.extraDetail,
                                            onValueChange = { text -> viewModel.updateDetailDraft { copy(extraDetail = text) } },
                                            label = { Text(extraLabel) },
                                            singleLine = true,
                                            isError = showErrors && errors.extraError != null,
                                            supportingText = {
                                                if (showErrors && errors.extraError != null) Text(errors.extraError, color = MaterialTheme.colorScheme.error)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                    TextButton(onClick = viewModel::cancelEditingSavedProfile) { Text("Cancel") }
                                    Spacer(Modifier.width(4.dp))
                                    TextButton(onClick = { viewModel.saveEditedProfile(methodId) }) { Text("Save") }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PaymentMethodIcon(method, size = 26.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(method.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text(maskedSummary(profile), fontSize = 12.sp, color = TextMuted)
                                    }
                                    IconButton(onClick = { viewModel.startEditingSavedProfile(methodId) }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { viewModel.deleteSavedProfile(methodId) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// Public holiday calendar dialog
// ============================================================================

@Composable
private fun HolidayCalendarDialog(state: TariffUiState, viewModel: TariffViewModel) {
    Dialog(onDismissRequest = viewModel::closeHolidayCalendar) {
        BoxWithConstraints {
            // Cap the dialog to 90% of whatever height is actually available (portrait or
            // landscape) so it never tries to grow taller than the screen.
            val maxDialogHeight = maxHeight * 0.9f
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = CardSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(
                    Modifier
                        .padding(20.dp)
                        // If the capped height is still too short for all the rows (e.g. short
                        // landscape screens), let the content scroll instead of squeezing/
                        // overlapping the last calendar row.
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Public Holidays", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text("Kuala Lumpur, Malaysia calendar", fontSize = 11.sp, color = TextMuted)
                        }
                        IconButton(onClick = viewModel::closeHolidayCalendar) { Icon(Icons.Filled.Close, contentDescription = "Close") }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.calendarYearOptions.forEach { year ->
                            FilterChip(
                                selected = state.calendarMonth.year == year,
                                onClick = { viewModel.jumpToYear(year) },
                                label = { Text(year.toString()) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = viewModel::goToPreviousMonth) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month") }
                        Text(
                            state.calendarMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                            fontWeight = FontWeight.Bold, fontSize = 16.sp
                        )
                        IconButton(onClick = viewModel::goToNextMonth) { Icon(Icons.Filled.ChevronRight, contentDescription = "Next month") }
                    }

                    if (state.calendarBoundaryMessage != null) {
                        LaunchedEffect(state.calendarBoundaryMessage) {
                            delay(2200)
                            viewModel.clearCalendarBoundaryMessage()
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            state.calendarBoundaryMessage,
                            fontSize = 12.sp, fontWeight = FontWeight.Medium, color = WarningAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    MonthGrid(month = state.calendarMonth, holidayDates = state.holidayDates)

                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))

                    val monthHolidays = state.holidayDates.entries
                        .filter { YearMonth.from(it.key) == state.calendarMonth }
                        .sortedBy { it.key }

                    if (monthHolidays.isEmpty()) {
                        Text("No public holidays in this month.", fontSize = 13.sp, color = TextMuted)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            monthHolidays.forEach { (date, holiday) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    // Give the name the flexible space so it wraps within its own
                                    // column instead of squeezing the date into a sliver that then
                                    // wraps one letter per line.
                                    Text(
                                        holiday.name,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp)
                                    )
                                    Text(
                                        date.format(DateTimeFormatter.ofPattern("EEE, dd MMM")),
                                        fontSize = 12.sp,
                                        color = WarningAmber,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthGrid(month: YearMonth, holidayDates: Map<LocalDate, PublicHoliday>) {
    val firstDay = month.atDay(1)
    // DayOfWeek.value is Mon=1..Sun=7; rotate so the grid starts on Sunday.
    val leadingBlanks = firstDay.dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()
    val today = LocalDate.now()
    val totalCells = leadingBlanks + daysInMonth
    val rowCount = (totalCells + 6) / 7

    Column {
        Row(Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { label ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(label, fontSize = 11.sp, color = TextMuted, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        for (row in 0 until rowCount) {
            Row(Modifier.fillMaxWidth()) {
                for (col in 0..6) {
                    val dayNumber = row * 7 + col - leadingBlanks + 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (dayNumber in 1..daysInMonth) {
                            val date = month.atDay(dayNumber)
                            val holiday = holidayDates[date]
                            val isToday = date == today
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            holiday != null -> WarningAmber
                                            isToday -> BrandPrimaryContainer
                                            else -> Color.Transparent
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$dayNumber",
                                    fontSize = 12.sp,
                                    fontWeight = if (holiday != null || isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        holiday != null -> Color.White
                                        isToday -> BrandPrimary
                                        else -> TextSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
