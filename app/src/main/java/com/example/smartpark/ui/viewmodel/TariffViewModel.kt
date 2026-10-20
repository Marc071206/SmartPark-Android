package com.example.smartpark.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.MonthlyPass
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.data.model.User
import com.example.smartpark.data.model.UserPaymentProfile
import com.example.smartpark.data.model.ZoneTariff
import com.example.smartpark.data.repository.PaymentRepository
import com.example.smartpark.data.repository.TariffRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

/**
 * Draft values for whatever payment detail form is currently open (entering
 * a new detail, or editing an already-saved one) — plain text the user is
 * typing, not yet validated. Lives in the ViewModel for the same reason as
 * ParkingLotDraft in AdminParkingViewModel: it survives rotation because a
 * ViewModel never goes through onSaveInstanceState at all.
 */
data class PaymentDetailDraft(
    val accountName: String = "",
    val accountNumber: String = "",
    val extraDetail: String = ""
)

/**
 * FPX participating banks — the "Bank name" field for a bank-type payment
 * method must be one of these (a dropdown), not free text, since it needs
 * to match a real FPX bank.
 */
val FPX_BANKS = listOf(
    "Affin Bank",
    "Alliance Bank",
    "AmBank",
    "Bank Islam",
    "Bank Muamalat",
    "Bank Rakyat",
    "Bank Simpanan Nasional (BSN)",
    "CIMB Bank",
    "Hong Leong Bank",
    "HSBC Bank",
    "Kuwait Finance House",
    "Maybank",
    "OCBC Bank",
    "Public Bank",
    "RHB Bank",
    "Standard Chartered",
    "UOB Bank"
)

/**
 * Cleans up whatever the user just typed into the "account number" field so the
 * field can never *hold* invalid characters in the first place, rather than only
 * flagging them after the fact via [validatePaymentDetail]. Each payment type's
 * cap matches the digit-count range that type is validated against below.
 */
fun sanitizeAccountNumberInput(type: String, raw: String): String {
    val digitsOnly = raw.filter { it.isDigit() }
    return when (type) {
        "card" -> digitsOnly.take(19)
        "bank" -> digitsOnly.take(19)
        "ewallet" -> digitsOnly.take(11)
        "qr" -> digitsOnly.take(20)
        // "other" methods can have non-numeric reference numbers, so leave as-is.
        else -> raw
    }
}

/** Field-level validation result for whatever payment method is currently selected. */
data class PaymentDetailErrors(
    val nameError: String? = null,
    val numberError: String? = null,
    val extraError: String? = null
) {
    val isValid: Boolean get() = nameError == null && numberError == null && extraError == null
}

/**
 * Validates a [PaymentDetailDraft] against rules appropriate to the payment
 * method's [type] (card / bank / ewallet / qr / other) — e.g. a card number
 * must be 13–19 digits and pass a Luhn check, a Malaysian mobile number must
 * match the 01x-xxxxxxxx pattern, and so on. Called both by the ViewModel
 * (to block a purchase/save with bad data) and by the screen (to show
 * inline errors as the user types).
 */
fun validatePaymentDetail(type: String, draft: PaymentDetailDraft): PaymentDetailErrors {
    val name = draft.accountName.trim()
    val number = draft.accountNumber.trim()
    val digits = number.filter { it.isDigit() }
    val extra = draft.extraDetail.trim()

    val nameError = when {
        name.isBlank() -> "Required"
        !name.matches(Regex("^[A-Za-z][A-Za-z .'-]{1,59}$")) -> "Letters only, at least 2 characters"
        else -> null
    }

    val numberError = when (type) {
        "card" -> when {
            number.isBlank() -> "Required"
            digits.length !in 13..19 -> "Enter a valid card number (13–19 digits)"
            !passesLuhnCheck(digits) -> "That card number doesn't look valid"
            else -> null
        }
        "bank" -> when {
            number.isBlank() -> "Required"
            digits.length !in 13..19 -> "Enter a valid bank account number (13–19 digits)"
            else -> null
        }
        "ewallet" -> when {
            number.isBlank() -> "Required"
            !digits.matches(Regex("^01\\d{8,9}$")) -> "Enter a valid Malaysian mobile number, e.g. 012-3456789"
            else -> null
        }
        "qr" -> when {
            number.isBlank() -> "Required"
            digits.length !in 6..20 -> "Enter a valid phone or account number"
            else -> null
        }
        else -> if (number.isBlank()) "Required" else null
    }

    val extraError = when (type) {
        "card" -> when {
            extra.isBlank() -> "Required"
            !extra.matches(Regex("^(0[1-9]|1[0-2])/\\d{2}$")) -> "Use MM/YY format, e.g. 08/28"
            isCardExpiryInPast(extra) -> "This card has already expired"
            else -> null
        }
        "bank" -> when {
            extra.isBlank() -> "Required"
            extra !in FPX_BANKS -> "Please select a bank from the list"
            else -> null
        }
        else -> null // ewallet/qr/other don't show an extra-detail field at all
    }

    return PaymentDetailErrors(nameError, numberError, extraError)
}

