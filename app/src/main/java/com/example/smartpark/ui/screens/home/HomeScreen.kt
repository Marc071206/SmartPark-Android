package com.example.smartpark.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.theme.*
import com.example.smartpark.ui.viewmodel.HomeViewModel
import com.example.smartpark.ui.viewmodel.SortFilter

@Composable
fun HomeScreen(
    user: User,
    viewModel: HomeViewModel,
    onLotSelected: (ParkingLotWithDistance) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenTariffs: () -> Unit,
    onLogout: () -> Unit
) {
    LaunchedEffect(user) { viewModel.init(user) }
    val state by viewModel.state.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(AppBackground)
    ) {
        HomeHeader(
            name = user.fullName ?: user.username,
            lotCount = if (state.isLoading) null else state.lots.size,
            onLogout = onLogout
        )

        when {
            state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BrandPrimary)
            }

            state.error != null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.CloudOff, null, tint = TextMuted, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Couldn't load parking lots", style = MaterialTheme.typography.titleMedium)
                    Text(state.error ?: "", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.refresh() }) { Text("Try again") }
                }
            }

            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FilterBar(
                        zoneFilter = state.zoneFilter,
                        sortFilter = state.sortFilter,
                        plannedHours = state.plannedHours,
                        onZoneChange = viewModel::setZoneFilter,
                        onSortChange = viewModel::setSortFilter,
                        onHoursChange = viewModel::setPlannedHours
                    )
                }
                items(state.lots) { item ->
                    ParkingLotCard(
                        item = item,
                        isTopPick = state.sortFilter == SortFilter.AI_RECOMMENDED && item == state.lots.firstOrNull()
                    ) {
                        onLotSelected(item)
                    }
                }
            }
        }
    }
}

/** Blue gradient header with a greeting; draws behind the status bar. */
@Composable
private fun HomeHeader(name: String, lotCount: Int?, onLogout: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(BrandPrimary, BrandPrimaryDark)))
            .statusBarsPadding()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Hi, $name",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Find a parking spot",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineSmall
                )
                if (lotCount != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocalParking,
                            null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "$lotCount parking lots",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            IconButton(onClick = onLogout) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterBar(
    zoneFilter: String?,
    sortFilter: SortFilter,
    plannedHours: Double,
    onZoneChange: (String?) -> Unit,
    onSortChange: (SortFilter) -> Unit,
    onHoursChange: (Double) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            SectionLabel("Zone")
            // Chips wrap automatically on narrower phones instead of being squeezed.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppFilterChip("All", zoneFilter == null) { onZoneChange(null) }
                listOf("A", "B", "C").forEach { z ->
                    AppFilterChip("Zone $z", zoneFilter == z) { onZoneChange(z) }
                }
            }

            Spacer(Modifier.height(12.dp))
            SectionLabel("Sort by")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppFilterChip(
                    "AI recommended",
                    sortFilter == SortFilter.AI_RECOMMENDED,
                    icon = Icons.Filled.AutoAwesome,
                    selectedColor = AiAccent
                ) { onSortChange(SortFilter.AI_RECOMMENDED) }
                AppFilterChip("Nearest", sortFilter == SortFilter.DISTANCE, icon = Icons.Filled.NearMe) {
                    onSortChange(SortFilter.DISTANCE)
                }
                AppFilterChip("Most slots", sortFilter == SortFilter.AVAILABILITY, icon = Icons.Filled.DirectionsCar) {
                    onSortChange(SortFilter.AVAILABILITY)
                }
                AppFilterChip("By zone", sortFilter == SortFilter.ZONE, icon = Icons.Filled.Map) {
                    onSortChange(SortFilter.ZONE)
                }
            }

            Spacer(Modifier.height(12.dp))
            // Keep the label and slider on separate lines so large font/display scaling cannot crush the slider.
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Planned duration", Modifier.weight(1f))
                Text(
                    "${plannedHours.toInt()} h",
                    style = MaterialTheme.typography.titleSmall,
                    color = BrandPrimary
                )
            }
            Slider(
                value = plannedHours.toFloat(),
                onValueChange = { onHoursChange(it.toDouble()) },
                valueRange = 1f..12f,
                steps = 10,
                colors = SliderDefaults.colors(
                    thumbColor = BrandPrimary,
                    activeTrackColor = BrandPrimary,
                    inactiveTrackColor = BrandPrimaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TextMuted,
        letterSpacing = 1.sp,
        modifier = modifier.padding(bottom = 6.dp)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppFilterChip(
    label: String,
    selected: Boolean,
    icon: ImageVector? = null,
    selectedColor: Color = BrandPrimary,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = icon?.let { { Icon(it, null, Modifier.size(16.dp)) } },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = selectedColor,
            selectedLabelColor = Color.White,
            selectedLeadingIconColor = Color.White,
            iconColor = TextMuted
        )
    )
}

/** Text color and background for each zone badge. */
private fun zoneColors(zone: String): Pair<Color, Color> = when (zone) {
    "A" -> Color(0xFF1D4ED8) to Color(0xFFDBEAFE)
    "B" -> Color(0xFFC2410C) to Color(0xFFFFEDD5)
    else -> Color(0xFF7E22CE) to Color(0xFFF3E8FF)
}

@Composable
private fun ParkingLotCard(item: ParkingLotWithDistance, isTopPick: Boolean, onClick: () -> Unit) {
    val lot = item.lot
    val (zoneTxt, zoneBg) = zoneColors(lot.zone)

    // Availability: green = plenty, orange = filling up (< 15% free), red = full.
    val ratio = if (lot.totalSlots > 0) lot.availableSlots.toFloat() / lot.totalSlots else 0f
    val (statusColor, statusBg, statusText) = when {
        lot.availableSlots <= 0 -> Triple(StatusFull, StatusFullBg, "Full")
        ratio < 0.15f -> Triple(StatusLimited, StatusLimitedBg, "Filling up")
        else -> Triple(StatusAvailable, StatusAvailableBg, "Available")
    }

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isTopPick) 4.dp else 1.dp),
        border = if (isTopPick) BorderStroke(1.5.dp, AiAccent) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            if (isTopPick) {
                Surface(color = AiAccentContainer, shape = CircleShape) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = AiAccent, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI top pick", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AiAccent)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Zone badge
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(zoneBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lot.zone, color = zoneTxt, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        lot.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Place, null, tint = TextMuted, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(2.dp))
                        Text(
                            "${"%.1f".format(item.distanceKm)} km · Zone ${lot.zone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                item.estimatedFeeForPlan?.let {
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            "RM%.2f".format(it),
                            style = MaterialTheme.typography.titleMedium,
                            color = BrandPrimary
                        )
                        Text("est. fee", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            // One-line explanation from the AI ranking (only when the AI sort produced it).
            item.aiReason?.let { reason ->
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AiAccentContainer)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = AiAccent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(reason, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4C1D95))
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = DividerColor)
            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = statusBg, shape = CircleShape) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "$statusText · ${lot.availableSlots}/${lot.totalSlots}",
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.Schedule, null, tint = TextMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (lot.is24Hours) "Open 24 hours" else "${lot.openingTime} – ${lot.closingTime}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
