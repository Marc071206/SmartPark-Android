package com.example.smartpark.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.User
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.util.DateUtils

private val PurplePrimary = Color(0xFF673AB7)
private val PurpleContainer = Color(0xFFEDE7F6)
private val TealAccent = Color(0xFF009688)
private val TealBg = Color(0xFFE0F2F1)
private val DarkBg = Color(0xFFF5F5F7)

@OptIn(ExperimentalMaterial3Api::class)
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
    val sessionsList = state.historySessions

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Parking History", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PurplePrimary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .background(DarkBg)
        ) {
            // Summary Banner Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Sessions Stat Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = PurpleContainer),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.DirectionsCar, null, tint = PurplePrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Total sessions", fontSize = 12.sp, color = PurplePrimary, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("${sessionsList.size}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PurplePrimary)
                    }
                }

                // Total Spent Stat Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = TealBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Payments, null, tint = TealAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Total spent", fontSize = 12.sp, color = TealAccent, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(4.dp))
                        val totalSpent = sessionsList.sumOf { it.fee ?: 0.0 }
                        Text("RM%.2f".format(totalSpent), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TealAccent)
                    }
                }
            }

            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PurplePrimary)
                }
            } else if (sessionsList.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No parking history found.", color = Color.Gray)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sessionsList) { session ->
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
}

@Composable
private fun HistoryItemCard(session: ParkingSession, lot: ParkingLot?, onPayNow: () -> Unit, onClick: () -> Unit) {
    val isUnpaid = session.status == "active"

    ElevatedCard(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Parking name + zone
                Column(Modifier.weight(1f)) {
                    Text(
                        lot?.name ?: "Parking lot",
                        color = Color(0xFF1565C0),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Surface(
                        color = Color(0xFFE3F2FD),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            "Zone ${lot?.zone ?: "-"} · Bay ${session.lotNumber ?: session.id ?: "N/A"}",
                            color = Color(0xFF1565C0),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                if (isUnpaid) {
                    Surface(
                        color = Color(0xFFFFEBEE),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "Unpaid",
                            color = Color(0xFFC62828),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    // Fee Tag
                    Text(
                        "RM%.2f".format(session.fee ?: 0.0),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = PurplePrimary
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Start: ${session.startTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "-"}",
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, tint = Color.Gray, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "End: ${session.endTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "-"}",
                    fontSize = 12.sp,
                    color = Color.DarkGray
                )
            }

            if (isUnpaid) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onPayNow,
                    colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Payments, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pay")
                }
            }
        }
    }
}