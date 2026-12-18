package com.example.smartpark.ui.screens.admin

import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.ui.viewmodel.AdminTariffViewModel
import com.example.smartpark.ui.viewmodel.HolidayDraft
import com.example.smartpark.ui.viewmodel.PaymentMethodDraft
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Admin side of Module 4: CRUD for the payment method catalog (with an
 * uploaded icon) and CRUD for public holidays (Kuala Lumpur, Malaysia
 * calendar), since both move or get re-gazetted from year to year.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminTariffScreen(viewModel: AdminTariffViewModel) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { AppHeader(title = "Tariff settings", subtitle = "Admin · payment methods & holidays") }
    ) { padding ->
        if (state.isLoading) {
            LoadingState(Modifier.padding(padding))
        } else {
            val today = remember { LocalDate.now().toString() }
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        icon = Icons.Filled.Payments,
                        tint = BrandPrimary,
                        title = "Payment methods",
                        subtitle = "Shown to users when they buy a monthly pass",
                        onAdd = viewModel::openAddMethodForm
                    )
                }
                if (state.paymentMethods.isEmpty()) {
                    item { EmptyHint("No payment methods yet — tap + to add one.") }
                } else {
                    items(state.paymentMethods.sortedBy { it.displayOrder }, key = { it.id ?: it.name }) { method ->
                        PaymentMethodRow(
                            method = method,
                            onEdit = { method.id?.let(viewModel::openEditMethodForm) },
                            onDelete = { method.id?.let(viewModel::requestDeleteMethod) }
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader(
                        icon = Icons.Filled.Event,
                        tint = WarningAmber,
                        title = "Public holidays",
                        subtitle = "Kuala Lumpur calendar — update yearly as dates are gazetted",
                        onAdd = viewModel::openAddHolidayForm
                    )
                }
                if (state.holidays.isEmpty()) {
                    item { EmptyHint("No public holidays yet — tap + to add one.") }
                } else {
                    items(state.holidays.sortedBy { it.date }, key = { it.id ?: it.date }) { holiday ->
                        HolidayRow(
                            holiday = holiday,
                            isPast = holiday.date < today,
                            onEdit = { holiday.id?.let(viewModel::openEditHolidayForm) },
                            onDelete = { holiday.id?.let(viewModel::requestDeleteHoliday) }
                        )
                    }
                }
            }
        }
    }

    if (state.showMethodForm) {
        PaymentMethodFormDialog(
            editingMethodId = state.editingMethodId,
            draft = state.methodDraft,
            isSaving = state.isSaving,
            onDraftChange = viewModel::updateMethodDraft,
            onPickIcon = viewModel::pickMethodIcon,
            onDismiss = viewModel::closeMethodForm,
            onSubmit = viewModel::saveMethod
        )
    }

    state.deletingMethod?.let { method ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteMethod,
            containerColor = CardSurface,
            shape = MaterialTheme.shapes.extraLarge,
            icon = { IconBadge(Icons.Filled.Delete, StatusFull) },
            title = { Text("Delete payment method?") },
            text = { Text("This removes \"${method.name}\" and any saved user details for it. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = { method.id?.let(viewModel::deleteMethod) }
                ) { Text(if (state.isSaving) "Deleting…" else "Delete", color = StatusFull) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDeleteMethod) { Text("Cancel") } }
        )
    }

    if (state.showHolidayForm) {
        HolidayFormDialog(
            editingHolidayId = state.editingHolidayId,
            draft = state.holidayDraft,
            isSaving = state.isSaving,
            onDraftChange = viewModel::updateHolidayDraft,
            onDismiss = viewModel::closeHolidayForm,
            onSubmit = viewModel::saveHoliday,
            showDatePicker = state.showHolidayDatePicker,
            selectedDateMillis = state.holidayPickerSelectedMillis,
            onOpenDatePicker = viewModel::openHolidayDatePicker,
            onCloseDatePicker = viewModel::closeHolidayDatePicker,
            onUpdateDateSelection = viewModel::updateHolidayPickerSelection
        )
    }

    state.deletingHoliday?.let { holiday ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDeleteHoliday,
            containerColor = CardSurface,
            shape = MaterialTheme.shapes.extraLarge,
            icon = { IconBadge(Icons.Filled.Delete, StatusFull) },
            title = { Text("Delete public holiday?") },
            text = { Text("This permanently removes \"${holiday.name}\" (${holiday.date}).") },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = { holiday.id?.let(viewModel::deleteHoliday) }
                ) { Text(if (state.isSaving) "Deleting…" else "Delete", color = StatusFull) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDeleteHoliday) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, tint: Color, title: String, subtitle: String, onAdd: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tint, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        FilledIconButton(
            onClick = onAdd,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = BrandPrimary)
        ) { Icon(Icons.Filled.Add, contentDescription = "Add $title") }
    }
}

