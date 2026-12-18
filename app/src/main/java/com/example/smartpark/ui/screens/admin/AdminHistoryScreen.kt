package com.example.smartpark.ui.screens.admin

import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    // System back closes the selected user's history instead of leaving the screen.
    BackHandler(enabled = selectedUser != null) { viewModel.clearSelectedUser() }

    Scaffold(
        containerColor = AppBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppHeader(
                title = if (selectedUser == null) "User history" else selectedUser.fullName ?: selectedUser.username,
                subtitle = if (selectedUser == null) "Admin · ${state.users.size} users"
                else "@${selectedUser.username} · ${state.sessionsForSelectedUser.size} sessions",
                onBack = if (selectedUser != null) {
                    { viewModel.clearSelectedUser() }
                } else null,
                actions = { HeaderAction(Icons.AutoMirrored.Filled.Logout, "Log out", onLogout) }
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
        EmptyState(Icons.Filled.Group, "No users yet", "Registered drivers will appear here.")
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(users, query) {
        val q = query.trim()
        if (q.isEmpty()) users
        else users.filter { (it.fullName ?: "").contains(q, ignoreCase = true) || it.username.contains(q, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by name or username") },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextMuted) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, "Clear search") }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardSurface,
                    unfocusedContainerColor = CardSurface,
                    unfocusedBorderColor = DividerColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (filtered.isEmpty()) {
            item { Text("No users match \"$query\".", color = TextMuted, modifier = Modifier.padding(8.dp)) }
        }
        items(filtered, key = { it.id ?: it.username }) { user ->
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
    val name = user.fullName ?: user.username
    AppCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(BrandPrimaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(name.take(1).uppercase(), color = BrandPrimary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("@${user.username} · ${user.userType}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
            StatusPill("$sessionCount", BrandPrimary, icon = Icons.Filled.History)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = TextMuted)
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
        EmptyState(Icons.Filled.History, "No parking history", "This user hasn't parked anywhere yet.")
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(sessions, key = { it.id ?: "${it.userId}-${it.startTime}" }) { session ->
            SessionRowCard(session, lot = lotsById[session.parkingLotId], onEdit = { onEdit(session) })
        }
    }
}

@Composable
private fun SessionRowCard(session: ParkingSession, lot: ParkingLot?, onEdit: () -> Unit) {
    val isActive = session.status == "active"
    AppCard(onClick = onEdit, contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 4.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            ZoneBadge(lot?.zone ?: "-", size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(lot?.name ?: "Parking lot", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text("Bay ${session.lotNumber}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${DateUtils.formatHistoryTimestamp(session.startTime)} → " +
                        (session.endTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "now"),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatRm(session.fee ?: 0.0), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    if (isActive) StatusPill("Active", StatusLimited, StatusLimitedBg)
                    else StatusPill("Completed", StatusAvailable, StatusAvailableBg)
                }
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit history", tint = BrandPrimary) }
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
        containerColor = CardSurface,
        shape = MaterialTheme.shapes.extraLarge,
        icon = { IconBadge(Icons.Filled.Edit, BrandPrimary) },
        title = { Text("Edit history entry") },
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
                Text(if (isSaving) "Saving…" else "Save", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
