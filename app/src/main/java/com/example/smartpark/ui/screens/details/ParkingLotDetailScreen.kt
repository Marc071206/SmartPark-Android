package com.example.smartpark.ui.screens.details

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.smartpark.data.model.ParkingLotWithDistance

private val PurplePrimary = Color(0xFF673AB7)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParkingLotDetailScreen(
    item: ParkingLotWithDistance,
    onBack: () -> Unit,
    onReserve: () -> Unit,
    onJoinQueue: () -> Unit,
    onParkNow: () -> Unit
) {
    val lot = item.lot
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(lot.name, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PurplePrimary)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("Zone ${lot.zone}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("${"%.2f".format(item.distanceKm)} km from you")
            Text("${lot.availableSlots} / ${lot.totalSlots} slots available")
            Text("Opening hours: ${lot.openingTime} – ${lot.closingTime}")
            item.estimatedFeeForPlan?.let { Text("Estimated fee for your planned stay: RM%.2f".format(it)) }

            Spacer(Modifier.height(24.dp))

            if (lot.availableSlots > 0) {
                Button(
                    onClick = onReserve,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
                ) {
                    Text("Reserve ahead (holds slot for 20 min)", color = Color.White)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onParkNow,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PurplePrimary)
                ) {
                    Text("I'm here now — start parking session")
                }
            } else {
                Text("This lot is currently full.", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onJoinQueue,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
                ) {
                    Text("Join waiting queue", color = Color.White)
                }
            }
        }
    }
}