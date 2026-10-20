package com.example.smartpark.ui.screens.session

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

private val PurplePrimary = Color(0xFF673AB7)
private val PurpleContainer = Color(0xFFEDE7F6)
private val TealAccent = Color(0xFF009688)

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

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val session = state.session
        if (session == null) {
            CircularProgressIndicator(color = PurplePrimary)
            return@Column
        }

        Text("Parked at ${session.lotNumber}", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(4.dp))
        Text("Started: ${DateUtils.formatForDisplay(session.startTime)}", style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(32.dp))
        Text(DateUtils.minutesToHoursMinutes(state.elapsedMinutes), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("elapsed", style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(16.dp))
        state.currentFee?.let { fee ->
            Text("RM%.2f".format(fee.amount), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(fee.note, style = MaterialTheme.typography.bodySmall)
            if (fee.usedMonthlyPass) Text("Covered by monthly pass", color = MaterialTheme.colorScheme.secondary)
            if (fee.isHoliday) Text("Public holiday rate applied", color = MaterialTheme.colorScheme.secondary)
            fee.specialPlanApplied?.let { Text("Discount applied: $it", color = MaterialTheme.colorScheme.secondary) }
        }

        Spacer(Modifier.height(40.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Back")
        }
        Text(
            "Your car stays parked — you can pay later from History.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        Button(
            onClick = { viewModel.setPaymentDialogVisible(true) }, // Tells ViewModel to open dialog
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
        ) {
            Text("Checkout & pay", color = Color.White)
        }
        Text(
            "Tip: you don't need to do anything to \"extend\" — just keep parking, the fee updates automatically.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

// ============================================================================
// Payment Method Dialog & Icon Helpers
// ============================================================================

private fun fallbackIconVector(type: String) = when (type) {
    "card" -> Icons.Filled.CreditCard
    "bank" -> Icons.Filled.AccountBalance
    "ewallet" -> Icons.Filled.AccountBalanceWallet
    "qr" -> Icons.Filled.QrCode2
    else -> Icons.Filled.Payments
}

private fun fallbackIconColor(type: String) = when (type) {
    "card" -> Color(0xFF1565C0)
    "bank" -> Color(0xFF00695C)
    "ewallet" -> Color(0xFFEF6C00)
    "qr" -> Color(0xFF6A1B9A)
    else -> Color(0xFF616161)
}

@Composable
fun PaymentMethodIcon(method: PaymentMethod, size: androidx.compose.ui.unit.Dp) {
    if (!method.iconUrl.isNullOrBlank()) {
        AsyncImage(
            model = method.iconUrl,
            contentDescription = method.name,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(4.dp))
                .background(fallbackIconColor(method.type)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                fallbackIconVector(method.type),
                contentDescription = method.name,
                tint = Color.White,
                modifier = Modifier.size(size * 0.6f)
            )
        }
    }
}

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
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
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
                    Text("Select Payment Method", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Choose your preferred payment method and click 'Proceed'",
                        fontSize = 12.sp, color = Color.Gray
                    )
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            Surface(color = PurpleContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("Total : ", fontSize = 15.sp, color = Color.DarkGray)
                    Text(
                        "RM${"%.2f".format(state.currentFee?.amount ?: 0.0)}",
                        fontSize = 17.sp, fontWeight = FontWeight.Bold, color = PurplePrimary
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
                    Text("Loading payment methods...", color = Color.Gray, fontSize = 13.sp)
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
                            fontWeight = FontWeight.Medium, fontSize = 13.sp, color = Color.DarkGray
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
                            Text("Remember this detail for next time", fontSize = 12.sp, color = Color.DarkGray)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                "This is a class-project payment flow — no real money moves and no bank/e-wallet is contacted.",
                fontSize = 10.sp, color = Color.Gray, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onConfirm,
                enabled = state.selectedMethodId != null,
                colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("PROCEED", fontWeight = FontWeight.Bold, color = Color.White)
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
        colors = CardDefaults.outlinedCardColors(containerColor = if (selected) PurpleContainer else Color.White),
        border = BorderStroke(1.5.dp, if (selected) PurplePrimary else Color(0xFFE0E0E0))
    ) {
        Row(
            modifier = Modifier.padding(8.dp).fillMaxWidth().fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = PurplePrimary),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(4.dp))
            PaymentMethodIcon(method, size = 26.dp)
            Spacer(Modifier.width(6.dp))
            Column(Modifier.weight(1f)) {
                Text(method.name, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                if (hasSaved) Text("Saved", fontSize = 10.sp, color = TealAccent, fontWeight = FontWeight.Bold)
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