/** Standard Luhn checksum, used to catch obviously-mistyped card numbers. */
private fun passesLuhnCheck(digits: String): Boolean {
    var sum = 0
    var doubleNext = false
    for (i in digits.length - 1 downTo 0) {
        var d = digits[i] - '0'
        if (doubleNext) {
            d *= 2
            if (d > 9) d -= 9
        }
        sum += d
        doubleNext = !doubleNext
    }
    return sum % 10 == 0
}

private fun isCardExpiryInPast(mmYY: String): Boolean {
    val parts = mmYY.split("/")
    if (parts.size != 2) return false
    val month = parts[0].toIntOrNull() ?: return false
    val yearTwoDigit = parts[1].toIntOrNull() ?: return false
    val expiry = runCatching { YearMonth.of(2000 + yearTwoDigit, month) }.getOrNull() ?: return false
    return expiry.isBefore(YearMonth.now())
}

data class TariffUiState(
    val tariffs: List<ZoneTariff> = emptyList(),
    val myPasses: List<MonthlyPass> = emptyList(),
    // This user's currently-active pass for each zone, keyed by zone — a zone
    // present here means "already bought, don't let them buy it again".
    val activePasses: Map<String, MonthlyPass> = emptyMap(),
    val holidays: List<PublicHoliday> = emptyList(),
    val isLoadingHolidays: Boolean = false,
    val message: String? = null,

    // Payment method catalog (admin-managed) and this user's remembered
    // details for each one, keyed by payment_method_id.
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val savedProfiles: Map<String, UserPaymentProfile> = emptyMap(),

    // "Purchase pass" flow: the Select Payment Method dialog
    val showPaymentDialog: Boolean = false,
    val purchasingZone: String? = null,
    val purchaseAmount: Double = 150.0,
    val selectedMethodId: String? = null,
    val detailDraft: PaymentDetailDraft = PaymentDetailDraft(),
    val rememberDetail: Boolean = true,
    val isProcessingPurchase: Boolean = false,
    val purchaseError: String? = null,
    // True once the user has tried to Proceed/Save at least once with invalid
    // fields — keeps the form from showing red "Required" errors the moment
    // it opens, but then updates live as they fix things.
    val showValidationErrors: Boolean = false,

    // "Manage saved payment methods" — user-side CRUD of their own saved details
    val showManagePayments: Boolean = false,
    val editingProfileMethodId: String? = null,

    // Public holiday calendar dialog
    val showHolidayCalendar: Boolean = false,
    val calendarMonth: YearMonth = YearMonth.now(),
    // Shown briefly when the user tries to navigate past the allowed 4-year window.
    val calendarBoundaryMessage: String? = null
) {
    val selectedMethod: PaymentMethod?
        get() = selectedMethodId?.let { id -> paymentMethods.find { it.id == id } }

    /** Every holiday's date, parsed once, for the calendar to highlight. */
    val holidayDates: Map<LocalDate, PublicHoliday>
        get() = holidays.mapNotNull { h -> runCatching { LocalDate.parse(h.date) }.getOrNull()?.let { it to h } }.toMap()

    /**
     * The calendar only ever shows a fixed 4-year window — last year through
     * two years from now (e.g. 2025–2028 if today is in 2026) — regardless
     * of what holiday data exists outside it. This is a hard limit: no year
     * chip, and no amount of tapping the month arrows, gets you outside it.
     */
    val calendarYearOptions: List<Int>
        get() {
            val currentYear = LocalDate.now().year
            return ((currentYear - 1)..(currentYear + 2)).toList()
        }
}

