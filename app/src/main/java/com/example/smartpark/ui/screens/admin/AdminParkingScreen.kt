package com.example.smartpark.ui.screens.admin

import com.example.smartpark.ui.theme.*
import com.example.smartpark.ui.components.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.ui.viewmodel.AdminParkingViewModel
import com.example.smartpark.ui.viewmodel.ParkingLotDraft

private val ZONES = listOf("A", "B", "C")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminParkingScreen(
    viewModel: AdminParkingViewModel,
    onLogout: () -> Unit
) {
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
        topBar = {
            AppHeader(
                title = "Parking lots",
                subtitle = "Admin · ${state.lots.size} lots · ${state.lots.sumOf { it.availableSlots }}/${state.lots.sumOf { it.totalSlots }} slots free",
                actions = { HeaderAction(Icons.AutoMirrored.Filled.Logout, "Log out", onLogout) }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { viewModel.openAddForm() },
                containerColor = BrandPrimary,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add lot") }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                state.isLoading -> LoadingState()
                state.lots.isEmpty() -> EmptyState(
                    icon = Icons.Filled.LocalParking,
                    title = "No parking lots yet",
                    message = "Add your first parking lot to make it visible to drivers.",
                    actionLabel = "Add lot",
                    onAction = { viewModel.openAddForm() }
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Bottom padding keeps the last card clear of the floating button.
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.lots, key = { it.id ?: it.name }) { lot ->
                        ParkingLotCard(
                            lot = lot,
                            onEdit = { lot.id?.let { viewModel.openEditForm(it) } },
                            onDelete = { lot.id?.let { viewModel.requestDelete(it) } }
                        )
                    }
                }
            }
        }
    }

    if (state.showForm) {
        ParkingLotFormDialog(
            editingLotId = state.editingLotId,
            draft = state.draft,
            isSaving = state.isSaving,
            onDraftChange = { transform -> viewModel.updateDraft(transform) },
            zoneExpanded = state.zoneExpanded,
            focusedField = state.focusedField,
            fieldSelections = state.fieldSelections,
            onZoneExpandedChange = { viewModel.setZoneExpanded(it) },
            onFocusedFieldChange = { viewModel.setFocusedField(it) },
            onFieldSelectionChange = { field, selection -> viewModel.setFieldSelection(field, selection) },
            onDismiss = { viewModel.closeForm() },
            onSubmit = { lot ->
                if (state.editingLotId == null) {
                    viewModel.addLot(lot)
                } else {
                    viewModel.updateLot(lot)
                }
            }
        )
    }

    state.deletingLot?.let { lot ->
        AlertDialog(
            onDismissRequest = { viewModel.cancelDelete() },
            containerColor = CardSurface,
            shape = MaterialTheme.shapes.extraLarge,
            icon = { IconBadge(Icons.Filled.Delete, StatusFull) },
            title = { Text("Delete parking lot?") },
            text = { Text("This will permanently remove \"${lot.name}\". This cannot be undone.") },
            confirmButton = {
                TextButton(
                    enabled = !state.isSaving,
                    onClick = { viewModel.deleteLot(lot) }
                ) {
                    Text(if (state.isSaving) "Deleting…" else "Delete", color = StatusFull)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDelete() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ParkingLotCard(
    lot: ParkingLot,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusColor, statusBg, statusLabel) = availabilityStatus(lot.availableSlots, lot.totalSlots)
    AppCard(onClick = onEdit, contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 4.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoneBadge(lot.zone)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(lot.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Schedule, null, tint = TextMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (lot.is24Hours) "Open 24 hours" else "${lot.openingTime} – ${lot.closingTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                StatusPill("$statusLabel · ${lot.availableSlots}/${lot.totalSlots}", statusColor, statusBg)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit", tint = BrandPrimary) }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = StatusFull) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ParkingLotFormDialog(
    editingLotId: String?,
    draft: ParkingLotDraft,
    isSaving: Boolean,
    onDraftChange: ((ParkingLotDraft) -> ParkingLotDraft) -> Unit,
    zoneExpanded: Boolean,
    focusedField: String?,
    fieldSelections: Map<String, androidx.compose.ui.text.TextRange>,
    onZoneExpandedChange: (Boolean) -> Unit,
    onFocusedFieldChange: (String?) -> Unit,
    onFieldSelectionChange: (String, androidx.compose.ui.text.TextRange) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (ParkingLot) -> Unit
) {
    // The field *values* already survive rotation via [draft] (ViewModel state), but
    // keyboard focus itself is transient Compose state that the framework does not
    // restore on its own — the Activity recreate always drops it, which otherwise
    // means the cursor jumps to the first field (or disappears) and the user has to
    // tap back into whatever they were editing. So we remember which field last had
    // focus and hand focus straight back to it once that field has actually finished
    // laying out inside the dialog's Popup window — requesting focus any earlier
    // (e.g. from a plain LaunchedEffect(Unit)) silently no-ops because the node
    // isn't attached/placed yet on the very first composition frame after rotation.
    // These states are owned by the ViewModel so the dialog/dropdown/focused field
    // are restored after Activity recreation during rotation.
    val focusRequesters = remember {
        listOf("name", "zone", "latitude", "longitude", "totalSlots", "availableSlots", "openingTime", "closingTime")
            .associateWith { FocusRequester() }
    }
    var focusRestored by remember { mutableStateOf(false) }
    var restoringFocus by remember { mutableStateOf(false) }

    // Keep the complete editing state (text + cursor/selection) for EVERY editable field.
    // Plain String state cannot preserve the cursor after an Activity recreation.
    val fieldValues = remember {
        mutableStateMapOf<String, TextFieldValue>().apply {
            listOf(
                "name" to draft.name,
                "latitude" to draft.latitude,
                "longitude" to draft.longitude,
                "totalSlots" to draft.totalSlots,
                "availableSlots" to draft.availableSlots,
                "openingTime" to draft.openingTime,
                "closingTime" to draft.closingTime
            ).forEach { (key, text) ->
                this[key] = TextFieldValue(
                    text = text,
                    selection = fieldSelections[key] ?: androidx.compose.ui.text.TextRange(text.length)
                )
            }
        }
    }

    fun fieldValue(key: String, text: String): TextFieldValue {
        val current = fieldValues[key]
        if (current == null) {
            val value = TextFieldValue(text, selection = fieldSelections[key] ?: androidx.compose.ui.text.TextRange(text.length))
            fieldValues[key] = value
            return value
        }
        return current
    }

    fun updateField(key: String, value: TextFieldValue, updateDraft: ParkingLotDraft.(String) -> ParkingLotDraft) {
        fieldValues[key] = value
        onDraftChange { it.updateDraft(value.text) }
        onFieldSelectionChange(key, value.selection)
    }

    // After rotation Android/Compose may temporarily give focus to the first
    // focusable field (for example Latitude). Do not record that temporary focus
    // as the user's real focus. Instead, restore the field saved in the ViewModel
    // after the dialog has been attached, then allow normal focus changes again.
    LaunchedEffect(focusedField, zoneExpanded) {
        if (!zoneExpanded && focusedField != null) {
            restoringFocus = true
            focusRestored = false
            withFrameNanos { }
            withFrameNanos { }
            focusRequesters[focusedField]?.requestFocus()
            focusRestored = true
            restoringFocus = false
        }
    }

    fun Modifier.trackFocus(key: String): Modifier =
        this.focusRequester(focusRequesters.getValue(key))
            .onFocusChanged {
                if (it.isFocused && !restoringFocus) {
                    onFocusedFieldChange(key)
                }
            }

    val totalSlotsInt = draft.totalSlots.toIntOrNull()
    val availableSlotsInt = draft.availableSlots.toIntOrNull()
    val latitudeDouble = draft.latitude.toDoubleOrNull()
    val longitudeDouble = draft.longitude.toDoubleOrNull()

    // HH:mm, hour 00–23 (plus 24:00 as a common way to write "until midnight") —
    // still rejects garbage like "99999" or "25:61".
    val timeRegex = remember { Regex("^([01]\\d|2[0-3]):[0-5]\\d$|^24:00$") }
    val isOpeningTimeValid = draft.openingTime.matches(timeRegex)
    val isClosingTimeValid = draft.closingTime.matches(timeRegex)

    val isLatitudeInRange = latitudeDouble != null && latitudeDouble in -90.0..90.0
    val isLongitudeInRange = longitudeDouble != null && longitudeDouble in -180.0..180.0

    val isValid = draft.name.isNotBlank() &&
        isLatitudeInRange &&
        isLongitudeInRange &&
        totalSlotsInt != null && totalSlotsInt > 0 &&
        availableSlotsInt != null && availableSlotsInt in 0..(totalSlotsInt ?: 0) &&
        (draft.is24Hours || (isOpeningTimeValid && isClosingTimeValid))

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardSurface,
        shape = MaterialTheme.shapes.extraLarge,
        icon = { IconBadge(if (editingLotId == null) Icons.Filled.Add else Icons.Filled.Edit, BrandPrimary) },
        title = { Text(if (editingLotId == null) "Add parking lot" else "Edit parking lot") },
        text = {
            // Scrollable + height-capped so the form never gets clipped or pushed
            // off-screen in landscape, where the available vertical space is much
            // smaller than portrait — it scrolls instead of overflowing invisibly.
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fieldValue("name", draft.name),
                    onValueChange = { updateField("name", it) { text -> copy(name = text) } },
                    label = { Text("Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .trackFocus("name")
                )

                ExposedDropdownMenuBox(expanded = zoneExpanded, onExpandedChange = { onZoneExpandedChange(it) }) {
                    OutlinedTextField(
                        value = draft.zone, onValueChange = {}, readOnly = true,
                        label = { Text("Zone") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                            .trackFocus("zone")
                    )
                    ExposedDropdownMenu(expanded = zoneExpanded, onDismissRequest = { onZoneExpandedChange(false) }) {
                        ZONES.forEach { z ->
                            DropdownMenuItem(
                                text = { Text(z) },
                                onClick = {
                                    onDraftChange { it.copy(zone = z) }
                                    onZoneExpandedChange(false)
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fieldValue("latitude", draft.latitude),
                        onValueChange = { updateField("latitude", it) { text -> copy(latitude = text) } },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = draft.latitude.isNotBlank() && !isLatitudeInRange,
                        supportingText = {
                            if (draft.latitude.isNotBlank() && !isLatitudeInRange) Text("Must be -90 to 90")
                        },
                        modifier = Modifier.weight(1f).trackFocus("latitude")
                    )
                    OutlinedTextField(
                        value = fieldValue("longitude", draft.longitude),
                        onValueChange = { updateField("longitude", it) { text -> copy(longitude = text) } },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = draft.longitude.isNotBlank() && !isLongitudeInRange,
                        supportingText = {
                            if (draft.longitude.isNotBlank() && !isLongitudeInRange) Text("Must be -180 to 180")
                        },
                        modifier = Modifier.weight(1f).trackFocus("longitude")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fieldValue("totalSlots", draft.totalSlots),
                        onValueChange = { updateField("totalSlots", it) { text -> copy(totalSlots = text) } },
                        label = { Text("Total slots") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = draft.totalSlots.isNotBlank() && (totalSlotsInt == null || totalSlotsInt <= 0),
                        modifier = Modifier.weight(1f).trackFocus("totalSlots")
                    )
                    OutlinedTextField(
                        value = fieldValue("availableSlots", draft.availableSlots),
                        onValueChange = { updateField("availableSlots", it) { text -> copy(availableSlots = text) } },
                        label = { Text("Available") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = draft.availableSlots.isNotBlank() &&
                            (availableSlotsInt == null || availableSlotsInt < 0 ||
                                (totalSlotsInt != null && availableSlotsInt > totalSlotsInt)),
                        modifier = Modifier.weight(1f).trackFocus("availableSlots")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = draft.is24Hours,
                        onCheckedChange = { checked -> onDraftChange { it.copy(is24Hours = checked) } }
                    )
                    Text("Open 24 hours")
                }

                if (!draft.is24Hours) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = fieldValue("openingTime", draft.openingTime),
                            onValueChange = { updateField("openingTime", it) { text -> copy(openingTime = text) } },
                            label = { Text("Opens (HH:mm)") },
                            isError = draft.openingTime.isNotBlank() && !isOpeningTimeValid,
                            supportingText = {
                                if (draft.openingTime.isNotBlank() && !isOpeningTimeValid) Text("Use HH:mm, e.g. 09:00")
                            },
                            modifier = Modifier.weight(1f).trackFocus("openingTime")
                        )
                        OutlinedTextField(
                            value = fieldValue("closingTime", draft.closingTime),
                            onValueChange = { updateField("closingTime", it) { text -> copy(closingTime = text) } },
                            label = { Text("Closes (HH:mm)") },
                            isError = draft.closingTime.isNotBlank() && !isClosingTimeValid,
                            supportingText = {
                                if (draft.closingTime.isNotBlank() && !isClosingTimeValid) Text("Use HH:mm, e.g. 22:30 or 24:00")
                            },
                            modifier = Modifier.weight(1f).trackFocus("closingTime")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid && !isSaving,
                onClick = {
                    onSubmit(
                        ParkingLot(
                            id = editingLotId,
                            name = draft.name.trim(),
                            zone = draft.zone,
                            latitude = latitudeDouble!!,
                            longitude = longitudeDouble!!,
                            totalSlots = totalSlotsInt!!,
                            availableSlots = availableSlotsInt!!,
                            openingTime = if (draft.is24Hours) "00:00" else draft.openingTime,
                            closingTime = if (draft.is24Hours) "23:59" else draft.closingTime,
                            is24Hours = draft.is24Hours
                        )
                    )
                }
            ) { Text(if (isSaving) "Saving…" else "Save", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
