package com.example.smartpark.data.repository

import com.example.smartpark.data.model.ParkingLot
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from

/** Module 1: Smart Parking Discovery. */
class ParkingRepository {
    private val table = SupabaseClient.db.from("parking_lots")

    suspend fun getAllLots(): List<ParkingLot> =
        table.select { filter { eq("is_active", true) } }.decodeList()

    suspend fun getLotsByZone(zone: String): List<ParkingLot> =
        table.select {
            filter {
                eq("zone", zone)
                eq("is_active", true)
            }
        }.decodeList()

    suspend fun getLotById(id: String): ParkingLot? =
        table.select { filter { eq("id", id) } }.decodeList<ParkingLot>().firstOrNull()

    /**
     * Called on reservation / walk-in (-1) and checkout / cancel / expiry (+1).
     *
     * The update is compare-and-set rather than a plain read-then-write. If two phones
     * read the same slot count at the same time, only one can update the row whose
     * available_slots still matches that value; the other retries with the fresh row.
     * This prevents two users from both taking the final available slot.
     */
    suspend fun adjustAvailableSlots(lotId: String, delta: Int) {
        require(delta != 0) { "Slot adjustment cannot be zero" }

        repeat(5) {
            val lot = getLotById(lotId) ?: error("Parking lot not found")
            if (delta < 0 && !lot.isActive) error("This parking lot is no longer available")
            if (delta < 0 && lot.availableSlots <= 0) error("No slots available")

            val newValue = (lot.availableSlots + delta).coerceIn(0, lot.totalSlots)
            if (newValue == lot.availableSlots) return

            val updated = table.update({
                set("available_slots", newValue)
            }) {
                filter {
                    eq("id", lotId)
                    eq("available_slots", lot.availableSlots)
                    if (delta < 0) eq("is_active", true)
                }
                select()
            }.decodeList<ParkingLot>()

            if (updated.isNotEmpty()) return
        }

        error("Parking availability changed at the same time. Please try again.")
    }

    // ---------------- Admin CRUD ----------------

    /**
     * Admin: create a new parking lot entry.
     * Returns the row Postgres actually wrote (with its generated id),
     * so the caller can patch it into local state instead of re-fetching the whole table.
     */
    suspend fun insertLot(lot: ParkingLot): ParkingLot =
        table.insert(lot) { select() }.decodeSingle()

    /**
     * Admin: overwrite an existing parking lot's editable fields by id.
     * Returns the updated row for the same reason as [insertLot].
     */
    suspend fun updateLot(lot: ParkingLot): ParkingLot {
        val id = requireNotNull(lot.id) { "Cannot update a lot with no id" }
        return table.update({
            set("name", lot.name)
            set("zone", lot.zone)
            set("latitude", lot.latitude)
            set("longitude", lot.longitude)
            set("total_slots", lot.totalSlots)
            set("available_slots", lot.availableSlots)
            set("opening_time", lot.openingTime)
            set("closing_time", lot.closingTime)
            set("is_24_hours", lot.is24Hours)
        }) {
            filter { eq("id", id) }
            select()
        }.decodeSingle()
    }

    /**
     * Admin soft-delete: keep the row and all reservation/session history, but mark the
     * parking lot inactive so it no longer appears in normal parking-lot listings.
     */
    suspend fun deleteLot(id: String) {
        table.update({
            set("is_active", false)
        }) {
            filter { eq("id", id) }
        }
    }
}
