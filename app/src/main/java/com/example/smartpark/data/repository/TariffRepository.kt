package com.example.smartpark.data.repository

import com.example.smartpark.data.model.MonthlyPass
import com.example.smartpark.data.model.PublicHoliday
import com.example.smartpark.data.model.SpecialPlan
import com.example.smartpark.data.model.User
import com.example.smartpark.data.model.ZoneTariff
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil

/** Module 4: Public Parking Tariff Management. */
class TariffRepository {
    private val tariffTable = SupabaseClient.db.from("zone_tariffs")
    private val passTable = SupabaseClient.db.from("monthly_passes")
    private val planTable = SupabaseClient.db.from("special_plans")
    private val holidayTable = SupabaseClient.db.from("public_holidays")

    // Defaults matching the assignment spec, used if the table hasn't been seeded yet.
    private val defaultTariffs = listOf(
        ZoneTariff(zone = "A", rate = 1.50, blockHours = 2.0),
        ZoneTariff(zone = "B", rate = 1.00, blockHours = 5.0),
        ZoneTariff(zone = "C", rate = 0.80, blockHours = 8.0)
    )

    suspend fun getZoneTariffs(): List<ZoneTariff> {
        val fromDb = tariffTable.select().decodeList<ZoneTariff>()
        return fromDb.ifEmpty { defaultTariffs }
    }

    suspend fun getTariffForZone(zone: String): ZoneTariff =
        getZoneTariffs().firstOrNull { it.zone == zone } ?: defaultTariffs.first { it.zone == zone }

    suspend fun isPublicHoliday(date: LocalDate = LocalDate.now()): PublicHoliday? {
        val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        return holidayTable.select { filter { eq("date", iso) } }
            .decodeList<PublicHoliday>().firstOrNull()
    }

    /**
     * All holidays, soonest first — used by the Tariff screen's calendar
     * and the Admin Tariff screen's management list.
     */
    suspend fun getAllPublicHolidays(): List<PublicHoliday> =
        holidayTable.select { order("date", Order.ASCENDING) }.decodeList()

    // ---------------- Admin CRUD: public holidays ----------------
    // Malaysia's public holiday dates move every year and new ones are
    // occasionally gazetted, so unlike zone_tariffs this reference table is
    // kept editable — the admin re-seeds/updates it once a year rather than
    // waiting on an app update. Uses the Kuala Lumpur / Federal Territory
    // calendar, matching this project's sample parking lots.

    /** Admin: add a new public holiday. Returns the row Postgres wrote (with its generated id). */
    suspend fun addPublicHoliday(holiday: PublicHoliday): PublicHoliday =
        holidayTable.insert(holiday) { select() }.decodeSingle()

    /** Admin: change an existing holiday's date and/or name by id. */
    suspend fun updatePublicHoliday(holiday: PublicHoliday): PublicHoliday {
        val id = requireNotNull(holiday.id) { "Cannot update a holiday with no id" }
        return holidayTable.update({
            set("date", holiday.date)
            set("name", holiday.name)
        }) {
            filter { eq("id", id) }
            select()
        }.decodeSingle()
    }

    /** Admin: permanently remove a public holiday (e.g. one that was entered for the wrong year). */
    suspend fun deletePublicHoliday(id: String) {
        holidayTable.delete { filter { eq("id", id) } }
    }

    suspend fun getActiveMonthlyPass(userId: String, zone: String): MonthlyPass? {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return passTable.select {
            filter {
                eq("user_id", userId)
                eq("zone", zone)
                eq("is_active", true)
            }
        }.decodeList<MonthlyPass>().firstOrNull { it.expiryDate >= today }
    }

    /** Every zone the user currently has a non-expired pass for — used to block re-buying the same zone's pass. */
    suspend fun getActiveMonthlyPasses(userId: String): List<MonthlyPass> {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        return passTable.select {
            filter {
                eq("user_id", userId)
                eq("is_active", true)
            }
        }.decodeList<MonthlyPass>().filter { it.expiryDate >= today }
    }

    suspend fun purchaseMonthlyPass(userId: String, zone: String, amount: Double = 150.0): MonthlyPass {
        val now = LocalDate.now()
        val pass = MonthlyPass(
            userId = userId,
            zone = zone,
            purchaseDate = now.format(DateTimeFormatter.ISO_LOCAL_DATE),
            expiryDate = now.plusMonths(1).format(DateTimeFormatter.ISO_LOCAL_DATE),
            amountPaid = amount,
            isActive = true
        )
        return passTable.insert(pass) { select() }.decodeSingle()
    }

    suspend fun getSpecialPlanFor(user: User, zone: String): SpecialPlan? {
        val plans = planTable.select {
            filter { eq("eligible_user_type", user.userType) }
        }.decodeList<SpecialPlan>()
        return plans.firstOrNull { it.zone == null || it.zone == zone }
    }

    /**
     * Core billing engine used by Module 3 (live fee display, checkout)
     * and Module 1 (AI recommendation cost estimate).
     *
     * Priority: monthly pass (free) > public holiday (if zone is holiday-free)
     * > special plan discount > standard zone rate.
     */
    suspend fun calculateFee(
        user: User,
        zone: String,
        startTime: LocalDateTime,
        endTime: LocalDateTime = LocalDateTime.now()
    ): FeeBreakdown {
        val monthlyPass = getActiveMonthlyPass(user.id ?: "", zone)
        val holiday = isPublicHoliday(startTime.toLocalDate())
        val tariff = getTariffForZone(zone)
        val plan = getSpecialPlanFor(user, zone)
        return calculateFeeFast(zone, startTime, endTime, tariff, holiday, monthlyPass, plan)
    }

    /**
     * Same billing logic as [calculateFee] but takes already-fetched
     * tariff/holiday/pass/plan data instead of querying Supabase itself.
     * Use this when computing fees for many lots at once (e.g. sorting
     * the discovery list) so you fetch each lookup table ONCE up front
     * instead of once per lot.
     */
    fun calculateFeeFast(
        zone: String,
        startTime: LocalDateTime,
        endTime: LocalDateTime,
        tariff: ZoneTariff,
        holiday: PublicHoliday?,
        monthlyPass: MonthlyPass?,
        plan: SpecialPlan?
    ): FeeBreakdown {
        val minutes = java.time.Duration.between(startTime, endTime).toMinutes().coerceAtLeast(0)
        val hours = minutes / 60.0

        if (monthlyPass != null) {
            return FeeBreakdown(hours, 0.0, "Monthly pass (unlimited)", usedMonthlyPass = true)
        }

        if (holiday != null && tariff.holidayFree) {
            return FeeBreakdown(hours, 0.0, "Public holiday (${holiday.name}) — free parking", isHoliday = true)
        }

        val blocks = ceil(hours / tariff.blockHours).coerceAtLeast(if (minutes > 0) 1.0 else 0.0)
        var fee = blocks * tariff.rate

        var appliedPlan: String? = null
        if (plan != null) {
            fee *= (1 - plan.discountPercentage / 100.0)
            appliedPlan = plan.name
        }

        return FeeBreakdown(
            durationHours = hours,
            amount = (fee * 100.0).let { kotlin.math.round(it) / 100.0 },
            note = "Zone $zone: RM${tariff.rate} / ${tariff.blockHours}h",
            isHoliday = holiday != null,
            specialPlanApplied = appliedPlan
        )
    }
}

data class FeeBreakdown(
    val durationHours: Double,
    val amount: Double,
    val note: String,
    val isHoliday: Boolean = false,
    val usedMonthlyPass: Boolean = false,
    val specialPlanApplied: String? = null
)
