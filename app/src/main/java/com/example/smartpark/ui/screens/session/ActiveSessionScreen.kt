package com.example.smartpark.ui.screens.session

import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.ui.viewmodel.FPX_BANKS
import com.example.smartpark.ui.viewmodel.PaymentDetailDraft
import com.example.smartpark.ui.viewmodel.SessionUiState
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.ui.viewmodel.sanitizeAccountNumberInput
import com.example.smartpark.ui.viewmodel.validatePaymentDetail
import com.example.smartpark.util.DateUtils


@Composable
fun ActiveSessionScreen(
    viewModel: SessionViewModel,
    onCheckedOut: () -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.receipt) {
        if (state.receipt != null) onCheckedOut()
    }

    // Now uses ViewModel state - absolutely bulletproof against rotation!
    if (state.showPaymentDialog) {
        Dialog(
            onDismissRequest = { viewModel.setPaymentDialogVisible(false) },
            // Default dialog width is capped by the platform regardless of screen
            // orientation/width, which is why it stayed narrow in landscape. Turning this off
            // lets the dialog actually use more of a wide (landscape) screen.
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PaymentMethodDialog(
                state = state,
                onSelectMethod = viewModel::selectPaymentMethod,
                onDetailChange = viewModel::updateDetailDraft,
                onRememberChange = viewModel::setRememberDetail,
                onDismiss = { viewModel.setPaymentDialogVisible(false) },
                onConfirm = {
                    viewModel.checkout {
                        viewModel.setPaymentDialogVisible(false)
                    }
                }
            )
        }
    }

    val session = state.session

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(
            title = session?.lotNumber?.let { "Parked at $it" } ?: "Parking session",
            subtitle = "Active session",
            onBack = onBack
        ) {
            if (session != null) {
                StatusPill("In progress", Color.White, Color.White.copy(alpha = 0.18f), icon = Icons.Filled.LocalParking)
            }
        }

        if (session == null) {
            LoadingState()
            return@Column
        }

        // Live "hh:mm:ss" timer, ticking every second on screen. The fee
        // itself is refreshed by the ViewModel every 15 seconds.
        val startedAt = remember(session.startTime) { DateUtils.parseLocal(session.startTime) }
        var elapsedSeconds by remember(session.startTime) { mutableLongStateOf(0L) }
        LaunchedEffect(session.startTime) {
            while (startedAt != null) {
                elapsedSeconds = java.time.Duration.between(startedAt, java.time.LocalDateTime.now()).seconds
                kotlinx.coroutines.delay(1_000L)
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Timer + fee
            AppCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Time parked", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Text(
                        if (startedAt != null) DateUtils.formatClock(elapsedSeconds)
                        else DateUtils.minutesToHoursMinutes(state.elapsedMinutes),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.Bold,
                        color = BrandPrimary
                    )
                    Text(
                        "Started ${DateUtils.formatForDisplay(session.startTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = DividerColor)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.Payments, BrandAccent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Current fee", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        Text(
                            state.currentFee?.let { formatRm(it.amount) } ?: "Calculating…",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                    }
                }
                state.currentFee?.note?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }

            // Discounts that apply
            state.currentFee?.let { fee ->
                if (fee.usedMonthlyPass || fee.isHoliday || fee.specialPlanApplied != null) {
                    AppCard {
                        SectionTitle("Applied to this session")
                        if (fee.usedMonthlyPass) InfoRow("Monthly pass", "Covered", Icons.Filled.CardMembership, StatusAvailable)
                        if (fee.isHoliday) InfoRow("Public holiday rate", "Applied", Icons.Filled.Celebration, StatusAvailable)
                        fee.specialPlanApplied?.let { InfoRow("Discount", it, Icons.Filled.Sell, StatusAvailable) }
                    }
                }
            }

            state.error?.let { MessageBanner(it, StatusFull, Icons.Filled.ErrorOutline) }

            MessageBanner(
                "No need to \"extend\" — just keep parking and the fee updates automatically. " +
                    "You can also leave this screen and pay later from History.",
                BrandPrimary,
                Icons.Filled.Info
            )
        }

        // Actions pinned to the bottom
        Surface(color = CardSurface, shadowElevation = 8.dp) {
            Column(Modifier.padding(16.dp)) {
                PrimaryButton(
                    "Check out & pay",
                    { viewModel.setPaymentDialogVisible(true) },
                    icon = Icons.Filled.Payment
                )
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Back — pay later", onBack, icon = Icons.Filled.Schedule)
            }
        }
    }
}

// ============================================================================
// Payment Method Dialog & Icon Helpers
// ============================================================================

@Composable
private fun PaymentMethodDialog(
    state: SessionUiState,
    onSelectMethod: (String) -> Unit,
    onDetailChange: ((PaymentDetailDraft.() -> PaymentDetailDraft)) -> Unit,
    onRememberChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    // Base the column count on actual device rotation, not measured dialog width — the dialog's
    // own width doesn't reliably reflect landscape vs portrait (see comments at the call site).
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val columns = if (isLandscape) 3 else 2

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = CardSurface,
        modifier = Modifier
            // usePlatformDefaultWidth = false (set at the call site) means this now has to size
            // itself explicitly instead of relying on the platform's default dialog width.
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
                    Text("Payment method", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Choose how you'd like to pay",
                        style = MaterialTheme.typography.bodySmall, color = TextMuted
                    )
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            Surface(color = BrandPrimaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total to pay", style = MaterialTheme.typography.bodyMedium, color = BrandPrimaryDark, modifier = Modifier.weight(1f))
                    Text(
                        formatRm(state.currentFee?.amount ?: 0.0),
                        style = MaterialTheme.typography.titleLarge, color = BrandPrimary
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
                    Text("Loading payment methods...", color = TextMuted, fontSize = 13.sp)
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

            Spacer(Modifier.height(14.dp))
            Text(
                "This is a class-project payment flow — no real money moves and no bank/e-wallet is contacted.",
                fontSize = 10.sp, color = TextMuted, modifier = Modifier.fillMaxWidth()
            )
            state.error?.let {
                Spacer(Modifier.height(10.dp))
                MessageBanner(it, StatusFull, Icons.Filled.ErrorOutline)
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "Pay ${formatRm(state.currentFee?.amount ?: 0.0)}",
                onClick = onConfirm,
                icon = Icons.Filled.Lock,
                enabled = state.selectedMethodId != null,
                loading = state.isLoading
            )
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
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) BrandPrimaryContainer else CardSurface),
        border = BorderStroke(1.5.dp, if (selected) BrandPrimary else DividerColor)
    ) {
        Row(
            modifier = Modifier.padding(8.dp).fillMaxWidth().fillMaxHeight(),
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
            modifier = Modifier.fillMaxWidth().menuAnchor()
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