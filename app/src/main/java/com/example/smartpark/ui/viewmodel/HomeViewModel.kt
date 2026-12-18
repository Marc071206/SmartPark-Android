package com.example.smartpark.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import com.example.smartpark.data.repository.AiRecommendationRepository
import com.example.smartpark.data.repository.ParkingRepository
import com.example.smartpark.util.DistanceUtils
import com.example.smartpark.util.LocationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class SortFilter { AI_RECOMMENDED, ZONE, DISTANCE, AVAILABILITY }

data class HomeUiState(
    val isLoading: Boolean = true,
    val userLat: Double? = null,
    val userLng: Double? = null,
    val lots: List<ParkingLotWithDistance> = emptyList(),
    val zoneFilter: String? = null, // null = all zones
    val sortFilter: SortFilter = SortFilter.AI_RECOMMENDED,
    val plannedHours: Double = 2.0,
    val error: String? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val parkingRepo = ParkingRepository()
    private val aiRepo = AiRecommendationRepository()
    private val locationHelper = LocationHelper(application)

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    private var currentUser: User? = null
    private var rawLots: List<com.example.smartpark.data.model.ParkingLot> = emptyList()

    // The full, unfiltered set of lots (with distance) for the current data load.
    // [applyFiltersAndSort] always filters/sorts from THIS, never from
    // `_state.value.lots` — filtering from the previous result would compound:
    // e.g. picking Zone A then Zone B used to filter B against a list that had
    // already been narrowed to A-only, leaving nothing and no way back to "All
    // zones" either, which is what made rapid filter taps appear to freeze on a
    // blank list.
    private var allLots: List<ParkingLotWithDistance> = emptyList()

    // Which lot the user tapped into, so the Detail/Reservation screens can
    // read it from this ViewModel (which survives rotation) instead of a
    // plain `remember` at the navigation-graph level (which does not —
    // that was why rotating on the Detail screen went blank).
    private val _selectedLot = MutableStateFlow<ParkingLotWithDistance?>(null)
    val selectedLot: StateFlow<ParkingLotWithDistance?> = _selectedLot

    fun selectLot(lot: ParkingLotWithDistance) {
        _selectedLot.value = lot
    }

    fun init(user: User) {
        // HomeScreen's LaunchedEffect(user) is recreated after a configuration
        // change such as screen rotation. Do NOT reload the parking data in
        // that case: the ViewModel already survives rotation and already owns
        // the current filters, sort option, planned duration and loaded list.
        // Reloading here made the screen look like it refreshed and could make
        // the user tap a filter again after rotating.
        val isNewUser = currentUser == null || currentUser != user
        currentUser = user

        if (isNewUser || allLots.isEmpty()) {
            refresh(showLoadingSpinner = allLots.isEmpty())
        }
    }

    fun refresh(showLoadingSpinner: Boolean = true) {
        viewModelScope.launch {
            if (showLoadingSpinner) {
                _state.value = _state.value.copy(isLoading = true, error = null)
            }
            try {
                coroutineScope {
                    val lotsDeferred = async { parkingRepo.getAllLots() }
                    val locationDeferred = async {
                        withTimeoutOrNull(3000) { locationHelper.getLastKnownLocation() }
                    }

                    rawLots = lotsDeferred.await()
                    val location = locationDeferred.await()

                    allLots = rawLots.map { lot ->
                        val dist = if (location != null) {
                            DistanceUtils.haversineKm(location.first, location.second, lot.latitude, lot.longitude)
                        } else 0.0
                        ParkingLotWithDistance(lot, dist)
                    }
                    _state.value = _state.value.copy(
                        isLoading = false,
                        userLat = location?.first,
                        userLng = location?.second
                    )
                    applyFiltersAndSort()

                    if (location == null) {
                        launch {
                            val fresh = withTimeoutOrNull(8000) { locationHelper.getCurrentLocation() }
                            if (fresh != null) {
                                allLots = rawLots.map { lot ->
                                    ParkingLotWithDistance(
                                        lot,
                                        DistanceUtils.haversineKm(fresh.first, fresh.second, lot.latitude, lot.longitude)
                                    )
                                }
                                _state.value = _state.value.copy(
                                    userLat = fresh.first,
                                    userLng = fresh.second
                                )
                                applyFiltersAndSort()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun setZoneFilter(zone: String?) {
        _state.value = _state.value.copy(zoneFilter = zone)
        applyFiltersAndSort()
    }

    fun setSortFilter(sort: SortFilter) {
        _state.value = _state.value.copy(sortFilter = sort)
        applyFiltersAndSort()
    }

    fun setPlannedHours(hours: Double) {
        _state.value = _state.value.copy(plannedHours = hours)
        applyFiltersAndSort()
    }

    // Synchronous read-modify-write on `_state` aside, the actual sort step
    // for AI_RECOMMENDED does real network calls (tariff/pass lookups), so
    // this has to stay a coroutine — it can't be made a plain function. The
    // bug wasn't that it launched a coroutine; it was that EVERY rapid tap
    // launched its OWN coroutine that ran to completion independently. Two
    // taps in a row could finish out of order (second tap's result arrives
    // first, then gets clobbered by the first tap's slower result), and each
    // one filtered from `_state.value.lots` — which was already the previous
    // tap's filtered-down output — so filters compounded instead of replacing
    // each other, eventually filtering everything away. Now: always filter
    // from the untouched [allLots], and cancel any still-running previous
    // call before starting a new one, so only the latest tap's filters are
    // ever in flight and only the latest tap's result is ever written.
    private var filterJob: Job? = null

    private fun applyFiltersAndSort() {
        val user = currentUser ?: return
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            var list = allLots
            _state.value.zoneFilter?.let { zone -> list = list.filter { it.lot.zone == zone } }

            val hours = _state.value.plannedHours
            list = when (_state.value.sortFilter) {
                SortFilter.AI_RECOMMENDED -> aiRepo.quickRank(list, user, hours)
                SortFilter.ZONE -> list.sortedBy { it.lot.zone }
                SortFilter.DISTANCE -> list.sortedBy { it.distanceKm }
                SortFilter.AVAILABILITY -> list.sortedByDescending { it.lot.availableSlots }
            }
            _state.value = _state.value.copy(lots = list)

            // Show the instant formula ranking first, then swap in the AI
            // ranking once it arrives (a few seconds). If this job is
            // cancelled by a newer filter tap, the stale AI result is dropped.
            if (_state.value.sortFilter == SortFilter.AI_RECOMMENDED) {
                aiRepo.aiRank(list, user, hours)?.let { aiList ->
                    _state.value = _state.value.copy(lots = aiList)
                }
            }
        }
    }
}
