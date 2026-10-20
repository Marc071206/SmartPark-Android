package com.example.smartpark.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.User
import com.example.smartpark.data.repository.AuthRepository
import com.example.smartpark.data.repository.ParkingRepository
import com.example.smartpark.data.repository.SessionRepository
import com.example.smartpark.util.DateUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Draft values for the currently-open "edit history entry" form, as raw text (parsed/validated in the UI). */
data class SessionEditDraft(
    val lotNumber: String = "",
    val startDate: String = "",
    val startTime: String = "",
    val endDate: String = "",
    val endTime: String = "",
    val fee: String = "",
    val status: String = "active"
)

data class AdminHistoryUiState(
    val isLoading: Boolean = true,
    val users: List<User> = emptyList(),
    val sessions: List<ParkingSession> = emptyList(),
    val lotsById: Map<String, ParkingLot> = emptyMap(),
    val error: String? = null,
    // Which user's history is currently open (null = showing the user list).
    val selectedUserId: String? = null,
    // Which session is currently being edited, and its draft field values.
    val editingSessionId: String? = null,
    val draft: SessionEditDraft = SessionEditDraft(),
    val isSaving: Boolean = false
) {
    val selectedUser: User? get() = selectedUserId?.let { id -> users.find { it.id == id } }
    val sessionsForSelectedUser: List<ParkingSession>
        get() = selectedUserId?.let { id -> sessions.filter { it.userId == id } } ?: emptyList()
    val editingSession: ParkingSession? get() = editingSessionId?.let { id -> sessions.find { it.id == id } }

    /** userId -> session count, used for the "N sessions" subtitle in the user list. */
    val sessionCountByUserId: Map<String, Int> get() = sessions.groupingBy { it.userId }.eachCount()
}

/** Admin-only: browse every user's parking history and edit any entry directly. */
class AdminHistoryViewModel : ViewModel() {
    private val authRepo = AuthRepository()
    private val sessionRepo = SessionRepository()
    private val parkingRepo = ParkingRepository()

    private val _state = MutableStateFlow(AdminHistoryUiState())
    val state: StateFlow<AdminHistoryUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val users = authRepo.getAllUsers()
                val sessions = sessionRepo.getAllHistory()
                _state.value = _state.value.copy(isLoading = false, users = users, sessions = sessions)
                loadLotsFor(sessions)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    /** Fetches (and caches) the parking lots referenced by these sessions, for name/zone display. */
    private fun loadLotsFor(sessions: List<ParkingSession>) {
        val missingIds = sessions.map { it.parkingLotId }.toSet() - _state.value.lotsById.keys
        if (missingIds.isEmpty()) return
        viewModelScope.launch {
            val fetched = missingIds.mapNotNull { id ->
                runCatching { parkingRepo.getLotById(id) }.getOrNull()?.let { id to it }
            }.toMap()
            if (fetched.isNotEmpty()) {
                _state.value = _state.value.copy(lotsById = _state.value.lotsById + fetched)
            }
        }
    }

    fun clearError() {
        if (_state.value.error != null) {
            _state.value = _state.value.copy(error = null)
        }
    }

    // ---------------- Drill-down: users -> a user's history ----------------

    fun selectUser(userId: String) {
        _state.value = _state.value.copy(selectedUserId = userId)
    }

    fun clearSelectedUser() {
        _state.value = _state.value.copy(selectedUserId = null)
    }

    // ---------------- Edit dialog ----------------

    fun openEditForm(sessionId: String) {
        val session = _state.value.sessions.find { it.id == sessionId } ?: return
        val (startDate, startTime) = DateUtils.splitToDateAndTime(session.startTime) ?: ("" to "")
        val (endDate, endTime) = session.endTime?.let { DateUtils.splitToDateAndTime(it) } ?: (null to null)
        _state.value = _state.value.copy(
            editingSessionId = sessionId,
            draft = SessionEditDraft(
                lotNumber = session.lotNumber,
                startDate = startDate,
                startTime = startTime,
                endDate = endDate ?: "",
                endTime = endTime ?: "",
                fee = session.fee?.toString() ?: "",
                status = session.status
            )
        )
    }

    fun closeEditForm() {
        _state.value = _state.value.copy(editingSessionId = null, draft = SessionEditDraft())
    }

    fun updateDraft(transform: (SessionEditDraft) -> SessionEditDraft) {
        _state.value = _state.value.copy(draft = transform(_state.value.draft))
    }

    /** Saves the edit dialog's draft over the session it was opened for. */
    fun saveEdit() {
        val sessionId = _state.value.editingSessionId ?: return
        val draft = _state.value.draft
        val startIso = DateUtils.combineDateAndTime(draft.startDate.trim(), draft.startTime.trim())
        val endIso = if (draft.endDate.isBlank() || draft.endTime.isBlank()) {
            null
        } else {
            DateUtils.combineDateAndTime(draft.endDate.trim(), draft.endTime.trim())
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            sessionRepo.adminUpdateSession(
                sessionId = sessionId,
                lotNumber = draft.lotNumber.trim(),
                startTime = startIso,
                endTime = endIso,
                fee = draft.fee.trim().toDoubleOrNull(),
                status = draft.status
            ).onSuccess { updated ->
                _state.value = _state.value.copy(
                    isSaving = false,
                    sessions = _state.value.sessions.map { if (it.id == updated.id) updated else it },
                    editingSessionId = null,
                    draft = SessionEditDraft()
                )
            }.onFailure { e ->
                _state.value = _state.value.copy(isSaving = false, error = e.message ?: "Couldn't save this history entry")
            }
        }
    }
}
