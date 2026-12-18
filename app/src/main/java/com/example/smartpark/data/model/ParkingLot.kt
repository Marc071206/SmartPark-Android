package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ParkingLot(
    val id: String? = null,
    val name: String,
    val zone: String, // "A", "B", "C"
    val latitude: Double,
    val longitude: Double,
    @SerialName("total_slots") val totalSlots: Int,
    @SerialName("available_slots") val availableSlots: Int,
    @SerialName("opening_time") val openingTime: String = "00:00",
    @SerialName("closing_time") val closingTime: String = "23:59",
    @SerialName("is_24_hours") val is24Hours: Boolean = true,
    @SerialName("is_active") val isActive: Boolean = true
)

/** Not persisted — computed client-side once we know the user's GPS location. */
data class ParkingLotWithDistance(
    val lot: ParkingLot,
    val distanceKm: Double,
    val estimatedFeeForPlan: Double? = null,
    val aiScore: Double? = null,
    /** Short explanation from the AI ranking; null when the fallback formula was used. */
    val aiReason: String? = null
)
