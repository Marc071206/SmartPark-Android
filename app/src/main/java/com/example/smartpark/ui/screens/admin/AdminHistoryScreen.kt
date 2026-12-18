package com.example.smartpark.ui.screens.admin

import com.example.smartpark.ui.theme.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.viewmodel.AdminHistoryViewModel
import com.example.smartpark.ui.viewmodel.SessionEditDraft
import com.example.smartpark.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminHistoryScreen(
    viewModel: AdminHistoryViewModel,
    onLogout: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val selectedUser = state.selectedUser

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(if (selectedUser == null) "User History" else selectedUser.fullName ?: selectedUser.username) },
                navigationIcon = {
                    if (selectedUser != null) {
                        IconButton(onClick = { viewModel.clearSelectedUser() }) {
                            Icon(Icons.Filled.ArrowBack, contentDescription = "Back to users")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Filled.Logout, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                selectedUser == null -> UserListSection(
                    users = state.users,
                    sessionCountByUserId = state.sessionCountByUserId,
                    onSelectUser = { viewModel.selectUser(it) }
                )
                else -> UserHistorySection(
                    sessions = state.sessionsForSelectedUser,
                    lotsById = state.lotsById,
                    onEdit = { session -> session.id?.let { viewModel.openEditForm(it) } }
                )
            }
        }
    }

    if (state.editingSessionId != null) {
        EditSessionDialog(
            draft = state.draft,
            isSaving = state.isSaving,
            onDraftChange = { transform -> viewModel.updateDraft(transform) },
            onDismiss = { viewModel.closeEditForm() },
            onSave = { viewModel.saveEdit() }
        )
    }
}

@Composable
private fun UserListSection(
    users: List<User>,
    sessionCountByUserId: Map<String, Int>,
    onSelectUser: (String) -> Unit
) {
    if (users.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No users found.", color = TextMuted)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(users, key = { it.id ?: it.username }) { user ->
            UserRowCard(
                user = user,
                sessionCount = sessionCountByUserId[user.id] ?: 0,
                onClick = { user.id?.let(onSelectUser) }
            )
        }
    }
}

@Composable
private fun UserRowCard(user: User, sessionCount: Int, onClick: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = TextMuted)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(user.fullName ?: user.username, style = MaterialTheme.typography.titleMedium)
                    Text("@${user.username} · ${user.userType}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
            }
            Text(
                "$sessionCount session${if (sessionCount == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun UserHistorySection(
    sessions: List<ParkingSession>,
    lotsById: Map<String, ParkingLot>,
    onEdit: (ParkingSession) -> Unit
) {
    if (sessions.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("This user has no parking history yet.", color = TextMuted)
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(sessions, key = { it.id ?: "${it.userId}-${it.startTime}" }) { session ->
            SessionRowCard(session, lot = lotsById[session.parkingLotId], onEdit = { onEdit(session) })
        }
    }
}

@Composable
private fun SessionRowCard(session: ParkingSession, lot: ParkingLot?, onEdit: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(lot?.name ?: "Parking lot", style = MaterialTheme.typography.titleMedium)
                Text("Zone ${lot?.zone ?: "-"} · Bay ${session.lotNumber}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Start: ${DateUtils.formatHistoryTimestamp(session.startTime)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "End: ${session.endTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "-"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "RM%.2f · %s".format(session.fee ?: 0.0, session.status),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (session.status == "active") MaterialTheme.colorScheme.error else StatusAvailable
                )
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit history") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSessionDialog(
    draft: SessionEditDraft,
    isSaving: Boolean,
    onDraftChange: ((SessionEditDraft) -> SessionEditDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    var statusExpanded by remember { mutableStateOf(false) }
    val dateRegex = remember { Regex("^\\d{4}-\\d{2}-\\d{2}$") }
    // HH:mm, hour 00–23 (plus 24:00 as a common way to write "until midnight").
    val timeRegex = remember { Regex("^([01]\\d|2[0-3]):[0-5]\\d$|^24:00$") }

    val isStartDateValid = draft.startDate.matches(dateRegex)
    val isStartTimeValid = draft.startTime.matches(timeRegex)
    val isEndDateValid = draft.endDate.isBlank() || draft.endDate.matches(dateRegex)
    val isEndTimeValid = draft.endTime.isBlank() || draft.endTime.matches(timeRegex)
    // End date and end time are optional together (still-active session), but if one is filled the other must be too.
    val isEndConsistent = draft.endDate.isBlank() == draft.endTime.isBlank()
    val feeDouble = draft.fee.toDoubleOrNull()
    val isFeeValid = draft.fee.isBlank() || feeDouble != null

    val isValid = draft.lotNumber.isNotBlank() &&
        isStartDateValid && isStartTimeValid &&
        isEndDateValid && isEndTimeValid && isEndConsistent &&
        isFeeValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit History Entry") },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.lotNumber,
                    onValueChange = { text -> onDraftChange { it.copy(lotNumber = text) } },
                    label = { Text("Bay / lot number") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Start", style = MaterialTheme.typography.labelLarge, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.startDate,
                        onValueChange = { text -> onDraftChange { it.copy(startDate = text) } },
                        label = { Text("Start date") },
                        isError = draft.startDate.isNotBlank() && !isStartDateValid,
                        supportingText = { Text("yyyy-MM-dd") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.startTime,
                        onValueChange = { text -> onDraftChange { it.copy(startTime = text) } },
                        label = { Text("Start time") },
                        isError = draft.startTime.isNotBlank() && !isStartTimeValid,
                        supportingText = { Text("HH:mm, e.g. 09:00") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("End (blank if still active)", style = MaterialTheme.typography.labelLarge, color = TextMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.endDate,
                        onValueChange = { text -> onDraftChange { it.copy(endDate = text) } },
                        label = { Text("End date") },
                        isError = (draft.endDate.isNotBlank() && !isEndDateValid) || !isEndConsistent,
                        supportingText = { Text("yyyy-MM-dd") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.endTime,
                        onValueChange = { text -> onDraftChange { it.copy(endTime = text) } },
                        label = { Text("End time") },
                        isError = (draft.endTime.isNotBlank() && !isEndTimeValid) || !isEndConsistent,
                        supportingText = { Text("HH:mm, e.g. 22:30") },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = draft.fee,
                    onValueChange = { text -> onDraftChange { it.copy(fee = text) } },
                    label = { Text("Fee (RM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = draft.fee.isNotBlank() && !isFeeValid,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(expanded = statusExpanded, onExpandedChange = { statusExpanded = it }) {
                    OutlinedTextField(
                        value = draft.status,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        modifier = Modifier.fillMaxWidth().menuAnchor()
                    )
                    ExposedDropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        listOf("active", "completed").forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s) },
                                onClick = {
                                    onDraftChange { it.copy(status = s) }
                                    statusExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = isValid && !isSaving, onClick = onSave) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
