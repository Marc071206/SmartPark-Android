package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Reservation(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("parking_lot_id") val parkingLotId: String,
    // pending | confirmed | expired | cancelled | completed
    val status: String = "pending",
    @SerialName("reserved_at") val reservedAt: String,
    @SerialName("expires_at") val expiresAt: String
)
