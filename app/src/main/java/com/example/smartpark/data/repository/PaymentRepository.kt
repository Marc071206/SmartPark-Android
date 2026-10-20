package com.example.smartpark.data.repository

import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.UserPaymentProfile
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage

/**
 * Module 4 extension: the payment method catalog (admin CRUD, with an
 * uploaded icon) and each user's saved payment details for those methods
 * (so a returning user isn't asked to re-enter them).
 */
class PaymentRepository {
    private val methodTable = SupabaseClient.db.from("payment_methods")
    private val profileTable = SupabaseClient.db.from("user_payment_profiles")
    private val iconBucket = SupabaseClient.storage["payment-method-icons"]

    // ---------------- Payment method catalog ----------------

    /** [onlyActive] = false is used by the Admin screen, which must also see disabled methods. */
    suspend fun getPaymentMethods(onlyActive: Boolean = true): List<PaymentMethod> {
        val all = methodTable.select { order("display_order", Order.ASCENDING) }.decodeList<PaymentMethod>()
        return if (onlyActive) all.filter { it.isActive } else all
    }

    /** Admin: create a new payment method. Returns the row Postgres wrote (with its generated id). */
    suspend fun addPaymentMethod(method: PaymentMethod): PaymentMethod =
        methodTable.insert(method) { select() }.decodeSingle()

    /** Admin: overwrite an existing payment method's editable fields by id. */
    suspend fun updatePaymentMethod(method: PaymentMethod): PaymentMethod {
        val id = requireNotNull(method.id) { "Cannot update a payment method with no id" }
        return methodTable.update({
            set("name", method.name)
            set("type", method.type)
            set("icon_url", method.iconUrl)
            set("display_order", method.displayOrder)
            set("is_active", method.isActive)
        }) {
            filter { eq("id", id) }
            select()
        }.decodeSingle()
    }

    /**
     * Admin: permanently remove a payment method. Any saved user details for
     * it are removed too via the "on delete cascade" foreign key.
     */
    suspend fun deletePaymentMethod(id: String) {
        methodTable.delete { filter { eq("id", id) } }
    }

    /**
     * Admin: uploads [bytes] to the "payment-method-icons" Storage bucket
     * under a name unique to this method, then returns its public URL for
     * [PaymentMethod.iconUrl]. Re-uploading for the same [methodId] replaces
     * the previous file (upsert), so old icons don't pile up in the bucket.
     */
    suspend fun uploadPaymentMethodIcon(methodId: String, bytes: ByteArray, extension: String): String {
        val path = "icons/$methodId.$extension"
        iconBucket.upload(path, bytes, upsert = true)
        return iconBucket.publicUrl(path)
    }

    // ---------------- Saved user payment profiles ----------------

    suspend fun getUserPaymentProfiles(userId: String): List<UserPaymentProfile> =
        profileTable.select { filter { eq("user_id", userId) } }.decodeList()

    suspend fun getUserPaymentProfile(userId: String, methodId: String): UserPaymentProfile? =
        profileTable.select {
            filter {
                eq("user_id", userId)
                eq("payment_method_id", methodId)
            }
        }.decodeList<UserPaymentProfile>().firstOrNull()

    /**
     * Saves (or overwrites) the user's detail for one payment method — this
     * is what lets them skip re-entering it next time. Upserts on the
     * (user_id, payment_method_id) unique constraint from the migration.
     */
    suspend fun saveUserPaymentProfile(profile: UserPaymentProfile): UserPaymentProfile =
        profileTable.upsert(profile, onConflict = "user_id,payment_method_id") {
            select()
        }.decodeSingle()

    /** User-side CRUD: forget a saved payment detail (they'll be asked to re-enter it next time). */
    suspend fun deleteUserPaymentProfile(id: String) {
        profileTable.delete { filter { eq("id", id) } }
    }
}
