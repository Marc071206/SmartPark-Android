package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ZoneTariff(
    val id: String? = null,
    val zone: String,
    val rate: Double,                              // RM per block
    @SerialName("block_hours") val blockHours: Double, // e.g. Zone A = 2.0 hours per block
    @SerialName("holiday_free") val holidayFree: Boolean = false
)
