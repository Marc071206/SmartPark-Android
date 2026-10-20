package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ParkingSession(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("parking_lot_id") val parkingLotId: String,
    @SerialName("lot_number") val lotNumber: String,
    @SerialName("start_time") val startTime: String,
    @SerialName("end_time") val endTime: String? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val fee: Double? = null,
    @SerialName("used_monthly_pass") val usedMonthlyPass: Boolean = false,
    @SerialName("special_plan_applied") val specialPlanApplied: String? = null,
    @SerialName("is_holiday") val isHoliday: Boolean = false,
    // active | completed
    val status: String = "active"
)
