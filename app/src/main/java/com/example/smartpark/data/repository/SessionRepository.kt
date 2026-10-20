package com.example.smartpark.data.repository

import com.example.smartpark.data.model.ParkingSession
import com.example.smartpark.data.model.PaymentMethod
import com.example.smartpark.data.model.Reservation
import com.example.smartpark.data.model.User
import com.example.smartpark.data.model.UserPaymentProfile
import com.example.smartpark.data.remote.SupabaseClient
import com.example.smartpark.ui.viewmodel.PaymentDetailDraft
import io.github.jan.supabase.postgrest.from
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val ISO = DateTimeFormatter.ISO_DATE_TIME

/** Module 3: Parking Session Management. */
class SessionRepository(
    private val parkingRepository: ParkingRepository = ParkingRepository(),
    private val tariffRepository: TariffRepository = TariffRepository(),
    private val reservationRepository: ReservationRepository = ReservationRepository()
) {
    private val sessionTable = SupabaseClient.db.from("parking_sessions")
    private val profileTable = SupabaseClient.db.from("user_payment_profiles")
    private val paymentMethodTable = SupabaseClient.db.from("payment_methods")

    /**
     * Starts a live session. If the user had a reservation, it consumes it
     * (the slot was already decremented at reservation time); otherwise this
     * is a walk-in and we decrement the slot now.
     */
    suspend fun startSession(
        userId: String,
        lotId: String,
        lotNumber: String,
        fromReservation: Reservation? = null
    ): Result<ParkingSession> = runCatching {
        val claimedWalkInSlot = fromReservation == null
        if (claimedWalkInSlot) {
            parkingRepository.adjustAvailableSlots(lotId, -1)
        } else {
            reservationRepository.completeReservation(fromReservation!!)
        }

        val session = ParkingSession(
            userId = userId,
            parkingLotId = lotId,
            lotNumber = lotNumber,
            startTime = LocalDateTime.now().format(ISO),
            status = "active"
        )

        try {
            sessionTable.insert(session) { select() }.decodeSingle()
        } catch (e: Exception) {
            if (claimedWalkInSlot) {
                runCatching { parkingRepository.adjustAvailableSlots(lotId, +1) }
            }
            throw e
        }
    }

    suspend fun getActiveSession(userId: String): ParkingSession? =
        sessionTable.select {
            filter { eq("user_id", userId); eq("status", "active") }
        }.decodeList<ParkingSession>().firstOrNull()

    /** Live running total shown while the timer is on screen — does not touch the DB. */
    suspend fun getCurrentFeeEstimate(session: ParkingSession, user: User, zone: String): FeeBreakdown {
        val start = LocalDateTime.parse(session.startTime, ISO)
        return tariffRepository.calculateFee(user, zone, start)
    }

    /** "Extend" simply means the user keeps parking — the fee just recalculates against 'now'. */
    suspend fun extendAndRecalculate(session: ParkingSession, user: User, zone: String): FeeBreakdown =
        getCurrentFeeEstimate(session, user, zone)

    /** Checkout: stop the timer, persist the final fee, free the slot. */
    suspend fun checkout(session: ParkingSession, user: User, zone: String): Result<ParkingSession> = runCatching {
        val start = LocalDateTime.parse(session.startTime, ISO)
        val end = LocalDateTime.now()
        val breakdown = tariffRepository.calculateFee(user, zone, start, end)
        val durationMinutes = java.time.Duration.between(start, end).toMinutes().toInt()

        val updated = sessionTable.update({
            set("end_time", end.format(ISO))
            set("duration_minutes", durationMinutes)
            set("fee", breakdown.amount)
            set("used_monthly_pass", breakdown.usedMonthlyPass)
            set("special_plan_applied", breakdown.specialPlanApplied)
            set("is_holiday", breakdown.isHoliday)
            set("status", "completed")
        }) {
            filter { eq("id", session.id ?: "") }
            select()
        }.decodeSingle<ParkingSession>()

        parkingRepository.adjustAvailableSlots(session.parkingLotId, +1)
        reservationRepository.notifyNextInQueue(session.parkingLotId)
        updated
    }

    /** Includes both completed (paid) sessions and active (unpaid) ones the user left without checking out. */
    suspend fun getHistory(userId: String): List<ParkingSession> =
        sessionTable.select {
            filter { eq("user_id", userId) }
            order("start_time", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
        }.decodeList()

    /** Admin-only: every parking session for every user, most recent first. */
    suspend fun getAllHistory(): List<ParkingSession> =
        sessionTable.select {
            order("start_time", io.github.jan.supabase.postgrest.query.Order.DESCENDING)
        }.decodeList()

    /** Permanently removes a history entry the user chose to delete. */
    suspend fun deleteSession(sessionId: String): Result<Unit> = runCatching {
        sessionTable.delete {
            filter { eq("id", sessionId) }
        }
    }

    /** Admin-only: directly edits a user's history entry. */
    suspend fun adminUpdateSession(
        sessionId: String,
        lotNumber: String,
        startTime: String,
        endTime: String?,
        fee: Double?,
        status: String
    ): Result<ParkingSession> = runCatching {
        val durationMinutes = if (endTime != null) {
            runCatching {
                java.time.Duration.between(
                    LocalDateTime.parse(startTime, ISO),
                    LocalDateTime.parse(endTime, ISO)
                ).toMinutes().toInt()
            }.getOrNull()
        } else null

        // Two steps rather than update(...).select().decodeSingle(): that chain throws
        // an opaque "List is empty." if the update-with-return ever comes back with zero
        // rows, which showed up to admins as an unreadable error on every edit attempt.
        // Updating and then re-fetching by id gives the same result but a message that
        // actually explains what happened if the row is truly gone.
        sessionTable.update({
            set("lot_number", lotNumber)
            set("start_time", startTime)
            set("end_time", endTime)
            set("duration_minutes", durationMinutes)
            set("fee", fee)
            set("status", status)
        }) {
            filter { eq("id", sessionId) }
        }

        sessionTable.select { filter { eq("id", sessionId) } }
            .decodeList<ParkingSession>()
            .firstOrNull()
            ?: error("This history entry no longer exists — it may have been deleted elsewhere.")
    }

    /** Zone is needed to resume fee calculation when paying for a session from History. */
    suspend fun getZoneForLot(lotId: String): String? = parkingRepository.getLotById(lotId)?.zone

    // =========================================================================
    // Shared Payment Profile Management (For Session & Tariffs Modules)
    // =========================================================================

    /** Fetches active payment methods directly from Supabase */
    suspend fun getPaymentMethods(): List<PaymentMethod> {
        return runCatching {
            paymentMethodTable.select {
                filter { eq("is_active", true) }
                order("display_order", io.github.jan.supabase.postgrest.query.Order.ASCENDING)
            }.decodeList<PaymentMethod>()
        }.getOrElse { emptyList() }
    }

    suspend fun getSavedProfiles(userId: String): Map<String, UserPaymentProfile> {
        return runCatching {
            profileTable.select {
                filter { eq("user_id", userId) }
            }.decodeList<UserPaymentProfile>().associateBy { it.paymentMethodId }
        }.getOrElse { emptyMap() }
    }

    suspend fun savePaymentProfile(userId: String, methodId: String, draft: PaymentDetailDraft): Result<Unit> = runCatching {
        val profile = UserPaymentProfile(
            userId = userId,
            paymentMethodId = methodId,
            accountName = draft.accountName,
            accountNumber = draft.accountNumber,
            extraDetail = draft.extraDetail
        )
        profileTable.upsert(profile)
    }
}