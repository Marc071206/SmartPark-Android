package com.example.smartpark.ui.screens.admin

import com.example.smartpark.ui.components.AppHeader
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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.ui.screens.tariff.PaymentMethodIcon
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
        topBar = { AppHeader(title = "Manage Tariffs", subtitle = "Admin · payment methods & holidays") }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.padding(padding).fillMaxSize()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Payment Methods",
                        subtitle = "Shown to users when they purchase a monthly pass.",
                        onAdd = viewModel::openAddMethodForm
                    )
                }
                if (state.paymentMethods.isEmpty()) {
                    item { Text("No payment methods yet — tap + to add one.", color = TextMuted, modifier = Modifier.padding(vertical = 8.dp)) }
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
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(
                        title = "Public Holidays",
                        subtitle = "Kuala Lumpur, Malaysia calendar — update yearly as new dates are gazetted.",
                        onAdd = viewModel::openAddHolidayForm
                    )
                }
                if (state.holidays.isEmpty()) {
                    item { Text("No public holidays yet — tap + to add one.", color = TextMuted, modifier = Modifier.padding(vertical = 8.dp)) }
                } else {
                    items(state.holidays.sortedBy { it.date }, key = { it.id ?: it.date }) { holiday ->
                        HolidayRow(
                            holiday = holiday,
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
            title = { Text("Delete payment method?") },
            text = { Text("This removes \"${method.name}\" and any saved user details for it. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = { method.id?.let(viewModel::deleteMethod) }
                ) { Text(if (state.isSaving) "Deleting…" else "Delete", color = MaterialTheme.colorScheme.error) }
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
            title = { Text("Delete public holiday?") },
            text = { Text("This permanently removes \"${holiday.name}\" (${holiday.date}).") },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = { holiday.id?.let(viewModel::deleteHoliday) }
                ) { Text(if (state.isSaving) "Deleting…" else "Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelDeleteHoliday) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        FilledIconButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add") }
    }
}

@Composable
private fun PaymentMethodRow(method: PaymentMethod, onEdit: () -> Unit, onDelete: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PaymentMethodIcon(method, size = 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(method.name, fontWeight = FontWeight.Medium)
                Text(
                    "${method.type} · order ${method.displayOrder}" + if (!method.isActive) " · hidden from users" else "",
                    style = MaterialTheme.typography.bodySmall, color = TextMuted
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
        }
    }
}

@Composable
private fun HolidayRow(holiday: PublicHoliday, onEdit: () -> Unit, onDelete: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(holiday.name, fontWeight = FontWeight.Medium)
                Text(formatDisplayDate(holiday.date), style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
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
        title = { Text(if (editingMethodId == null) "Add Payment Method" else "Edit Payment Method") },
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
                                .clip(RoundedCornerShape(8.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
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
                Text(if (isSaving) "Saving…" else "Save")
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
        title = { Text(if (editingHolidayId == null) "Add Public Holiday" else "Edit Public Holiday") },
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
                Text(if (isSaving) "Saving…" else "Save")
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