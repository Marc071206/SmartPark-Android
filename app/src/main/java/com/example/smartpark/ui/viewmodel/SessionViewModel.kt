package com.example.smartpark.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.Reservation
import com.example.smartpark.data.model.User
import com.example.smartpark.data.model.UserPaymentProfile
import com.example.smartpark.data.repository.FeeBreakdown
import com.example.smartpark.data.repository.SessionRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SessionUiState(
    val isLoading: Boolean = false,
    val session: ParkingSession? = null,
    val historySessions: List<ParkingSession> = emptyList(),
    val selectedHistorySession: ParkingSession? = null,
    val lotsById: Map<String, ParkingLot> = emptyMap(),
    val zone: String = "",
    val currentFee: FeeBreakdown? = null,
    val elapsedMinutes: Long = 0,
    val receipt: ParkingSession? = null,
    val error: String? = null,
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val savedProfiles: Map<String, UserPaymentProfile> = emptyMap(),
    val selectedMethodId: String? = null,
    val detailDraft: PaymentDetailDraft = PaymentDetailDraft(),
    val rememberDetail: Boolean = true,
    val showValidationErrors: Boolean = false,
    val showPaymentDialog: Boolean = false
) {
    val selectedMethod: PaymentMethod?
        get() = paymentMethods.find { it.id == selectedMethodId }
}

class SessionViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = SessionRepository()

    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state

    private var user: User? = null
    private var tickerJob: kotlinx.coroutines.Job? = null

    // --- History Detail Controllers ---
    fun selectHistorySession(session: ParkingSession) {
        _state.value = _state.value.copy(selectedHistorySession = session)
    }

    fun clearSelectedHistorySession() {
        _state.value = _state.value.copy(selectedHistorySession = null)
    }

    fun deleteSelectedHistorySession(onResult: (Boolean) -> Unit) {
        val session = _state.value.selectedHistorySession
        val id = session?.id
        if (session == null || id == null) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            repo.deleteSession(id)
                .onSuccess {
                    // Deliberately leave selectedHistorySession set here: the detail
                    // screen is still showing (with a success dialog on top), and
                    // nulling it out now would make that screen's data disappear
                    // out from under it before the user has dismissed the dialog.
                    // The caller clears it via clearSelectedHistorySession() once
                    // it navigates away.
                    val updatedHistory = _state.value.historySessions.filter { it.id != id }
                    _state.value = _state.value.copy(isLoading = false, historySessions = updatedHistory)
                    onResult(true)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isLoading = false, error = e.message ?: "Couldn't delete history")
                    onResult(false)
                }
        }
    }

    // --- Dialog Visibility Controller ---
    fun setPaymentDialogVisible(isVisible: Boolean) {
        _state.value = _state.value.copy(showPaymentDialog = isVisible)
    }

    fun loadHistory(user: User) {
        this.user = user
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            runCatching { repo.getHistory(user.id ?: "") }
                .onSuccess { list ->
                    _state.value = _state.value.copy(isLoading = false, historySessions = list)
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(isLoading = false, error = e.message)
                }
        }
    }

    fun startSession(user: User, lotId: String, lotNumber: String, zone: String, reservation: Reservation? = null) {
        this.user = user
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null, zone = zone, receipt = null)
            repo.startSession(user.id ?: "", lotId, lotNumber, reservation)
                .onSuccess { s ->
                    _state.value = _state.value.copy(isLoading = false, session = s)
                    startTicking()
                    loadPaymentMethods()
                }
                .onFailure { e -> _state.value = _state.value.copy(isLoading = false, error = e.message) }
        }
    }

    fun resumeSession(user: User, session: ParkingSession, zone: String) {
        this.user = user
        _state.value = _state.value.copy(session = session, zone = zone, receipt = null)
        startTicking()
        loadPaymentMethods()
    }

    private fun loadPaymentMethods() {
        val u = user ?: return
        viewModelScope.launch {
            val saved = repo.getSavedProfiles(u.id ?: "")

            // Fetch real payment methods dynamically from Supabase via repository
            val methods = runCatching { repo.getPaymentMethods() }.getOrElse { emptyList() }
            val defaultMethod = methods.firstOrNull()

            // Pre-fill draft if a saved profile already exists for the default method
            val defaultProfile = saved[defaultMethod?.id]
            val initialDraft = if (defaultProfile != null) {
                PaymentDetailDraft(
                    accountName = defaultProfile.accountName ?: "",
                    // Re-sanitize on load, not just on each keystroke — otherwise a value saved
                    // before this validation existed could show up with stray symbols intact.
                    accountNumber = sanitizeAccountNumberInput(defaultMethod?.type ?: "other", defaultProfile.accountNumber ?: ""),
                    extraDetail = defaultProfile.extraDetail ?: ""
                )
            } else {
                PaymentDetailDraft()
            }

            _state.value = _state.value.copy(
                paymentMethods = methods,
                savedProfiles = saved,
                selectedMethodId = defaultMethod?.id,
                detailDraft = initialDraft
            )
        }
    }

    fun selectPaymentMethod(methodId: String) {
        val currentState = _state.value
        val savedProfile = currentState.savedProfiles[methodId]
        val methodType = currentState.paymentMethods.find { it.id == methodId }?.type ?: "other"

        // If there's a saved profile for this method, auto-fill it!
        val newDraft = if (savedProfile != null) {
            PaymentDetailDraft(
                accountName = savedProfile.accountName ?: "",
                accountNumber = sanitizeAccountNumberInput(methodType, savedProfile.accountNumber ?: ""),
                extraDetail = savedProfile.extraDetail ?: ""
            )
        } else {
            PaymentDetailDraft()
        }

        _state.value = currentState.copy(
            selectedMethodId = methodId,
            detailDraft = newDraft,
            showValidationErrors = false
        )
    }

    fun updateDetailDraft(update: PaymentDetailDraft.() -> PaymentDetailDraft) {
        val current = _state.value.detailDraft
        _state.value = _state.value.copy(detailDraft = current.update(), showValidationErrors = false)
    }

    fun setRememberDetail(remember: Boolean) {
        _state.value = _state.value.copy(rememberDetail = remember)
    }

    fun payNow(user: User, session: ParkingSession, onReady: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            runCatching { repo.getZoneForLot(session.parkingLotId) }
                .onSuccess { zone ->
                    _state.value = _state.value.copy(isLoading = false)
                    resumeSession(user, session, zone ?: "")
                    onReady()
                }
                .onFailure { e -> _state.value = _state.value.copy(isLoading = false, error = e.message) }
        }
    }

    private fun startTicking() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val session = _state.value.session ?: break
                val u = user ?: break
                try {
                    val breakdown = repo.getCurrentFeeEstimate(session, u, _state.value.zone)
                    _state.value = _state.value.copy(
                        currentFee = breakdown,
                        elapsedMinutes = (breakdown.durationHours * 60).toLong()
                    )
                } catch (e: Exception) {
                    _state.value = _state.value.copy(error = "Fee update failed: ${e.message}")
                }
                delay(15_000L)
            }
        }
    }

    fun checkout(onSuccess: () -> Unit) {
        val session = _state.value.session ?: return
        val u = user ?: return
        val currentState = _state.value
        // Ignore repeated taps while a checkout is already running, so the
        // user can't be charged / checked out twice.
        if (currentState.isLoading) return
        val selectedMethod = currentState.selectedMethod ?: return

        val errors = validatePaymentDetail(selectedMethod.type, currentState.detailDraft)
        if (errors.nameError != null || errors.numberError != null || errors.extraError != null) {
            _state.value = _state.value.copy(showValidationErrors = true)
            return
        }

        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            tickerJob?.cancel()

            // Save or update payment profile if checked. Failing to remember
            // the detail must not block the payment itself.
            if (currentState.rememberDetail && selectedMethod.id != null) {
                runCatching { repo.savePaymentProfile(u.id ?: "", selectedMethod.id, currentState.detailDraft) }
            }

            repo.checkout(session, u, _state.value.zone)
                .onSuccess { finished ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        session = null,
                        receipt = finished,
                        showPaymentDialog = false
                    )
                    onSuccess()
                }
                .onFailure { e ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        error = e.message ?: "Checkout failed. Please try again."
                    )
                    // Keep the live fee running since the session is still open.
                    startTicking()
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }
}