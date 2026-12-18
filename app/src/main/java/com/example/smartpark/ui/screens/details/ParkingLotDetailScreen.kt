package com.example.smartpark.ui.screens.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.ui.components.*
import com.example.smartpark.ui.theme.*

@Composable
fun ParkingLotDetailScreen(
    item: ParkingLotWithDistance,
    onBack: () -> Unit,
    onReserve: () -> Unit,
    onJoinQueue: () -> Unit,
    onParkNow: () -> Unit
) {
    val lot = item.lot
    val isFull = lot.availableSlots <= 0
    val slotColor = availabilityStatus(lot.availableSlots, lot.totalSlots).first

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        AppHeader(title = lot.name, onBack = onBack) {
            StatusPill("Zone ${lot.zone}", Color.White, Color.White.copy(alpha = 0.18f))
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Key facts as a 2 x 2 grid of tiles
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile(
                    Icons.Filled.Place, "Distance", "${"%.1f".format(item.distanceKm)} km",
                    BrandPrimary, Modifier.weight(1f)
                )
                InfoTile(
                    Icons.Filled.DirectionsCar, "Free slots", "${lot.availableSlots} / ${lot.totalSlots}",
                    slotColor, Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                InfoTile(
                    Icons.Filled.Schedule, "Opening hours",
                    if (lot.is24Hours) "24 hours" else "${lot.openingTime}–${lot.closingTime}",
                    BrandAccent, Modifier.weight(1f)
                )
                InfoTile(
                    Icons.Filled.Payments, "Est. fee",
                    item.estimatedFeeForPlan?.let { formatRm(it) } ?: "—",
                    WarningAmber, Modifier.weight(1f)
                )
            }

            item.aiReason?.let { reason ->
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .background(AiAccentContainer)
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = AiAccent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("Why AI picked this", style = MaterialTheme.typography.labelLarge, color = AiAccent)
                        Text(reason, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4C1D95))
                    }
                }
            }

            if (isFull) {
                Spacer(Modifier.height(12.dp))
                MessageBanner(
                    "This lot is full right now. Join the queue and we'll hold the next free slot for you.",
                    StatusFull,
                    Icons.Filled.Info
                )
            }
        }

        // Actions pinned to the bottom
        Surface(color = CardSurface, shadowElevation = 8.dp) {
            Column(Modifier.padding(16.dp)) {
                if (!isFull) {
                    PrimaryButton("Reserve ahead · held 20 min", onReserve, icon = Icons.Filled.EventAvailable)
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("I'm here now — start parking", onParkNow, icon = Icons.Filled.LocalParking)
                } else {
                    PrimaryButton("Join waiting queue", onJoinQueue, icon = Icons.Filled.HourglassTop)
                }
            }
        }
    }
}

@Composable
private fun InfoTile(icon: ImageVector, label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            IconBadge(icon, tint, size = 36.dp)
            Spacer(Modifier.height(10.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
    }
}