@Composable
private fun EmptyHint(text: String) {
    AppCard { Text(text, color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun RowActions(onEdit: () -> Unit, onDelete: () -> Unit) {
    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = BrandPrimary) }
    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = StatusFull) }
}

@Composable
private fun PaymentMethodRow(method: PaymentMethod, onEdit: () -> Unit, onDelete: () -> Unit) {
    AppCard(onClick = onEdit, contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PaymentMethodIcon(method, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(method.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(method.type.uppercase(), BrandPrimary)
                    if (method.isActive) StatusPill("Visible", StatusAvailable, StatusAvailableBg)
                    else StatusPill("Hidden", TextMuted, DividerColor)
                }
            }
            RowActions(onEdit, onDelete)
        }
    }
}

@Composable
private fun HolidayRow(holiday: PublicHoliday, isPast: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val date = remember(holiday.date) { runCatching { LocalDate.parse(holiday.date) }.getOrNull() }
    val accent = if (isPast) TextMuted else WarningAmber
    AppCard(onClick = onEdit, contentPadding = PaddingValues(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(color = accent.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small) {
                Column(
                    Modifier
                        .width(48.dp)
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(date?.format(DateTimeFormatter.ofPattern("MMM"))?.uppercase() ?: "—", style = MaterialTheme.typography.labelSmall, color = accent)
                    Text(date?.dayOfMonth?.toString() ?: "?", style = MaterialTheme.typography.titleMedium, color = accent)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(holiday.name, style = MaterialTheme.typography.titleSmall, color = if (isPast) TextMuted else TextPrimary)
                Text(
                    formatDisplayDate(holiday.date) + if (isPast) " · past" else "",
                    style = MaterialTheme.typography.bodySmall, color = TextMuted
                )
            }
            RowActions(onEdit, onDelete)
        }
    }
}

private fun formatDisplayDate(iso: String): String =
    runCatching { LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy")) }.getOrDefault(iso)

// ============================================================================
// Add/Edit Payment Method dialog (name, type, display order, visibility, icon)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentMethodFormDialog(
    editingMethodId: String?,
    draft: PaymentMethodDraft,
    isSaving: Boolean,
    onDraftChange: (PaymentMethodDraft.() -> PaymentMethodDraft) -> Unit,
    onPickIcon: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit
) {
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickIcon(uri)
    }
    var typeExpanded by remember { mutableStateOf(false) }

    val isValid = draft.name.isNotBlank() && draft.displayOrder.toIntOrNull() != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(if (editingMethodId == null) "Add payment method" else "Edit payment method") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val previewModel: Any? = draft.pendingIconUri ?: draft.existingIconUrl
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(DividerColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = TextMuted)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(if (previewModel != null) "Change icon" else "Upload icon")
                    }
                }

                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { text -> onDraftChange { copy(name = text) } },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(expanded = typeExpanded, onExpandedChange = { typeExpanded = it }) {
                    OutlinedTextField(
                        value = draft.type,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(expanded = typeExpanded, onDismissRequest = { typeExpanded = false }) {
                        listOf("bank", "card", "ewallet", "qr", "other").forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t) },
                                onClick = { onDraftChange { copy(type = t) }; typeExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = draft.displayOrder,
                    onValueChange = { text -> onDraftChange { copy(displayOrder = text) } },
                    label = { Text("Display order") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = draft.displayOrder.isNotBlank() && draft.displayOrder.toIntOrNull() == null,
                    supportingText = { Text("Lower numbers show first to users") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = draft.isActive, onCheckedChange = { checked -> onDraftChange { copy(isActive = checked) } })
                    Text("Visible to users")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = isValid && !isSaving, onClick = onSubmit) {
                Text(if (isSaving) "Saving…" else "Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ============================================================================
// Add/Edit Public Holiday dialog (date via DatePicker, name)
// ============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayFormDialog(
    editingHolidayId: String?,
    draft: HolidayDraft,
    isSaving: Boolean,
    onDraftChange: (HolidayDraft.() -> HolidayDraft) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    showDatePicker: Boolean,
    selectedDateMillis: Long?,
    onOpenDatePicker: () -> Unit,
    onCloseDatePicker: () -> Unit,
    onUpdateDateSelection: (Long?) -> Unit
) {
    val isDateValid = remember(draft.date) { runCatching { LocalDate.parse(draft.date) }.isSuccess }
    val isValid = isDateValid && draft.name.isNotBlank()

    // Show the calendar on its own instead of stacking it over the form —
    // two dialogs at once double up the scrim and crowd the grid.
    if (showDatePicker) {
        HolidayDatePickerDialog(
            draftDate = draft.date,
            selectedDateMillis = selectedDateMillis,
            onUpdateDateSelection = onUpdateDateSelection,
            onConfirm = { picked ->
                onDraftChange { copy(date = picked.format(DateTimeFormatter.ISO_LOCAL_DATE)) }
                onCloseDatePicker()
            },
            onCancel = onCloseDatePicker
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(if (editingHolidayId == null) "Add public holiday" else "Edit public holiday") },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // The whole field opens the picker, not just the little icon.
                Box(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = if (isDateValid) formatDisplayDate(draft.date) else draft.date,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Date") },
                        placeholder = { Text("Tap to choose a date") },
                        trailingIcon = {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onOpenDatePicker)
                    )
                }
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { text -> onDraftChange { copy(name = text) } },
                    label = { Text("Holiday name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Uses the Kuala Lumpur, Malaysia public holiday calendar.",
                    style = MaterialTheme.typography.bodySmall, color = TextMuted
                )
            }
        },
        confirmButton = {
            TextButton(enabled = isValid && !isSaving, onClick = onSubmit) {
                Text(if (isSaving) "Saving…" else "Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HolidayDatePickerDialog(
    draftDate: String,
    selectedDateMillis: Long?,
    onUpdateDateSelection: (Long?) -> Unit,
    onConfirm: (LocalDate) -> Unit,
    onCancel: () -> Unit
) {
    val initialMillis = remember(draftDate) {
        runCatching {
            LocalDate.parse(draftDate).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrDefault(System.currentTimeMillis())
    }
    val yearRange = remember {
        val thisYear = LocalDate.now().year
        (thisYear - 2)..(thisYear + 5)
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDateMillis ?: initialMillis,
        yearRange = yearRange
    )

    LaunchedEffect(datePickerState.selectedDateMillis) {
        onUpdateDateSelection(datePickerState.selectedDateMillis)
    }

    DatePickerDialog(
        onDismissRequest = onCancel,
        confirmButton = {
            TextButton(
                enabled = datePickerState.selectedDateMillis != null,
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                }
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
        ) {
            DatePicker(
                state = datePickerState,
                showModeToggle = false,
                // A compact one-line title in place of the stock two-line header.
                title = {
                    Text(
                        "Holiday date",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp)
                    )
                },
                headline = {
                    Text(
                        text = datePickerState.selectedDateMillis?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                                .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))
                        } ?: "Select a date",
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 12.dp)
                    )
                }
            )
        }
    }
}