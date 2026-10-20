package com.example.smartpark.ui.screens.history

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.ui.viewmodel.SessionViewModel
import com.example.smartpark.util.DateUtils

private val PurplePrimary = Color(0xFF673AB7)
private val PurpleContainer = Color(0xFFEDE7F6)
private val DarkBg = Color(0xFFF5F5F7)

/** Full details for a single history entry, with the option to delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDetailScreen(
    session: ParkingSession,
    viewModel: SessionViewModel,
    onBack: () -> Unit,
    onDeleted: () -> Unit,
    onPayNow: () -> Unit = {}
) {
    var showConfirmDialog by rememberSaveable { mutableStateOf(false) }
    var showSuccessDialog by rememberSaveable { mutableStateOf(false) }
    val isUnpaid = session.status == "active"

    val state by viewModel.state.collectAsState()
    val lot = state.lotsById[session.parkingLotId]
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        val message = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Delete history") },
            text = { Text("Are you sure you want to delete this history?") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDialog = false
                    viewModel.deleteSelectedHistorySession { success ->
                        if (success) showSuccessDialog = true
                    }
                }) {
                    Text("Delete", color = Color(0xFFC62828))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Delete successfully") },
            confirmButton = {
                TextButton(onClick = {
                    showSuccessDialog = false
                    onDeleted()
                }) {
                    Text("OK")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Session Details", fontWeight = FontWeight.Bold) },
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ElevatedCard(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(20.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = PurpleContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            lot?.name ?: "Parking lot",
                            color = PurplePrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Zone ${lot?.zone ?: "-"} · Bay ${session.lotNumber}",
                        color = Color.Gray,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Started: ${DateUtils.formatHistoryTimestamp(session.startTime)}",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "End Time: ${session.endTime?.let { DateUtils.formatHistoryTimestamp(it) } ?: "-"}",
                        fontSize = 14.sp,
                        color = Color.DarkGray
                    )

                    Spacer(Modifier.height(20.dp))
                    Text("Time Parked", fontSize = 13.sp, color = Color.Gray)
                    Spacer(Modifier.height(4.dp))
                    val parkedMinutes = session.durationMinutes?.toLong()
                        ?: session.endTime?.let { DateUtils.minutesBetween(session.startTime, it) }
                    Text(
                        parkedMinutes?.let { DateUtils.minutesToHoursMinutes(it) } ?: "-",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PurplePrimary
                    )

                    Spacer(Modifier.height(20.dp))
                    Text("Fee paid", fontSize = 13.sp, color = Color.Gray)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "RM%.2f".format(session.fee ?: 0.0),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = PurplePrimary
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            if (isUnpaid) {
                Button(
                    onClick = onPayNow,
                    colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Pay Now")
                }
            } else {
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = !state.isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (state.isLoading) "Deleting…" else "Delete this history")
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Back")
            }
        }
    }
}
