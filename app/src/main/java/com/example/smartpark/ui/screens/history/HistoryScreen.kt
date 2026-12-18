package com.example.smartpark.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.util.DateUtils

private enum class HistoryFilter(val label: String) { ALL("All"), UNPAID("Unpaid"), PAID("Paid") }

@Composable
fun HistoryScreen(
    user: User,
    viewModel: SessionViewModel,
    onPayNow: (ParkingSession) -> Unit = {},
    onOpenDetail: (ParkingSession) -> Unit = {}
) {
    LaunchedEffect(user) {
        viewModel.loadHistory(user)
    }

    val state by viewModel.state.collectAsState()
    val sessions = state.historySessions
    var filter by rememberSaveable { mutableStateOf(HistoryFilter.ALL) }

    // Only completed (paid) sessions count towards "total spent".
    val paid = remember(sessions) { sessions.filter { it.status != "active" } }
    val unpaidCount = sessions.size - paid.size
    val totalSpent = remember(paid) { paid.sumOf { it.fee ?: 0.0 } }
    val shown = remember(sessions, filter) {
        when (filter) {
            HistoryFilter.ALL -> sessions
            HistoryFilter.UNPAID -> sessions.filter { it.status == "active" }
            HistoryFilter.PAID -> paid
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(title = "Parking history", subtitle = "Your past and active sessions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeaderStat("Sessions", "${sessions.size}", Icons.Filled.DirectionsCar, Modifier.weight(1f))
                HeaderStat("Total spent", formatRm(totalSpent), Icons.Filled.Payments, Modifier.weight(1f))
            }
        }

        when {
            state.isLoading && sessions.isEmpty() -> LoadingState()

            state.error != null && sessions.isEmpty() -> EmptyState(
                icon = Icons.Filled.CloudOff,
                title = "Couldn't load history",
                message = "Check your internet connection and try again.",
                actionLabel = "Try again",
                onAction = { viewModel.loadHistory(user) }
            )

            sessions.isEmpty() -> EmptyState(
                icon = Icons.Filled.History,
                title = "No parking history yet",
                message = "Your parking sessions and receipts will show up here."
            )

            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HistoryFilter.entries.forEach { f ->
                            val label = if (f == HistoryFilter.UNPAID && unpaidCount > 0) "${f.label} ($unpaidCount)" else f.label
                            AppFilterChip(
                                label,
                                filter == f,
                                selectedColor = if (f == HistoryFilter.UNPAID) StatusFull else BrandPrimary
                            ) { filter = f }
                        }
                    }
                }
                if (shown.isEmpty()) {
                    item {
                        Text(
                            "Nothing here.",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 24.dp)
                        )
                    }
                }
                items(shown, key = { it.id ?: it.startTime }) { session ->
                    HistoryItemCard(
                        session,
                        lot = state.lotsById[session.parkingLotId],
                        onPayNow = { onPayNow(session) },
                        onClick = { onOpenDetail(session) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderStat(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Surface(color = Color.White.copy(alpha = 0.15f), shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
            }
            Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun HistoryItemCard(session: ParkingSession, lot: ParkingLot?, onPayNow: () -> Unit, onClick: () -> Unit) {
    val isUnpaid = session.status == "active"
    val duration = session.durationMinutes?.toLong()
        ?: session.endTime?.let { DateUtils.minutesBetween(session.startTime, it) }

    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZoneBadge(lot?.zone ?: "?")
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    lot?.name ?: "Parking lot",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Bay ${session.lotNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Spacer(Modifier.width(8.dp))
            if (isUnpaid) {
                StatusPill("Unpaid", StatusFull, StatusFullBg)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatRm(session.fee ?: 0.0), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    StatusPill("Paid", StatusAvailable, StatusAvailableBg)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = DividerColor)
        Spacer(Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CalendarToday, null, tint = TextMuted, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                DateUtils.formatHistoryTimestamp(session.startTime) +
                    (session.endTime?.let { " → " + DateUtils.formatTime(it) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            if (duration != null) {
                Icon(Icons.Filled.Timer, null, tint = TextMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(DateUtils.minutesToHoursMinutes(duration), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }

        if (isUnpaid) {
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Pay now", onPayNow, icon = Icons.Filled.Payment)
        }
    }
}
