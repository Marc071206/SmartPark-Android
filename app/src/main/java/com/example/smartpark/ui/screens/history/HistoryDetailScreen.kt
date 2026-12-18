package com.example.smartpark.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.util.DateUtils

/** Receipt-style details for a single history entry, with pay / delete actions. */
@Composable
fun HistoryDetailScreen(
    session: ParkingSession,
    viewModel: SessionViewModel,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onPayNow: () -> Unit = {}
) {
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }
    val isUnpaid = session.status == "active"

    val state by viewModel.state.collectAsState()
    val lot = state.lotsById[session.parkingLotId]
    val parkedMinutes = session.durationMinutes?.toLong()
        ?: session.endTime?.let { DateUtils.minutesBetween(session.startTime, it) }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            icon = { Icon(Icons.Filled.DeleteOutline, null, tint = StatusFull) },
            title = { Text("Delete this record?") },
            text = { Text("This parking record will be removed from your history. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDialog = false
                    // Go straight back once deleted — no extra "deleted" dialog to dismiss.
                    viewModel.deleteSelectedHistorySession { success -> if (success) onDeleted() }
                }) {
                    Text("Delete", color = StatusFull)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
            },
            containerColor = CardSurface
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(title = lot?.name ?: "Parking session", subtitle = "Session details", onBack = onBack) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("Zone ${lot?.zone ?: "-"} · Bay ${session.lotNumber}", Color.White, Color.White.copy(alpha = 0.18f))
                Spacer(Modifier.width(8.dp))
                if (isUnpaid) StatusPill("Unpaid", Color.White, StatusFull.copy(alpha = 0.6f))
                else StatusPill("Paid", Color.White, StatusAvailable.copy(alpha = 0.6f), icon = Icons.Filled.Check)
            }
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Amount
            AppCard {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (isUnpaid) "Amount due" else "Amount paid", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    Text(
                        formatRm(session.fee ?: 0.0),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (isUnpaid) StatusFull else BrandPrimary
                    )
                    if (isUnpaid) {
                        Text("Final amount is calculated when you pay", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                }
            }

            // Receipt lines
            AppCard {
                SectionTitle("Details")
                InfoRow("Started", DateUtils.formatHistoryTimestamp(session.startTime), Icons.AutoMirrored.Filled.Login)
                InfoRow("Ended", session.endTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "Still parked", Icons.AutoMirrored.Filled.Logout)
                InfoRow("Time parked", parkedMinutes?.let { DateUtils.minutesToHoursMinutes(it) } ?: "—", Icons.Filled.Timer)
                InfoRow("Bay", session.lotNumber, Icons.Filled.LocalParking)
                if (session.usedMonthlyPass) InfoRow("Monthly pass", "Used", Icons.Filled.CardMembership, StatusAvailable)
                if (session.isHoliday) InfoRow("Public holiday rate", "Applied", Icons.Filled.Celebration, StatusAvailable)
                session.specialPlanApplied?.let { InfoRow("Discount", it, Icons.Filled.Sell, StatusAvailable) }
            }

            state.error?.let { MessageBanner(it, StatusFull, Icons.Filled.ErrorOutline) }
        }

        // Actions pinned to the bottom
        Surface(color = CardSurface, shadowElevation = 8.dp) {
            Column(Modifier.padding(16.dp)) {
                if (isUnpaid) {
                    PrimaryButton("Pay now", onPayNow, icon = Icons.Filled.Payment, loading = state.isLoading)
                } else {
                    SecondaryButton(
                        if (state.isLoading) "Deleting…" else "Delete this record",
                        { showConfirmDialog = true },
                        icon = Icons.Filled.DeleteOutline,
                        enabled = !state.isLoading,
                        contentColor = StatusFull
                    )
                }
            }
        }
    }
}
