package com.example.smartpark.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.data.repository.PaymentRepository
import com.example.smartpark.data.repository.TariffRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Draft for the Add/Edit Payment Method form. Lives in the ViewModel for the same rotation-safety reason as ParkingLotDraft. */
data class PaymentMethodDraft(
    val name: String = "",
    val type: String = "ewallet",
    val displayOrder: String = "0",
    val isActive: Boolean = true,
    // Already-uploaded icon (when editing an existing method with no new pick yet).
    val existingIconUrl: String? = null,
    // A freshly picked-but-not-yet-uploaded image; uploaded on Save.
    val pendingIconUri: Uri? = null
)

/** Draft for the Add/Edit Public Holiday form. [date] is kept as "yyyy-MM-dd" text, set via a DatePicker. */
data class HolidayDraft(
    val date: String = "",
    val name: String = ""
)

data class AdminTariffUiState(
    val isLoading: Boolean = true,
    val paymentMethods: List<PaymentMethod> = emptyList(),
    val holidays: List<PublicHoliday> = emptyList(),
    val error: String? = null,
    val isSaving: Boolean = false,

    // Payment method form
    val showMethodForm: Boolean = false,
    val editingMethodId: String? = null,
    val methodDraft: PaymentMethodDraft = PaymentMethodDraft(),
    val deletingMethodId: String? = null,

    // Public holiday form
    val showHolidayForm: Boolean = false,
    val editingHolidayId: String? = null,
    val holidayDraft: HolidayDraft = HolidayDraft(),
    val deletingHolidayId: String? = null,

    // Holiday DatePicker state (survives rotation)
    val showHolidayDatePicker: Boolean = false,
    val holidayPickerSelectedMillis: Long? = null
) {
    val deletingMethod: PaymentMethod? get() = deletingMethodId?.let { id -> paymentMethods.find { it.id == id } }
    val deletingHoliday: PublicHoliday? get() = deletingHolidayId?.let { id -> holidays.find { it.id == id } }
}

/** Admin-side CRUD for Module 4: the payment method catalog (with icon upload) and public holidays. */
class AdminTariffViewModel(application: Application) : AndroidViewModel(application) {
    private val paymentRepo = PaymentRepository()
    private val tariffRepo = TariffRepository()

    private val _state = MutableStateFlow(AdminTariffUiState())
    val state: StateFlow<AdminTariffUiState> = _state

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                // onlyActive = false so the admin can see (and re-enable) hidden methods too.
                val methods = paymentRepo.getPaymentMethods(onlyActive = false)
                val holidays = tariffRepo.getAllPublicHolidays()
                _state.value = _state.value.copy(isLoading = false, paymentMethods = methods, holidays = holidays)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun clearError() {
        if (_state.value.error != null) _state.value = _state.value.copy(error = null)
    }

    // ==================== Payment methods: dialog open/close ====================

    fun openAddMethodForm() {
        _state.value = _state.value.copy(
            showMethodForm = true,
            editingMethodId = null,
            methodDraft = PaymentMethodDraft(displayOrder = (_state.value.paymentMethods.size + 1).toString())
        )
    }

    fun openEditMethodForm(id: String) {
        val method = _state.value.paymentMethods.find { it.id == id } ?: return
        _state.value = _state.value.copy(
            showMethodForm = true,
            editingMethodId = id,
            methodDraft = PaymentMethodDraft(
                name = method.name,
                type = method.type,
                displayOrder = method.displayOrder.toString(),
                isActive = method.isActive,
                existingIconUrl = method.iconUrl,
                pendingIconUri = null
            )
        )
    }

    fun closeMethodForm() {
        _state.value = _state.value.copy(showMethodForm = false, editingMethodId = null)
    }

    fun updateMethodDraft(transform: PaymentMethodDraft.() -> PaymentMethodDraft) {
        _state.value = _state.value.copy(methodDraft = transform(_state.value.methodDraft))
    }

    /** Called once the user picks an image from the system photo picker. */
    fun pickMethodIcon(uri: Uri) {
        updateMethodDraft { copy(pendingIconUri = uri) }
    }

    fun requestDeleteMethod(id: String) {
        _state.value = _state.value.copy(deletingMethodId = id)
    }

    fun cancelDeleteMethod() {
        _state.value = _state.value.copy(deletingMethodId = null)
    }

    // ==================== Payment methods: CRUD ====================

