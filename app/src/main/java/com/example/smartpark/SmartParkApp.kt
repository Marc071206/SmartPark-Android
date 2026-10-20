package com.example.smartpark

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.smartpark.worker.ReservationExpiryWorker
import java.util.concurrent.TimeUnit

class SmartParkApp : Application() {
    override fun onCreate() {
        super.onCreate()
        scheduleReservationExpiryWorker()
    }

    /** Background backstop for Module 2's 20-minute reservation hold (see worker for details). */
    private fun scheduleReservationExpiryWorker() {
        val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val request = PeriodicWorkRequestBuilder<ReservationExpiryWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "reservation_expiry_check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
