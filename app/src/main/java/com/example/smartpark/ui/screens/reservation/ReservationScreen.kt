package com.example.smartpark.ui.screens.reservation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*
import com.example.smartpark.ui.viewmodel.ReservationViewModel
import com.example.smartpark.util.DateUtils
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime

/**
 * Shown on the Bookings tab when there's no lot chosen and no reservation
 * or queue entry in progress — e.g. opening the tab fresh, or after a
 * reservation is cancelled and there's nothing left to show.
 */
@Composable
fun NoActiveBookingScreen(onFindParking: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(title = "Bookings", subtitle = "Reservations & queue")
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyState(
                icon = Icons.Filled.EventAvailable,
                title = "No bookings yet",
                message = "You don't have a reservation or a spot in a waiting queue right now.",
                actionLabel = "Find parking",
                onAction = onFindParking
            )
        }
    }
}

@Composable
fun ReservationScreen(
    user: User,
    lot: ParkingLot,
    viewModel: ReservationViewModel,
    onDone: () -> Unit,
    onStartParkingFromReservation: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // Poll every 10 seconds while waiting in the queue, so the user sees
    // their position move and gets the "slot available" card.
    LaunchedEffect(state.queueEntry) {
        while (state.queueEntry != null && !state.slotReadyToClaim && state.reservation == null) {
            delay(10_000L)
            viewModel.checkQueueOrReservation(user.id ?: "", lot.id ?: "")
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(title = lot.name, subtitle = "Reservation & queue", onBack = onDone) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill("Zone ${lot.zone}", Color.White, Color.White.copy(alpha = 0.18f))
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    "${lot.availableSlots}/${lot.totalSlots} free",
                    Color.White,
                    Color.White.copy(alpha = 0.18f),
                    icon = Icons.Filled.DirectionsCar
                )
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val reservation = state.reservation
            val queueEntry = state.queueEntry
            when {
                state.isLoading && reservation == null && queueEntry == null ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(48.dp), contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator(color = BrandPrimary) }

                reservation != null -> ReservationCard(
                    expiresAtIso = reservation.expiresAt,
                    loading = state.isLoading,
                    onArrived = onStartParkingFromReservation,
                    onCancel = { viewModel.cancelReservation() },
                    onExpired = { viewModel.onReservationExpired() }
                )

                queueEntry != null -> QueueCard(
                    position = state.queuePosition ?: queueEntry.position,
                    slotReady = state.slotReadyToClaim,
                    loading = state.isLoading,
                    onClaim = { viewModel.reserve(user.id ?: "", lot) },
                    onLeave = {
                        viewModel.leaveQueue(user.id ?: "", lot.id ?: "")
                        onDone()
                    }
                )

                else -> ChooseActionCard(
                    lotHasSlots = lot.availableSlots > 0,
                    message = state.message,
                    loading = state.isLoading,
                    onReserve = { viewModel.reserve(user.id ?: "", lot) },
                    onJoinQueue = { viewModel.joinWaitingQueue(user.id ?: "", lot) }
                )
            }

            HowItWorksCard()
        }
    }
}

@Composable
private fun ReservationCard(
    expiresAtIso: String,
    loading: Boolean,
    onArrived: () -> Unit,
    onCancel: () -> Unit,
    onExpired: () -> Unit
) {
    val expiresAt = remember(expiresAtIso) { DateUtils.parseLocal(expiresAtIso) }

    // Live countdown, ticking once a second.
    var secondsLeft by remember(expiresAtIso) {
        mutableLongStateOf(expiresAt?.let { Duration.between(LocalDateTime.now(), it).seconds } ?: 0L)
    }
    LaunchedEffect(expiresAtIso) {
        if (expiresAt == null) return@LaunchedEffect
        while (true) {
            secondsLeft = Duration.between(LocalDateTime.now(), expiresAt).seconds
            if (secondsLeft <= 0) {
                onExpired()
                break
            }
            delay(1_000L)
        }
    }
    val urgent = secondsLeft in 1..300

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Filled.CheckCircle, StatusAvailable)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Slot reserved", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Arrive before ${DateUtils.formatTime(expiresAtIso)} or the slot is released.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        if (expiresAt != null) {
            Spacer(Modifier.height(16.dp))
            Surface(
                color = if (urgent) StatusLimitedBg else BrandPrimaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Time left to arrive",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (urgent) StatusLimited else BrandPrimaryDark
                    )
                    Text(
                        DateUtils.formatClock(secondsLeft),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (urgent) StatusLimited else BrandPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        PrimaryButton("I've arrived — start parking", onArrived, icon = Icons.Filled.LocalParking, enabled = !loading)
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            "Cancel reservation",
            onCancel,
            icon = Icons.Filled.Close,
            enabled = !loading,
            contentColor = StatusFull
        )
    }
}

@Composable
private fun QueueCard(
    position: Int,
    slotReady: Boolean,
    loading: Boolean,
    onClaim: () -> Unit,
    onLeave: () -> Unit
) {
    AppCard {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(Icons.Filled.HourglassTop, WarningAmber, size = 56.dp)
            Spacer(Modifier.height(12.dp))
            Text("Your position", style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text("#$position", style = MaterialTheme.typography.displaySmall, color = BrandPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "You're in the waiting queue. We'll hold a slot for you as soon as one frees up — this page checks every 10 seconds.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                textAlign = TextAlign.Center
            )
        }

        if (slotReady) {
            Spacer(Modifier.height(16.dp))
            MessageBanner("A slot is available! Claim it now before someone else does.", StatusAvailable, Icons.Filled.NotificationsActive)
            Spacer(Modifier.height(8.dp))
            PrimaryButton(
                "Claim & reserve now",
                onClaim,
                icon = Icons.Filled.EventAvailable,
                loading = loading,
                containerColor = StatusAvailable
            )
        }

        Spacer(Modifier.height(12.dp))
        SecondaryButton("Leave queue", onLeave, icon = Icons.Filled.Close, enabled = !loading, contentColor = StatusFull)
    }
}

@Composable
private fun ChooseActionCard(
    lotHasSlots: Boolean,
    message: String?,
    loading: Boolean,
    onReserve: () -> Unit,
    onJoinQueue: () -> Unit
) {
    AppCard {
        Text("What would you like to do?", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            if (lotHasSlots) "Reserve a slot now, or join the queue if you'd rather wait."
            else "This lot is full. Join the queue and we'll hold the next free slot for you.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        message?.let {
            Spacer(Modifier.height(12.dp))
            MessageBanner(it, BrandPrimary, Icons.Filled.Info)
        }

        Spacer(Modifier.height(16.dp))
        if (lotHasSlots) {
            PrimaryButton("Reserve now · 20-min hold", onReserve, icon = Icons.Filled.EventAvailable, loading = loading)
            Spacer(Modifier.height(8.dp))
            SecondaryButton("Join waiting queue", onJoinQueue, icon = Icons.Filled.HourglassTop, enabled = !loading)
        } else {
            PrimaryButton("Join waiting queue", onJoinQueue, icon = Icons.Filled.HourglassTop, loading = loading)
        }
    }
}

@Composable
private fun HowItWorksCard() {
    AppCard {
        SectionTitle("How it works")
        InfoRow("Reservations hold a slot for", "20 minutes", Icons.Filled.Timer)
        InfoRow("Didn't arrive in time?", "Slot is released", Icons.Filled.EventBusy)
        InfoRow("Lot full?", "Join the queue", Icons.Filled.HourglassTop)
    }
}
