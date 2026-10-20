package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MonthlyPass(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    val zone: String,
    @SerialName("purchase_date") val purchaseDate: String,
    @SerialName("expiry_date") val expiryDate: String,
    @SerialName("amount_paid") val amountPaid: Double,
    @SerialName("is_active") val isActive: Boolean = true
)
