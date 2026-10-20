package com.example.smartpark.ui.viewmodel

import androidx.compose.ui.text.TextRange
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.repository.ParkingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Draft values for the currently-open Add/Edit form, as raw text the user is typing
 * (not yet parsed/validated — that happens in the UI). Lives in the ViewModel rather
 * than as Compose `remember`/`rememberSaveable` state so that a rotation — even a
 * rotation mid-keystroke, or several in a row — can never drop or roll back what the
 * user has typed: a ViewModel survives configuration changes via its ViewModelStore,
 * it never goes through the Activity's onSaveInstanceState/Bundle round-trip at all.
 */
data class ParkingLotDraft(
    val name: String = "",
    val zone: String = "A",
    val latitude: String = "",
    val longitude: String = "",
    val totalSlots: String = "",
    val availableSlots: String = "",
    val is24Hours: Boolean = true,
    val openingTime: String = "00:00",
    val closingTime: String = "23:59"
)

data class AdminParkingUiState(
    val isLoading: Boolean = true,
    val lots: List<ParkingLot> = emptyList(),
    val error: String? = null,
    val isSaving: Boolean = false,
    // Which dialog (if any) is open, which lot it refers to, and its draft field
    // values — all ViewModel-owned for the reason described on ParkingLotDraft above.
    val showForm: Boolean = false,
    val editingLotId: String? = null,
    val draft: ParkingLotDraft = ParkingLotDraft(),
    val zoneExpanded: Boolean = false,
    val focusedField: String? = null,
    val fieldSelections: Map<String, TextRange> = emptyMap(),
    val deletingLotId: String? = null
) {
    /** "Add" mode is showForm == true && editingLotId == null. */
    val editingLot: ParkingLot? get() = editingLotId?.let { id -> lots.find { it.id == id } }
    val deletingLot: ParkingLot? get() = deletingLotId?.let { id -> lots.find { it.id == id } }
}

/** Admin-side CRUD for Module 1 (Smart Parking Discovery) parking lots. */
class AdminParkingViewModel : ViewModel() {
    private val repo = ParkingRepository()

    private val _state = MutableStateFlow(AdminParkingUiState())
    val state: StateFlow<AdminParkingUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                _state.value = _state.value.copy(isLoading = false, lots = repo.getAllLots())
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun clearError() {
        if (_state.value.error != null) {
            _state.value = _state.value.copy(error = null)
        }
    }

    // ---------------- Dialog open/close ----------------

    fun openAddForm() {
        _state.value = _state.value.copy(
            showForm = true,
            editingLotId = null,
            draft = ParkingLotDraft(),
            zoneExpanded = false,
            focusedField = null,
            fieldSelections = emptyMap()
        )
    }

    fun openEditForm(lotId: String) {
        val lot = _state.value.lots.find { it.id == lotId } ?: return
        _state.value = _state.value.copy(
            showForm = true,
            editingLotId = lotId,
            draft = ParkingLotDraft(
                name = lot.name,
                zone = lot.zone,
                latitude = lot.latitude.toString(),
                longitude = lot.longitude.toString(),
                totalSlots = lot.totalSlots.toString(),
                availableSlots = lot.availableSlots.toString(),
                is24Hours = lot.is24Hours,
                openingTime = lot.openingTime,
                closingTime = lot.closingTime
            ),
            fieldSelections = mapOf(
                "name" to TextRange(lot.name.length),
                "latitude" to TextRange(lot.latitude.toString().length),
                "longitude" to TextRange(lot.longitude.toString().length),
                "totalSlots" to TextRange(lot.totalSlots.toString().length),
                "availableSlots" to TextRange(lot.availableSlots.toString().length),
                "openingTime" to TextRange(lot.openingTime.length),
                "closingTime" to TextRange(lot.closingTime.length)
            )
        )
    }

    fun closeForm() {
        _state.value = _state.value.copy(showForm = false, editingLotId = null, zoneExpanded = false, focusedField = null, fieldSelections = emptyMap())
    }

    /** Called on every keystroke/toggle in the form; replaces the draft with [transform]'s result. */
    fun updateDraft(transform: (ParkingLotDraft) -> ParkingLotDraft) {
        _state.value = _state.value.copy(draft = transform(_state.value.draft))
    }

    fun setZoneExpanded(expanded: Boolean) {
        _state.value = _state.value.copy(zoneExpanded = expanded)
    }

    fun setFocusedField(field: String?) {
        _state.value = _state.value.copy(focusedField = field)
    }

    fun setFieldSelection(field: String, selection: TextRange) {
        _state.value = _state.value.copy(
            fieldSelections = _state.value.fieldSelections + (field to selection)
        )
    }

    fun requestDelete(lotId: String) {
        _state.value = _state.value.copy(deletingLotId = lotId)
    }

    fun cancelDelete() {
        _state.value = _state.value.copy(deletingLotId = null)
    }

    // ---------------- CRUD ----------------

    fun addLot(lot: ParkingLot) = mutate(afterSuccess = { closeForm() }) { lots ->
        val inserted = repo.insertLot(lot)
        lots + inserted
    }

    fun updateLot(lot: ParkingLot) = mutate(afterSuccess = { closeForm() }) { lots ->
        val updated = repo.updateLot(lot)
        lots.map { if (it.id == updated.id) updated else it }
    }

    fun deleteLot(lot: ParkingLot) {
        val id = lot.id ?: return
        mutate(afterSuccess = { cancelDelete() }) { lots ->
            repo.deleteLot(id)
            lots.filterNot { it.id == id }
        }
    }

    /**
     * Runs a single write against Supabase and patches [AdminParkingUiState.lots] locally
     * with whatever [action] returns, instead of calling refresh()/getAllLots() afterwards.
     * The old code did (write + full table re-fetch) on every save, which is two sequential
     * network round-trips and gets slower as the parking_lots table grows — that's why
     * saving felt slow. Now it's a single round-trip.
     */
    private fun mutate(
        afterSuccess: () -> Unit,
        action: suspend (List<ParkingLot>) -> List<ParkingLot>
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                val newLots = action(_state.value.lots)
                _state.value = _state.value.copy(isSaving = false, lots = newLots)
                afterSuccess()
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message)
            }
        }
    }
}
