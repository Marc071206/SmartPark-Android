package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SpecialPlan(
    val id: String? = null,
    val name: String,
    // matches User.userType, e.g. "student", "senior", "resident"
    @SerialName("eligible_user_type") val eligibleUserType: String,
    @SerialName("discount_percentage") val discountPercentage: Double,
    // null = applies to all zones
    val zone: String? = null
)
