package com.example.smartpark.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.Reservation
import com.example.smartpark.data.model.WaitingQueueEntry
import com.example.smartpark.data.repository.ReservationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ReservationUiState(
    val isLoading: Boolean = false,
    val reservation: Reservation? = null,
    val queueEntry: WaitingQueueEntry? = null,
    val queuePosition: Int? = null,
    val message: String? = null,
    val slotReadyToClaim: Boolean = false // Flag to trigger the pop-up box
)

class ReservationViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = ReservationRepository()

    private val _state = MutableStateFlow(ReservationUiState())
    val state: StateFlow<ReservationUiState> = _state

    fun reserve(userId: String, lot: ParkingLot) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, message = null)
            repo.reserveSlot(userId, lot.id ?: "")
                .onSuccess { r ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        reservation = r,
                        slotReadyToClaim = false,
                        message = "Reserved! Arrive within 20 minutes or the slot will be released."
                    )
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isLoading = false, message = e.message)
                }
        }
    }

    fun joinWaitingQueue(userId: String, lot: ParkingLot) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val entry = repo.joinQueue(userId, lot.id ?: "")
            _state.value = _state.value.copy(
                isLoading = false,
                queueEntry = entry,
                queuePosition = entry.position,
                slotReadyToClaim = false,
                message = "You're #${entry.position} in the waiting queue for ${lot.name}."
            )
        }
    }

    fun leaveQueue(userId: String, lotId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            try {
                repo.leaveWaitingQueue(userId, lotId)
                _state.value = _state.value.copy(
                    isLoading = false,
                    queueEntry = null,
                    queuePosition = null,
                    slotReadyToClaim = false,
                    message = "You have left the waiting queue."
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, message = e.message)
            }
        }
    }

    // Checks queue status every 10 seconds and flags if a slot opened up
    fun checkQueueOrReservation(userId: String, lotId: String) {
        viewModelScope.launch {
            val activeRes = repo.getActiveReservation(userId)
            if (activeRes != null && activeRes.parkingLotId == lotId) {
                _state.value = _state.value.copy(
                    slotReadyToClaim = true, // Triggers the visual pop-up card!
                    message = "A slot opened up! You can reserve right now."
                )
                return@launch
            }

            val queueList = repo.getQueueForLot(lotId)
            val myEntry = queueList.find { it.userId == userId && it.status == "waiting" }
            if (myEntry != null) {
                _state.value = _state.value.copy(
                    queueEntry = myEntry,
                    queuePosition = myEntry.position
                )
            } else if (_state.value.queueEntry != null) {
                _state.value = _state.value.copy(queueEntry = null, queuePosition = null)
            }
        }
    }

    fun cancelReservation() {
        val r = _state.value.reservation ?: return
        viewModelScope.launch {
            repo.cancelReservation(r)
            _state.value = _state.value.copy(reservation = null, message = "Reservation cancelled.")
        }
    }

    fun checkActiveReservation(userId: String) {
        viewModelScope.launch {
            val r = repo.getActiveReservation(userId)
            _state.value = _state.value.copy(reservation = r)
        }
    }
}