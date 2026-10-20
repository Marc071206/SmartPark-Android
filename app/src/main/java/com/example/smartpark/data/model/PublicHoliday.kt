package com.example.smartpark.data.model

import kotlinx.serialization.Serializable

@Serializable
data class PublicHoliday(
    val id: String? = null,
    val date: String, // "yyyy-MM-dd"
    val name: String
)
