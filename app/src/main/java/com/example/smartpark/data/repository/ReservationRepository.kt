package com.example.smartpark.data.repository

import com.example.smartpark.data.model.Reservation
import com.example.smartpark.data.model.WaitingQueueEntry
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val ISO = DateTimeFormatter.ISO_DATE_TIME

/** Module 2: Reservation & Queue Management. */
class ReservationRepository(
    private val parkingRepository: ParkingRepository = ParkingRepository()
) {
    private val reservationTable = SupabaseClient.db.from("reservations")
    private val queueTable = SupabaseClient.db.from("waiting_queue")

    companion object {
        const val HOLD_MINUTES = 20L
    }

    /** Reserve a slot ahead of arrival. Holds the slot for HOLD_MINUTES. */
    suspend fun reserveSlot(userId: String, lotId: String): Result<Reservation> = runCatching {
        parkingRepository.adjustAvailableSlots(lotId, -1)

        val now = LocalDateTime.now()
        val reservation = Reservation(
            userId = userId,
            parkingLotId = lotId,
            status = "confirmed",
            reservedAt = now.format(ISO),
            expiresAt = now.plusMinutes(HOLD_MINUTES).format(ISO)
        )
        try {
            reservationTable.insert(reservation) { select() }.decodeSingle<Reservation>()
        } catch (e: Exception) {
            // The slot was claimed first to make the last-slot race safe. If writing the
            // reservation fails, give that slot back before surfacing the original error.
            runCatching { parkingRepository.adjustAvailableSlots(lotId, +1) }
            throw e
        }
    }

    suspend fun getActiveReservation(userId: String): Reservation? {
        val list = reservationTable.select {
            filter { eq("user_id", userId); eq("status", "confirmed") }
        }.decodeList<Reservation>()

        val reservation = list.firstOrNull() ?: return null
        // Lazily expire on read — see also ReservationExpiryWorker for background cleanup.
        val expiresAt = LocalDateTime.parse(reservation.expiresAt, ISO)
        return if (LocalDateTime.now().isAfter(expiresAt)) {
            expireReservation(reservation)
            null
        } else reservation
    }

    suspend fun cancelReservation(reservation: Reservation) {
        reservationTable.update({ set("status", "cancelled") }) {
            filter { eq("id", reservation.id ?: "") }
        }
        parkingRepository.adjustAvailableSlots(reservation.parkingLotId, +1)
        notifyNextInQueue(reservation.parkingLotId)
    }

    suspend fun expireReservation(reservation: Reservation) {
        reservationTable.update({ set("status", "expired") }) {
            filter { eq("id", reservation.id ?: "") }
        }
        parkingRepository.adjustAvailableSlots(reservation.parkingLotId, +1)
        notifyNextInQueue(reservation.parkingLotId)
    }

    /** Marks a reservation as consumed once the user actually starts parking. */
    suspend fun completeReservation(reservation: Reservation) {
        reservationTable.update({ set("status", "completed") }) {
            filter { eq("id", reservation.id ?: "") }
        }
    }

    /** Scans for any reservation that is past its expiry — used by the background worker. */
    suspend fun findAndExpireOverdueReservations() {
        val pending = reservationTable.select {
            filter { eq("status", "confirmed") }
        }.decodeList<Reservation>()

        val now = LocalDateTime.now()
        pending.forEach { r ->
            if (now.isAfter(LocalDateTime.parse(r.expiresAt, ISO))) {
                expireReservation(r)
            }
        }
    }

    // ---------------- Waiting Queue ----------------

    suspend fun joinQueue(userId: String, lotId: String): WaitingQueueEntry {
        val current = queueTable.select {
            filter { eq("parking_lot_id", lotId); eq("status", "waiting") }
        }.decodeList<WaitingQueueEntry>()

        val entry = WaitingQueueEntry(
            userId = userId,
            parkingLotId = lotId,
            position = current.size + 1,
            joinedAt = LocalDateTime.now().format(ISO),
            status = "waiting"
        )
        return queueTable.insert(entry) { select() }.decodeSingle()
    }

    suspend fun getQueueForLot(lotId: String): List<WaitingQueueEntry> =
        queueTable.select {
            filter { eq("parking_lot_id", lotId); eq("status", "waiting") }
            order("position", io.github.jan.supabase.postgrest.query.Order.ASCENDING)
        }.decodeList()

    /** Called whenever a reservation frees up: notifies (and auto-reserves for) the next user. */
    suspend fun notifyNextInQueue(lotId: String) {
        val queue = getQueueForLot(lotId)
        val next = queue.firstOrNull() ?: return

        queueTable.update({ set("status", "notified") }) {
            filter { eq("id", next.id ?: "") }
        }
        // Auto-create a held reservation for the notified user so the slot is guaranteed to them.
        reserveSlot(next.userId, lotId).onSuccess {
            queueTable.update({ set("status", "fulfilled") }) {
                filter { eq("id", next.id ?: "") }
            }
        }
    }

    suspend fun leaveQueue(entry: WaitingQueueEntry) {
        queueTable.update({ set("status", "cancelled") }) {
            filter { eq("id", entry.id ?: "") }
        }
    }

    /** Overloaded helper to leave the queue easily using user and lot IDs. */
    suspend fun leaveWaitingQueue(userId: String, lotId: String) {
        queueTable.update({ set("status", "cancelled") }) {
            filter {
                eq("user_id", userId)
                eq("parking_lot_id", lotId)
                eq("status", "waiting")
            }
        }
    }
}