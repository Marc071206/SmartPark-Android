package com.example.smartpark.data.repository

import android.util.Log
import com.example.smartpark.data.model.ParkingLotWithDistance
import com.example.smartpark.data.model.User
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName
import kotlinx.serialization.json.Json
import java.time.LocalDateTime

@Serializable
private data class AiCandidateLot(
    val id: String,
    val name: String,
    val zone: String,
    val distanceKm: Double,
    val estimatedFee: Double,
    val availableSlots: Int,
    val totalSlots: Int
)

@Serializable
private data class AiRecommendRequest(
    val plannedHours: Double,
    val userType: String,
    val recentLotIds: List<String>,
    val lots: List<AiCandidateLot>
)

@Serializable
private data class AiRankedLot(val id: String, val reason: String = "")

@Serializable
private data class AiRecommendResponse(val ranking: List<AiRankedLot> = emptyList())

@Serializable
private data class SessionLotRef(@SerialName("parking_lot_id") val parkingLotId: String)

/**
 * Module 1: AI parking recommendation.
 *
 * The app calculates each lot's fee for the planned duration, then sends the
 * candidates (fee, distance, availability) together with the user's type and
 * recently used lots to the `ai-recommend` Supabase Edge Function, which asks
 * Google Gemini to rank them and explain each choice. The Gemini API key stays on
 * the server.
 *
 * The list is first ranked instantly with the original weighted formula
 * ([quickRank]); the AI ranking ([aiRank]) replaces it when it arrives. If
 * the AI call fails or times out, the formula ranking simply stays.
 */
class AiRecommendationRepository(
    private val tariffRepository: TariffRepository = TariffRepository()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionTable = SupabaseClient.db.from("parking_sessions")

    // Changing the zone filter or tapping the same sort again should not
    // trigger a new AI call when nothing relevant has changed.
    private var cacheKey: String? = null
    private var cachedRanking: Map<String, Pair<Int, String>> = emptyMap()

    /**
     * Instant ranking with the weighted formula (fee 45%, distance 35%,
     * availability 20%). Shown right away so the list is never blank while
     * the AI is thinking. Also fills in [ParkingLotWithDistance.estimatedFeeForPlan],
     * which [rankWithAi] needs.
     */
    suspend fun quickRank(
        lots: List<ParkingLotWithDistance>,
        user: User,
        plannedHours: Double
    ): List<ParkingLotWithDistance> {
        if (lots.isEmpty()) return lots
        val withFees = try {
            calculateFees(lots, user, plannedHours)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fee calculation failed, ranking without fees", e)
            lots
        }
        return rankWithFormula(withFees)
    }

    /**
     * AI ranking of lots already returned by [quickRank]. Returns null if the
     * AI is unavailable (offline, function not deployed, rate limited, ...),
     * in which case the quick ranking simply stays on screen.
     */
    suspend fun aiRank(
        rankedLots: List<ParkingLotWithDistance>,
        user: User,
        plannedHours: Double
    ): List<ParkingLotWithDistance>? {
        if (rankedLots.isEmpty()) return null
        return try {
            rankWithAi(rankedLots, user, plannedHours)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI recommendation failed, keeping weighted formula", e)
            null
        }
    }

    /**
     * Fetches zone tariffs / today's holiday ONCE, and monthly-pass / special-plan
     * eligibility once PER DISTINCT ZONE (in parallel), then computes every
     * lot's fee locally with no further network calls.
     */
    private suspend fun calculateFees(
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

        lots.map { item ->
            val tariff = tariffs.firstOrNull { it.zone == item.lot.zone }
                ?: tariffs.firstOrNull()
                ?: return@map item
            val breakdown = tariffRepository.calculateFeeFast(
                zone = item.lot.zone,
                startTime = now,
                endTime = endTime,
                tariff = tariff,
                holiday = holiday,
                monthlyPass = passByZone[item.lot.zone],
                plan = planByZone[item.lot.zone]
            )
            item.copy(estimatedFeeForPlan = breakdown.amount)
        }
    }

    /** Returns null when the AI could not produce a ranking in time. */
    private suspend fun rankWithAi(
        lots: List<ParkingLotWithDistance>,
        user: User,
        plannedHours: Double
    ): List<ParkingLotWithDistance>? {
        val candidates = lots.mapNotNull { item ->
            val id = item.lot.id ?: return@mapNotNull null
            AiCandidateLot(
                id = id,
                name = item.lot.name,
                zone = item.lot.zone,
                distanceKm = Math.round(item.distanceKm * 100) / 100.0,
                estimatedFee = item.estimatedFeeForPlan ?: 0.0,
                availableSlots = item.lot.availableSlots,
                totalSlots = item.lot.totalSlots
            )
        }
        if (candidates.isEmpty()) return null

        val key = buildString {
            append(user.id).append('|').append(plannedHours)
            candidates.sortedBy { it.id }.forEach {
                append('|').append(it.id).append(':').append(it.availableSlots)
                    .append(':').append(it.distanceKm).append(':').append(it.estimatedFee)
            }
        }

        val ranking = if (key == cacheKey) {
            cachedRanking
        } else {
            val request = AiRecommendRequest(
                plannedHours = plannedHours,
                userType = user.userType,
                recentLotIds = recentLotIds(user),
                lots = candidates
            )
            val body = withTimeoutOrNull(AI_TIMEOUT_MS) {
                SupabaseClient.functions.invoke(
                    function = "ai-recommend",
                    body = request,
                    headers = Headers.build {
                        append(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    }
                ).bodyAsText()
            } ?: return null

            val result = json.decodeFromString<AiRecommendResponse>(body).ranking
            if (result.isEmpty()) return null
            result.withIndex().associate { (index, r) -> r.id to (index to r.reason) }
                .also { cacheKey = key; cachedRanking = it }
        }

        val total = lots.size.toDouble()
        return lots
            .map { item ->
                val (rank, reason) = ranking[item.lot.id] ?: (lots.size to "")
                // aiScore: 1.0 for the top pick, decreasing down the list.
                item.copy(aiScore = 1.0 - rank / total, aiReason = reason.ifBlank { null })
            }
            .sortedByDescending { it.aiScore }
    }

    /** The user's last few parking lots, so the AI can take their habits into account. */
    private suspend fun recentLotIds(user: User): List<String> {
        val userId = user.id ?: return emptyList()
        return runCatching {
            sessionTable.select(Columns.list("parking_lot_id")) {
                filter { eq("user_id", userId) }
                order("start_time", Order.DESCENDING)
                limit(10)
            }.decodeList<SessionLotRef>().map { it.parkingLotId }
        }.getOrDefault(emptyList())
    }

    /** Fallback: the original weighted score (fee 45%, distance 35%, availability 20%). */
    private fun rankWithFormula(lots: List<ParkingLotWithDistance>): List<ParkingLotWithDistance> =
        lots.map { item ->
            val priceScore = 1.0 / (1.0 + (item.estimatedFeeForPlan ?: 0.0))
            val distanceScore = 1.0 / (1.0 + item.distanceKm)
            val availabilityRatio =
                if (item.lot.totalSlots > 0) item.lot.availableSlots.toDouble() / item.lot.totalSlots else 0.0
            val score = priceScore * 0.45 + distanceScore * 0.35 + availabilityRatio * 0.20
            item.copy(aiScore = score, aiReason = null)
        }.sortedByDescending { it.aiScore }

    private companion object {
        const val TAG = "AiRecommendation"
        const val AI_TIMEOUT_MS = 15_000L
    }
}
