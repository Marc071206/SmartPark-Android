package com.example.smartpark.data.repository

import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDateTime

/**
 * Module 1: deterministic weighted parking recommendation used by the
 * AI Recommended sort option. No external generative-AI service is required.
 */
class AiRecommendationRepository(
    private val tariffRepository: TariffRepository = TariffRepository()
) {

    /**
     * Weighted score: lower cost & distance are better, more availability is better.
     *
     * Fetches zone tariffs / today's holiday ONCE, and monthly-pass / special-plan
     * eligibility once PER DISTINCT ZONE (run in parallel), then computes every
     * lot's fee locally with no further network calls. This avoids the previous
     * N-lots x 4-queries-each pattern, which made the home screen list take a
     * network round trip per lot just to sort it.
     */
    suspend fun scoreAndRank(
        lots: List<ParkingLotWithDistance>,
        user: User,
        plannedHours: Double
    ): List<ParkingLotWithDistance> = coroutineScope {
        val now = LocalDateTime.now()
        val endTime = now.plusMinutes((plannedHours * 60).toLong())
        val userId = user.id ?: ""

        val tariffsDeferred = async { tariffRepository.getZoneTariffs() }
        val holidayDeferred = async { tariffRepository.isPublicHoliday(now.toLocalDate()) }

        val zones = lots.map { it.lot.zone }.distinct()
        val passByZoneDeferred = zones.associateWith { zone ->
            async { tariffRepository.getActiveMonthlyPass(userId, zone) }
        }
        val planByZoneDeferred = zones.associateWith { zone ->
            async { tariffRepository.getSpecialPlanFor(user, zone) }
        }

        val tariffs = tariffsDeferred.await()
        val holiday = holidayDeferred.await()
        val passByZone = passByZoneDeferred.mapValues { it.value.await() }
        val planByZone = planByZoneDeferred.mapValues { it.value.await() }

        val scored = lots.map { item ->
            val tariff = tariffs.firstOrNull { it.zone == item.lot.zone }
                ?: tariffs.first()
            val breakdown = tariffRepository.calculateFeeFast(
                zone = item.lot.zone,
                startTime = now,
                endTime = endTime,
                tariff = tariff,
                holiday = holiday,
                monthlyPass = passByZone[item.lot.zone],
                plan = planByZone[item.lot.zone]
            )
            val priceScore = 1.0 / (1.0 + breakdown.amount)
            val distanceScore = 1.0 / (1.0 + item.distanceKm)
            val availabilityRatio =
                if (item.lot.totalSlots > 0) item.lot.availableSlots.toDouble() / item.lot.totalSlots else 0.0

            val score = priceScore * 0.45 + distanceScore * 0.35 + availabilityRatio * 0.20
            item.copy(estimatedFeeForPlan = breakdown.amount, aiScore = score)
        }
        scored.sortedByDescending { it.aiScore }
    }
}
