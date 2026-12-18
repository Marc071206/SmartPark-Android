package com.example.smartpark.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.viewmodel.HomeViewModel
import com.example.smartpark.ui.viewmodel.SortFilter

// Custom Vibrant Palette
private val PurplePrimary = Color(0xFF673AB7)
private val TealAccent = Color(0xFF009688)
private val AmberAccent = Color(0xFFFF8F00)
private val GreenAvailable = Color(0xFF2E7D32)
private val GreenAvailableBg = Color(0xFFE8F5E9)
private val RedFull = Color(0xFFC62828)
private val RedFullBg = Color(0xFFFFEBEE)

@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Smart Parking — Hi, ${user.fullName ?: user.username}",
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(
                            Icons.Filled.Logout,
                            contentDescription = "Logout",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PurplePrimary,
                    titleContentColor = Color.White
                )
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(Color(0xFFF5F5F7))
        ) {
            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PurplePrimary)
                }
            } else if (state.error != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Error: ${state.error}", color = RedFull)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp)) {
                    item {
                        FilterBar(
                            zoneFilter = state.zoneFilter,
                            sortFilter = state.sortFilter,
                            plannedHours = state.plannedHours,
                            onZoneChange = viewModel::setZoneFilter,
                            onSortChange = viewModel::setSortFilter,
                            onHoursChange = viewModel::setPlannedHours
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    items(state.lots) { item ->
                        ParkingLotCard(
                            item = item,
                            isTopPick = state.sortFilter == SortFilter.AI_RECOMMENDED && item == state.lots.firstOrNull()
                        ) {
                            onLotSelected(item)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }


}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            // Zone filters wrap automatically on narrower phones instead of being squeezed.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = zoneFilter == null,
                    onClick = { onZoneChange(null) },
                    label = { Text("All zones", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealAccent,
                        selectedLabelColor = Color.White
                    )
                )
                listOf("A", "B", "C").forEach { z ->
                    val zoneColor = when (z) {
                        "A" -> Color(0xFF1E88E5)
                        "B" -> Color(0xFFFB8C00)
                        else -> Color(0xFF8E24AA)
                    }
                    FilterChip(
                        selected = zoneFilter == z,
                        onClick = { onZoneChange(z) },
                        label = { Text("Zone $z", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = zoneColor,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            // Sort filters also wrap automatically according to the available screen width.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = sortFilter == SortFilter.AI_RECOMMENDED,
                    onClick = { onSortChange(SortFilter.AI_RECOMMENDED) },
                    label = { Text("AI recommended", maxLines = 1) },
                    leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PurplePrimary,
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color(0xFFFFD700)
                    )
                )
                FilterChip(
                    selected = sortFilter == SortFilter.DISTANCE,
                    onClick = { onSortChange(SortFilter.DISTANCE) },
                    label = { Text("Nearest", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TealAccent,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = sortFilter == SortFilter.AVAILABILITY,
                    onClick = { onSortChange(SortFilter.AVAILABILITY) },
                    label = { Text("Most slots", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GreenAvailable,
                        selectedLabelColor = Color.White
                    )
                )
                FilterChip(
                    selected = sortFilter == SortFilter.ZONE,
                    onClick = { onSortChange(SortFilter.ZONE) },
                    label = { Text("By zone", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberAccent,
                        selectedLabelColor = Color.White
                    )
                )
            }
            Spacer(Modifier.height(8.dp))

            // Keep the label and slider on separate lines so large font/display scaling cannot crush the slider.
            Text(
                "Planned duration: ${plannedHours.toInt()}h",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = PurplePrimary
            )
            Slider(
                value = plannedHours.toFloat(),
                onValueChange = { onHoursChange(it.toDouble()) },
                valueRange = 1f..12f,
                steps = 10,
                colors = SliderDefaults.colors(
                    thumbColor = PurplePrimary,
                    activeTrackColor = PurplePrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ParkingLotCard(item: ParkingLotWithDistance, isTopPick: Boolean, onClick: () -> Unit) {
    val lot = item.lot
    val hasSlots = lot.availableSlots > 0
    val zoneBg = when (lot.zone) {
        "A" -> Color(0xFFE3F2FD)
        "B" -> Color(0xFFFFF3E0)
        else -> Color(0xFFF3E5F5)
    }
    val zoneTxt = when (lot.zone) {
        "A" -> Color(0xFF1565C0)
        "B" -> Color(0xFFE65100)
        else -> Color(0xFF6A1B9A)
    }

    ElevatedCard(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    lot.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (isTopPick) {
                    Surface(
                        color = Color(0xFFFFF8E1),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFFFF8F00),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "AI top pick",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFF8F00)
                            )
                        }
                    }
                }
            }

            // One-line explanation from the AI ranking (only when the AI sort produced it).
            item.aiReason?.let { reason ->
                Spacer(Modifier.height(4.dp))
                Text(
                    reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF6A1B9A)
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Zone Tag
                Surface(color = zoneBg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        "Zone ${lot.zone}",
                        color = zoneTxt,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Text(
                    "· ${"%.1f".format(item.distanceKm)} km away",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Availability Pill Badge
                Surface(
                    color = if (hasSlots) GreenAvailableBg else RedFullBg,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${lot.availableSlots}/${lot.totalSlots} slots available",
                        color = if (hasSlots) GreenAvailable else RedFull,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                item.estimatedFeeForPlan?.let {
                    Text(
                        "Est. fee: RM%.2f".format(it),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = PurplePrimary
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Open ${lot.openingTime} – ${lot.closingTime}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
    }
}