    fun saveMethod() {
        val draft = _state.value.methodDraft
        val name = draft.name.trim()
        if (name.isBlank()) {
            _state.value = _state.value.copy(error = "Please enter a name")
            return
        }
        val order = draft.displayOrder.toIntOrNull()
        if (order == null) {
            _state.value = _state.value.copy(error = "Display order must be a number")
            return
        }
        val editingId = _state.value.editingMethodId

        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                // 1. Write the row first (without touching the icon) so there's always
                //    an id to upload the icon under, whether this is a new row or not.
                val base = PaymentMethod(
                    id = editingId,
                    name = name,
                    type = draft.type,
                    iconUrl = draft.existingIconUrl,
                    displayOrder = order,
                    isActive = draft.isActive
                )
                var saved = if (editingId == null) paymentRepo.addPaymentMethod(base) else paymentRepo.updatePaymentMethod(base)

                // 2. If a new image was picked, upload it under this row's id and patch icon_url.
                val pendingUri = draft.pendingIconUri
                if (pendingUri != null) {
                    val savedId = requireNotNull(saved.id) { "Missing id after save" }
                    val (bytes, extension) = readImageBytes(pendingUri)
                    val iconUrl = paymentRepo.uploadPaymentMethodIcon(savedId, bytes, extension)
                    saved = paymentRepo.updatePaymentMethod(saved.copy(iconUrl = iconUrl))
                }

                val newList = if (editingId == null) {
                    _state.value.paymentMethods + saved
                } else {
                    _state.value.paymentMethods.map { if (it.id == saved.id) saved else it }
                }
                _state.value = _state.value.copy(
                    isSaving = false,
                    paymentMethods = newList,
                    showMethodForm = false,
                    editingMethodId = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message ?: "Couldn't save payment method")
            }
        }
    }

    fun deleteMethod(id: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                paymentRepo.deletePaymentMethod(id)
                _state.value = _state.value.copy(
                    isSaving = false,
                    paymentMethods = _state.value.paymentMethods.filterNot { it.id == id },
                    deletingMethodId = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message ?: "Couldn't delete payment method")
            }
        }
    }

    private suspend fun readImageBytes(uri: Uri): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        val resolver = getApplication<Application>().contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Couldn't read the selected image")
        val mimeType = resolver.getType(uri).orEmpty()
        val extension = when {
            mimeType.contains("png") -> "png"
            mimeType.contains("webp") -> "webp"
            else -> "jpg"
        }
        bytes to extension
    }

    // ==================== Public holidays: dialog open/close ====================

    fun openAddHolidayForm() {
        _state.value = _state.value.copy(
            showHolidayForm = true,
            editingHolidayId = null,
            holidayDraft = HolidayDraft(date = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)),
            showHolidayDatePicker = false,
            holidayPickerSelectedMillis = null
        )
    }

    fun openEditHolidayForm(id: String) {
        val holiday = _state.value.holidays.find { it.id == id } ?: return
        _state.value = _state.value.copy(
            showHolidayForm = true,
            editingHolidayId = id,
            holidayDraft = HolidayDraft(date = holiday.date, name = holiday.name),
            showHolidayDatePicker = false,
            holidayPickerSelectedMillis = null
        )
    }

    fun closeHolidayForm() {
        _state.value = _state.value.copy(
            showHolidayForm = false,
            editingHolidayId = null,
            showHolidayDatePicker = false,
            holidayPickerSelectedMillis = null
        )
    }

    fun updateHolidayDraft(transform: HolidayDraft.() -> HolidayDraft) {
        _state.value = _state.value.copy(holidayDraft = transform(_state.value.holidayDraft))
    }

    fun openHolidayDatePicker() {
        _state.value = _state.value.copy(
            showHolidayDatePicker = true,
            holidayPickerSelectedMillis = null
        )
    }

    fun closeHolidayDatePicker() {
        _state.value = _state.value.copy(
            showHolidayDatePicker = false,
            holidayPickerSelectedMillis = null
        )
    }

    fun updateHolidayPickerSelection(millis: Long?) {
        _state.value = _state.value.copy(holidayPickerSelectedMillis = millis)
    }

    fun requestDeleteHoliday(id: String) {
        _state.value = _state.value.copy(deletingHolidayId = id)
    }

    fun cancelDeleteHoliday() {
        _state.value = _state.value.copy(deletingHolidayId = null)
    }

    // ==================== Public holidays: CRUD ====================

    fun saveHoliday() {
        val draft = _state.value.holidayDraft
        val date = runCatching { LocalDate.parse(draft.date) }.getOrNull()
        if (date == null) {
            _state.value = _state.value.copy(error = "Please pick a valid date")
            return
        }
        val name = draft.name.trim()
        if (name.isBlank()) {
            _state.value = _state.value.copy(error = "Please enter a holiday name")
            return
        }
        val editingId = _state.value.editingHolidayId

        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                val holiday = PublicHoliday(id = editingId, date = draft.date, name = name)
                val saved = if (editingId == null) tariffRepo.addPublicHoliday(holiday) else tariffRepo.updatePublicHoliday(holiday)
                val newList = if (editingId == null) {
                    (_state.value.holidays + saved).sortedBy { it.date }
                } else {
                    _state.value.holidays.map { if (it.id == saved.id) saved else it }.sortedBy { it.date }
                }
                _state.value = _state.value.copy(
                    isSaving = false,
                    holidays = newList,
                    showHolidayForm = false,
                    editingHolidayId = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message ?: "Couldn't save holiday")
            }
        }
    }

    fun deleteHoliday(id: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                tariffRepo.deletePublicHoliday(id)
                _state.value = _state.value.copy(
                    isSaving = false,
                    holidays = _state.value.holidays.filterNot { it.id == id },
                    deletingHolidayId = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message ?: "Couldn't delete holiday")
            }
        }
    }
}
