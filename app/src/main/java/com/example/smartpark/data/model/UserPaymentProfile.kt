package com.example.smartpark.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A user's saved detail for one [PaymentMethod] — remembered so they aren't
 * asked to re-enter it on their next purchase. At most one row per
 * (userId, paymentMethodId) pair; saving again overwrites it (see
 * PaymentRepository.saveUserPaymentProfile, which upserts on that pair).
 */
@Serializable
data class UserPaymentProfile(
    val id: String? = null,
    @SerialName("user_id") val userId: String,
    @SerialName("payment_method_id") val paymentMethodId: String,
    @SerialName("account_name") val accountName: String? = null,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("extra_detail") val extraDetail: String? = null,
    @SerialName("is_default") val isDefault: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null
)
