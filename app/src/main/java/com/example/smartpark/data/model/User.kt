package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: String? = null,
    val username: String,
    @SerialName("password_hash") val passwordHash: String? = null,
    val email: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    // resident | student | senior | guest | admin
    @SerialName("user_type") val userType: String = "resident",
    @SerialName("created_at") val createdAt: String? = null
)
