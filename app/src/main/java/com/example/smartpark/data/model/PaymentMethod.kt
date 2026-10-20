package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Admin-managed catalog entry, e.g. "FPX Online Banking" or "Touch 'n Go
 * eWallet". [iconUrl] points at a file in the "payment-method-icons"
 * Supabase Storage bucket, uploaded from the Admin Tariff screen.
 */
@Serializable
data class PaymentMethod(
    val id: String? = null,
    val name: String,
    // bank | card | ewallet | qr | other — descriptive only, not enforced
    val type: String = "other",
    @SerialName("icon_url") val iconUrl: String? = null,
    @SerialName("display_order") val displayOrder: Int = 0,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("created_at") val createdAt: String? = null
)