/**
 * Module 4 UI: browse zone rates, buy a monthly pass (choosing/remembering a
 * payment method), and browse public holidays on a calendar.
 */
class TariffViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = TariffRepository()
    private val paymentRepo = PaymentRepository()

    private val _state = MutableStateFlow(TariffUiState())
    val state: StateFlow<TariffUiState> = _state

    var currentUser: User? = null

    fun init(user: User? = null) {
        currentUser = user
        loadTariffs()
        loadPaymentMethods()
        loadActivePasses()
    }

    fun loadTariffs() {
        viewModelScope.launch {
            _state.value = _state.value.copy(tariffs = repo.getZoneTariffs())
        }
        loadHolidays()
    }

    fun loadHolidays() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoadingHolidays = true)
            val holidays = repo.getAllPublicHolidays()
            _state.value = _state.value.copy(isLoadingHolidays = false, holidays = holidays)
        }
    }

    fun loadPaymentMethods() {
        viewModelScope.launch {
            val methods = runCatching { paymentRepo.getPaymentMethods() }.getOrDefault(emptyList())
            val profiles = currentUser?.id?.takeIf { it.isNotBlank() }?.let { uid ->
                runCatching { paymentRepo.getUserPaymentProfiles(uid) }.getOrDefault(emptyList())
            } ?: emptyList()
            _state.value = _state.value.copy(
                paymentMethods = methods,
                savedProfiles = profiles.associateBy { it.paymentMethodId }
            )
        }
    }

    fun clearMessage() {
        if (_state.value.message != null) _state.value = _state.value.copy(message = null)
    }

    /** Which zones the user already has a live pass for, so the UI can block re-buying them. */
    fun loadActivePasses() {
        val userId = currentUser?.id?.takeIf { it.isNotBlank() } ?: return
        viewModelScope.launch {
            val passes = runCatching { repo.getActiveMonthlyPasses(userId) }.getOrDefault(emptyList())
            _state.value = _state.value.copy(activePasses = passes.associateBy { it.zone })
        }
    }

    // ==================== Purchase pass: payment method dialog ====================

    /** Called by TariffScreen.kt when the user taps "Purchase pass for Zone X". */
    fun openPurchaseFlow(zone: String, amount: Double = 150.0) {
        if (_state.value.activePasses.containsKey(zone)) {
            _state.value = _state.value.copy(message = "You already have an active pass for Zone $zone.")
            return
        }
        val defaultMethodId = _state.value.savedProfiles.keys.firstOrNull()
            ?: _state.value.paymentMethods.firstOrNull()?.id
        _state.value = _state.value.copy(
            showPaymentDialog = true,
            purchasingZone = zone,
            purchaseAmount = amount,
            selectedMethodId = defaultMethodId,
            detailDraft = defaultMethodId?.let { draftFor(it) } ?: PaymentDetailDraft(),
            rememberDetail = true,
            purchaseError = null,
            showValidationErrors = false
        )
    }

    fun selectPaymentMethod(methodId: String) {
        _state.value = _state.value.copy(
            selectedMethodId = methodId,
            detailDraft = draftFor(methodId),
            purchaseError = null,
            showValidationErrors = false
        )
    }

    /** Pre-fills the form from a previously-saved detail, or blank if this method is new to the user. */
    private fun draftFor(methodId: String): PaymentDetailDraft {
        val saved = _state.value.savedProfiles[methodId] ?: return PaymentDetailDraft()
        val type = _state.value.paymentMethods.find { it.id == methodId }?.type ?: "other"
        return PaymentDetailDraft(
            accountName = saved.accountName.orEmpty(),
            // Re-sanitize on load too, not just on each keystroke — otherwise a value saved
            // before this validation existed (e.g. containing "@" or other symbols) would show
            // up unfiltered the moment the user opens it for editing.
            accountNumber = sanitizeAccountNumberInput(type, saved.accountNumber.orEmpty()),
            extraDetail = saved.extraDetail.orEmpty()
        )
    }

    fun updateDetailDraft(transform: PaymentDetailDraft.() -> PaymentDetailDraft) {
        _state.value = _state.value.copy(detailDraft = transform(_state.value.detailDraft))
    }

    fun setRememberDetail(remember: Boolean) {
        _state.value = _state.value.copy(rememberDetail = remember)
    }

    fun closePaymentDialog() {
        _state.value = _state.value.copy(
            showPaymentDialog = false,
            purchasingZone = null,
            purchaseError = null,
            isProcessingPurchase = false,
            showValidationErrors = false
        )
    }

    /** Called when the user taps "Proceed" in the payment dialog. */
    fun confirmPurchase() {
        val methodId = _state.value.selectedMethodId
        val zone = _state.value.purchasingZone
        val userId = currentUser?.id

        if (methodId == null) {
            _state.value = _state.value.copy(purchaseError = "Please select a payment method.")
            return
        }
        if (zone == null || userId.isNullOrBlank()) {
            _state.value = _state.value.copy(purchaseError = "You must be logged in to purchase a pass.")
            return
        }
        if (_state.value.activePasses.containsKey(zone)) {
            _state.value = _state.value.copy(purchaseError = "You already have an active pass for Zone $zone.")
            return
        }

        val method = _state.value.paymentMethods.find { it.id == methodId }
        val errors = validatePaymentDetail(method?.type ?: "other", _state.value.detailDraft)
        if (!errors.isValid) {
            _state.value = _state.value.copy(
                showValidationErrors = true,
                purchaseError = "Please fix the highlighted fields before proceeding."
            )
            return
        }

        viewModelScope.launch {
            _state.value = _state.value.copy(isProcessingPurchase = true, purchaseError = null)
            try {
                if (_state.value.rememberDetail) {
                    val draft = _state.value.detailDraft
                    val saved = paymentRepo.saveUserPaymentProfile(
                        UserPaymentProfile(
                            id = _state.value.savedProfiles[methodId]?.id,
                            userId = userId,
                            paymentMethodId = methodId,
                            accountName = draft.accountName.trim().ifBlank { null },
                            accountNumber = draft.accountNumber.trim().ifBlank { null },
                            extraDetail = draft.extraDetail.trim().ifBlank { null }
                        )
                    )
                    _state.value = _state.value.copy(savedProfiles = _state.value.savedProfiles + (methodId to saved))
                }

                val pass = repo.purchaseMonthlyPass(userId, zone, _state.value.purchaseAmount)
                val methodName = _state.value.paymentMethods.find { it.id == methodId }?.name ?: "your payment method"
                _state.value = _state.value.copy(
                    isProcessingPurchase = false,
                    showPaymentDialog = false,
                    purchasingZone = null,
                    myPasses = _state.value.myPasses + pass,
                    activePasses = _state.value.activePasses + (zone to pass),
                    message = "Monthly pass for Zone $zone purchased via $methodName — valid until ${pass.expiryDate}."
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isProcessingPurchase = false, purchaseError = e.message ?: "Purchase failed. Please try again.")
            }
        }
    }

    // ==================== Manage saved payment methods (user CRUD) ====================

    fun openManagePayments() {
        _state.value = _state.value.copy(showManagePayments = true)
    }

    fun closeManagePayments() {
        _state.value = _state.value.copy(showManagePayments = false, editingProfileMethodId = null)
    }

    /** Opens an inline edit form for an already-saved detail, prefilled with the saved values. */
    fun startEditingSavedProfile(methodId: String) {
        _state.value = _state.value.copy(
            editingProfileMethodId = methodId,
            detailDraft = draftFor(methodId),
            showValidationErrors = false
        )
    }

    fun cancelEditingSavedProfile() {
        _state.value = _state.value.copy(editingProfileMethodId = null, showValidationErrors = false)
    }

    fun saveEditedProfile(methodId: String) {
        val userId = currentUser?.id ?: return
        val draft = _state.value.detailDraft
        val method = _state.value.paymentMethods.find { it.id == methodId }
        val errors = validatePaymentDetail(method?.type ?: "other", draft)
        if (!errors.isValid) {
            _state.value = _state.value.copy(showValidationErrors = true)
            return
        }
        viewModelScope.launch {
            try {
                val saved = paymentRepo.saveUserPaymentProfile(
                    UserPaymentProfile(
                        id = _state.value.savedProfiles[methodId]?.id,
                        userId = userId,
                        paymentMethodId = methodId,
                        accountName = draft.accountName.trim().ifBlank { null },
                        accountNumber = draft.accountNumber.trim().ifBlank { null },
                        extraDetail = draft.extraDetail.trim().ifBlank { null }
                    )
                )
                _state.value = _state.value.copy(
                    savedProfiles = _state.value.savedProfiles + (methodId to saved),
                    editingProfileMethodId = null,
                    showValidationErrors = false
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = e.message ?: "Couldn't save payment detail")
            }
        }
    }

    fun deleteSavedProfile(methodId: String) {
        val profileId = _state.value.savedProfiles[methodId]?.id ?: return
        viewModelScope.launch {
            try {
                paymentRepo.deleteUserPaymentProfile(profileId)
                _state.value = _state.value.copy(savedProfiles = _state.value.savedProfiles - methodId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(message = e.message ?: "Couldn't remove saved payment detail")
            }
        }
    }

    // ==================== Public holiday calendar ====================

    fun openHolidayCalendar() {
        val today = LocalDate.now()
        val minMonth = YearMonth.of(today.year - 1, 1)
        val maxMonth = YearMonth.of(today.year + 2, 12)
        val nextHoliday = _state.value.holidayDates.keys.filter { !it.isBefore(today) }.minOrNull()
        val proposedMonth = nextHoliday?.let { YearMonth.from(it) } ?: YearMonth.now()
        val clampedMonth = proposedMonth.coerceIn(minMonth, maxMonth)
        _state.value = _state.value.copy(
            showHolidayCalendar = true,
            calendarMonth = clampedMonth,
            calendarBoundaryMessage = null
        )
    }

    fun closeHolidayCalendar() {
        _state.value = _state.value.copy(showHolidayCalendar = false, calendarBoundaryMessage = null)
    }

    fun goToPreviousMonth() {
        val current = _state.value.calendarMonth
        val minMonth = YearMonth.of(LocalDate.now().year - 1, 1)
        if (current <= minMonth) {
            _state.value = _state.value.copy(calendarBoundaryMessage = "That's as far back as this calendar goes.")
            return
        }
        _state.value = _state.value.copy(calendarMonth = current.minusMonths(1), calendarBoundaryMessage = null)
    }

    fun goToNextMonth() {
        val current = _state.value.calendarMonth
        val maxMonth = YearMonth.of(LocalDate.now().year + 2, 12)
        if (current >= maxMonth) {
            _state.value = _state.value.copy(calendarBoundaryMessage = "That's as far ahead as this calendar goes.")
            return
        }
        _state.value = _state.value.copy(calendarMonth = current.plusMonths(1), calendarBoundaryMessage = null)
    }

    fun clearCalendarBoundaryMessage() {
        if (_state.value.calendarBoundaryMessage != null) _state.value = _state.value.copy(calendarBoundaryMessage = null)
    }

    /**
     * Jumps straight to a given year, landing on its first holiday's month
     * if it has one (nicer than always landing on a blank January), so
     * browsing "every year's public holidays" doesn't mean clicking the
     * month arrow 12+ times per year.
     */
    fun jumpToYear(year: Int) {
        val firstHolidayMonthInYear = _state.value.holidayDates.keys
            .filter { it.year == year }
            .minOrNull()
            ?.monthValue
        val targetMonth = firstHolidayMonthInYear ?: _state.value.calendarMonth.monthValue
        _state.value = _state.value.copy(
            calendarMonth = YearMonth.of(year, targetMonth),
            calendarBoundaryMessage = null
        )
    }
}
