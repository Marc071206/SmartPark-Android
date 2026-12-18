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
            _state.value = _state.value.copy(isLoading = true, message = null)
            try {
                val entry = repo.joinQueue(userId, lot.id ?: "")
                _state.value = _state.value.copy(
                    isLoading = false,
                    queueEntry = entry,
                    queuePosition = entry.position,
                    slotReadyToClaim = false,
                    message = "You're #${entry.position} in the waiting queue for ${lot.name}."
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, message = e.message ?: "Couldn't join the queue.")
            }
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
            // A failed background poll (e.g. a brief network drop) must not
            // crash the app; the next poll simply tries again.
            runCatching { pollQueue(userId, lotId) }
        }
    }

    private suspend fun pollQueue(userId: String, lotId: String) {
        run {
            val activeRes = repo.getActiveReservation(userId)
            if (activeRes != null && activeRes.parkingLotId == lotId) {
                _state.value = _state.value.copy(
                    slotReadyToClaim = true, // Triggers the visual pop-up card!
                    message = "A slot opened up! You can reserve right now."
                )
                return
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
            _state.value = _state.value.copy(isLoading = true)
            try {
                repo.cancelReservation(r)
                _state.value = _state.value.copy(isLoading = false, reservation = null, message = "Reservation cancelled.")
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, message = e.message ?: "Couldn't cancel the reservation.")
            }
        }
    }

    /** Called when the 20-minute hold runs out while the screen is open. */
    fun onReservationExpired() {
        if (_state.value.reservation == null) return
        _state.value = _state.value.copy(
            reservation = null,
            message = "Your reservation expired and the slot was released."
        )
    }

    fun checkActiveReservation(userId: String) {
        viewModelScope.launch {
            runCatching { repo.getActiveReservation(userId) }
                .onSuccess { _state.value = _state.value.copy(reservation = it) }
        }
    }
}