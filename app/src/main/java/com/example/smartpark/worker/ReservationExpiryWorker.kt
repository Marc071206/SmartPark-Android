package com.example.smartpark.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.smartpark.data.repository.ReservationRepository

/**
 * Background safety-net for Module 2's 20-minute reservation hold.
 *
 * NOTE: WorkManager's minimum periodic interval is 15 minutes, so this
 * cannot fire exactly every 20 minutes — it's a *backstop*. The primary
 * expiry check is done lazily in ReservationRepository.getActiveReservation()
 * every time the app reads the user's reservation, which is instant and
 * exact. This worker just cleans up reservations for users who aren't
 * actively using the app.
 */
class ReservationExpiryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            ReservationRepository().findAndExpireOverdueReservations()
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
