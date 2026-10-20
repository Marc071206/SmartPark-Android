package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class WaitingQueueEntry(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("parking_lot_id") val parkingLotId: String,
    val position: Int,
    @SerialName("joined_at") val joinedAt: String,
    // waiting | notified | expired | fulfilled | cancelled
    val status: String = "waiting"
)
