package com.local.replens.domain

import com.local.replens.core.Formatters
import com.local.replens.core.Muscles
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.MacroTotals
import com.local.replens.data.model.Meal
import com.local.replens.data.model.UserProfile
import com.local.replens.data.model.Workout
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class StatsPeriod(val key: String, val label: String, val shortLabel: String, val days: Int) {
    WEEK_7D("7d", "Tydzień (7 dni)", "Tydzień (7d)", 7),
    MONTH_30D("30d", "Miesiąc (30 dni)", "Miesiąc (30d)", 30),
    YEAR_365D("365d", "Rok (365 dni)", "Rok (365d)", 365),
}

data class BarDatum(
    val label: String,
    val value: Double,
    val highlight: Boolean = false,
)

data class ExerciseProgressPoint(
    val date: String,
    val value: Double,
    val detail: String,
)

data class MuscleExerciseBreakdown(
    val exerciseId: String,
    val name: String,
    val loadUnit: LoadUnit,
    val primarySets: Int,
    val secondarySets: Int,
    val effectiveSets: Double,
    val tonnageKg: Int,
    val bestSetLabel: String,
)

data class MuscleVolumeStat(
    val muscleId: String,
    val label: String,
    val primarySets: Int,
    val secondarySets: Int,
    val effectiveSets: Double,
    val tonnageKg: Int,
    val intensityLevel: Int, // 0..4
    val exercises: List<MuscleExerciseBreakdown>,
)

data class TrainingKpis(
    val workoutsCount: Int,
    val workingSetsCount: Int,
    val tonnageKg: Int,
    val avgDurationMin: Int,
    val volumeBars: List<BarDatum>,
)

data class PerformedExerciseOption(
    val exercise: Exercise,
    val totalWorkingSets: Int,
    val lastPerformedAt: String,
)

data class ExerciseProgressionResult(
    val points: List<ExerciseProgressPoint>,
    val unitLabel: String,
    val metricTitle: String,
    val allTimePrValue: Double?,
    val allTimePrDetail: String?,
)

data class DietPeriodAnalytics(
    val targets: MacroTotals,
    val avgDailyKcal: Int,
    val avgDailyProtein: Int,
    val loggedDaysCount: Int,
    val loggedDaysPct: Int,
    val calorieBars: List<BarDatum>,
    val weightDeltaKg: Double?,
)

data class WeeklyCoachSummaryPayload(
    val weekStart: String,
    val weekEnd: String,
    val summary: JsonObject,
)

object AnalyticsEngine {

    val DEFAULT_MACRO_TARGETS = MacroTotals(
        kcal = 2400.0,
        protein = 170.0,
        carbs = 260.0,
        fat = 75.0,
    )

    fun resolveMacroTargets(profile: UserProfile?): MacroTotals = MacroTotals(
        kcal = (profile?.kcalTarget?.takeIf { it > 0 } ?: 2400).toDouble(),
        protein = (profile?.proteinTarget?.takeIf { it >= 0 } ?: 170).toDouble(),
        carbs = (profile?.carbsTarget?.takeIf { it >= 0 } ?: 260).toDouble(),
        fat = (profile?.fatTarget?.takeIf { it >= 0 } ?: 75).toDouble(),
    )

    fun roundMacro(value: Double): Double {
        if (!value.isFinite() || value < 0.0) return 0.0
        return (value * 10.0).roundToLong() / 10.0
    }

    fun getPeriodStartEpochMillis(
        days: Int,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val start = today.minusDays((days - 1).toLong().coerceAtLeast(0L))
        return start.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    /** Epley 1RM formula: weight * (1 + reps / 30). */
    fun calculateEpley1Rm(weight: Double, reps: Int): Double {
        if (weight <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return (weight * 10.0).roundToLong() / 10.0
        return (weight * (1.0 + reps.toDouble() / 30.0) * 10.0).roundToLong() / 10.0
    }

    /** Unified tonnage calculation for kg & bw_plus (plates never counted as kg). */
    fun calculateSetTonnageKg(
        loadUnit: LoadUnit,
        loadValue: Double?,
        reps: Int?,
        latestBodyWeightKg: Double?,
    ): Double {
        val r = reps ?: 0
        if (r <= 0) return 0.0
        val load = loadValue ?: 0.0
        return when (loadUnit) {
            LoadUnit.KG -> if (load > 0.0) load * r else 0.0
            LoadUnit.BW_PLUS -> {
                val effectiveBw = (latestBodyWeightKg ?: 0.0) + max(0.0, load)
                if (effectiveBw > 0.0) effectiveBw * r else 0.0
            }
            LoadUnit.PLATES -> 0.0
        }
    }

    fun volumeToIntensityLevel(effectiveSets: Double, periodDays: Int): Int {
        if (effectiveSets <= 0.0) return 0
        val weeks = max(1.0, periodDays.toDouble() / 7.0)
        val weeklyEquivalent = effectiveSets / weeks
        return when {
            weeklyEquivalent < 3.5 -> 1
            weeklyEquivalent < 8.0 -> 2
            weeklyEquivalent < 14.0 -> 3
            else -> 4
        }
    }

    /* --------------------- 1. Muscle Heatmap Aggregation ------------------ */

    fun computeMuscleHeatmap(
        workouts: List<Workout>,
        sinceTs: Long,
        periodDays: Int,
        latestBodyWeightKg: Double?,
    ): Map<String, MuscleVolumeStat> {
        class ExAcc(
            val exercise: Exercise,
            var primarySets: Int = 0,
            var secondarySets: Int = 0,
            var tonnageKg: Double = 0.0,
            var bestScore: Double = -1.0,
            var bestSetLabel: String = "",
        )

        class Bucket(
            var primarySets: Int = 0,
            var secondarySets: Int = 0,
            var tonnageKg: Double = 0.0,
            val byExercise: LinkedHashMap<String, ExAcc> = linkedMapOf(),
        )

        val buckets = LinkedHashMap<String, Bucket>()
        for (m in Muscles.ALL_MUSCLES) buckets[m] = Bucket()

        for (w in workouts) {
            if (w.finishedAt.isNullOrBlank()) continue
            val startedTs = Formatters.parseIsoMillis(w.startedAt)
            if (startedTs < sinceTs) continue

            for (set in w.workoutSets) {
                if (set.isWarmup || !set.isCompleted) continue
                val ex = set.exercise ?: continue
                val reps = set.reps ?: 0
                if (reps <= 0) continue
                val load = set.loadValue ?: 0.0

                val setTonnage = calculateSetTonnageKg(ex.loadUnit, load, reps, latestBodyWeightKg)
                val setScore = when (ex.loadUnit) {
                    LoadUnit.PLATES -> load * 100.0 + reps
                    LoadUnit.BW_PLUS -> ((latestBodyWeightKg ?: 0.0) + max(0.0, load)) * (1.0 + reps / 30.0)
                    LoadUnit.KG -> load * (1.0 + reps / 30.0)
                }
                val setLabel = "${Formatters.formatLoad(ex.loadUnit, load)} × $reps"

                val primarySet = ex.primaryMuscles.toSet()
                val secondaryList = ex.secondaryMuscles.filter { it !in primarySet }

                fun recordHit(muscleId: String, isPrimary: Boolean) {
                    val bucket = buckets.getOrPut(muscleId) { Bucket() }
                    if (isPrimary) bucket.primarySets += 1 else bucket.secondarySets += 1
                    bucket.tonnageKg += if (isPrimary) setTonnage else setTonnage * 0.5

                    val existing = bucket.byExercise[ex.id]
                    if (existing != null) {
                        if (isPrimary) existing.primarySets += 1 else existing.secondarySets += 1
                        existing.tonnageKg += setTonnage
                        if (setScore > existing.bestScore) {
                            existing.bestScore = setScore
                            existing.bestSetLabel = setLabel
                        }
                    } else {
                        bucket.byExercise[ex.id] = ExAcc(
                            exercise = ex,
                            primarySets = if (isPrimary) 1 else 0,
                            secondarySets = if (isPrimary) 0 else 1,
                            tonnageKg = setTonnage,
                            bestScore = setScore,
                            bestSetLabel = setLabel,
                        )
                    }
                }

                for (m in primarySet) recordHit(m, true)
                for (m in secondaryList) recordHit(m, false)
            }
        }

        val out = LinkedHashMap<String, MuscleVolumeStat>()
        for ((muscleId, bucket) in buckets) {
            val effectiveSets = ((bucket.primarySets + bucket.secondarySets * 0.5) * 10.0).roundToLong() / 10.0
            val exercises = bucket.byExercise.values.map { entry ->
                val eff = ((entry.primarySets + entry.secondarySets * 0.5) * 10.0).roundToLong() / 10.0
                MuscleExerciseBreakdown(
                    exerciseId = entry.exercise.id,
                    name = entry.exercise.name,
                    loadUnit = entry.exercise.loadUnit,
                    primarySets = entry.primarySets,
                    secondarySets = entry.secondarySets,
                    effectiveSets = eff,
                    tonnageKg = entry.tonnageKg.roundToInt(),
                    bestSetLabel = entry.bestSetLabel,
                )
            }.sortedWith(
                compareByDescending<MuscleExerciseBreakdown> { it.effectiveSets }
                    .thenByDescending { it.tonnageKg },
            )

            out[muscleId] = MuscleVolumeStat(
                muscleId = muscleId,
                label = Muscles.muscleLabel(muscleId),
                primarySets = bucket.primarySets,
                secondarySets = bucket.secondarySets,
                effectiveSets = effectiveSets,
                tonnageKg = bucket.tonnageKg.roundToInt(),
                intensityLevel = volumeToIntensityLevel(effectiveSets, periodDays),
                exercises = exercises,
            )
        }
        return out
    }

    /* ---------------- 2. Training KPIs & Volume Bar Chart ----------------- */

    fun computeTrainingKpis(
        workouts: List<Workout>,
        period: StatsPeriod,
        sinceTs: Long,
        latestBodyWeightKg: Double?,
        today: LocalDate = LocalDate.now(),
    ): TrainingKpis {
        var workoutsCount = 0
        var workingSetsCount = 0
        var tonnageKg = 0.0
        var totalDurationMs = 0L

        val setsByDay = HashMap<String, Int>()
        val setsByMonth = HashMap<String, Int>()

        for (w in workouts) {
            val finishedIso = w.finishedAt ?: continue
            if (finishedIso.isBlank()) continue
            val startTs = Formatters.parseIsoMillis(w.startedAt)
            if (startTs < sinceTs) continue

            workoutsCount += 1
            val endTs = Formatters.parseIsoMillis(finishedIso)
            if (endTs > startTs) totalDurationMs += (endTs - startTs)

            val dKey = Formatters.dayKeyFromIso(w.startedAt)
            val mKey = dKey.take(7)

            for (set in w.workoutSets) {
                if (set.isWarmup || !set.isCompleted) continue
                val ex = set.exercise ?: continue
                val reps = set.reps ?: 0
                if (reps <= 0) continue

                workingSetsCount += 1
                setsByDay[dKey] = (setsByDay[dKey] ?: 0) + 1
                setsByMonth[mKey] = (setsByMonth[mKey] ?: 0) + 1
                tonnageKg += calculateSetTonnageKg(ex.loadUnit, set.loadValue, reps, latestBodyWeightKg)
            }
        }

        val volumeBars = ArrayList<BarDatum>()
        when (period) {
            StatsPeriod.WEEK_7D -> {
                for (i in 6 downTo 0) {
                    val d = today.minusDays(i.toLong())
                    volumeBars += BarDatum(
                        label = "%02d.%02d".format(d.dayOfMonth, d.monthValue),
                        value = (setsByDay[d.toString()] ?: 0).toDouble(),
                        highlight = i == 0,
                    )
                }
            }
            StatsPeriod.MONTH_30D -> {
                for (b in 9 downTo 0) {
                    val endOffset = b * 3
                    var sum = 0
                    val labelDate = today.minusDays(endOffset.toLong())
                    for (k in 0 until 3) {
                        val d = today.minusDays((endOffset + k).toLong())
                        sum += setsByDay[d.toString()] ?: 0
                    }
                    volumeBars += BarDatum(
                        label = "%02d.%02d".format(labelDate.dayOfMonth, labelDate.monthValue),
                        value = sum.toDouble(),
                        highlight = b == 0,
                    )
                }
            }
            StatsPeriod.YEAR_365D -> {
                val nowYm = YearMonth.from(today)
                for (m in 11 downTo 0) {
                    val ym = nowYm.minusMonths(m.toLong())
                    val mKey = "%04d-%02d".format(ym.year, ym.monthValue)
                    volumeBars += BarDatum(
                        label = Formatters.SHORT_MONTHS[ym.monthValue - 1],
                        value = (setsByMonth[mKey] ?: 0).toDouble(),
                        highlight = m == 0,
                    )
                }
            }
        }

        val avgMin = if (workoutsCount > 0) {
            (totalDurationMs.toDouble() / workoutsCount.toDouble() / 60_000.0).roundToInt()
        } else {
            0
        }

        return TrainingKpis(
            workoutsCount = workoutsCount,
            workingSetsCount = workingSetsCount,
            tonnageKg = tonnageKg.roundToInt(),
            avgDurationMin = avgMin,
            volumeBars = volumeBars,
        )
    }

    /* --------------- 3. Exercise Strength Progression (e1RM) -------------- */

    fun listPerformedExercises(workouts: List<Workout>): List<PerformedExerciseOption> {
        class Entry(val exercise: Exercise, var sets: Int, var lastAt: String)
        val map = LinkedHashMap<String, Entry>()

        for (w in workouts) {
            if (w.finishedAt.isNullOrBlank()) continue
            for (set in w.workoutSets) {
                if (set.isWarmup || !set.isCompleted) continue
                val ex = set.exercise ?: continue
                val existing = map[ex.id]
                if (existing != null) {
                    existing.sets += 1
                    if (w.startedAt > existing.lastAt) existing.lastAt = w.startedAt
                } else {
                    map[ex.id] = Entry(ex, 1, w.startedAt)
                }
            }
        }

        return map.values.map {
            PerformedExerciseOption(it.exercise, it.sets, it.lastAt)
        }.sortedWith(
            compareByDescending<PerformedExerciseOption> { it.totalWorkingSets }
                .thenByDescending { it.lastPerformedAt },
        )
    }

    fun computeExerciseProgression(
        workouts: List<Workout>,
        exercise: Exercise,
        sinceTs: Long,
        latestBodyWeightKg: Double?,
    ): ExerciseProgressionResult {
        val isPlates = exercise.loadUnit == LoadUnit.PLATES
        val unitLabel = if (isPlates) "szt." else "kg"
        val metricTitle = when {
            isPlates -> "Najwyższy ciężar stosu (szt.)"
            exercise.loadUnit == LoadUnit.BW_PLUS && latestBodyWeightKg != null ->
                "Szacowane e1RM z masą ciała (${Formatters.formatNumber(latestBodyWeightKg, 1)} kg)"
            else -> "Szacowane e1RM (wzór Epleya)"
        }

        var allTimeBestVal: Double? = null
        var allTimeBestDetail: String? = null
        val bySessionDate = LinkedHashMap<String, ExerciseProgressPoint>()

        val sortedAsc = workouts
            .filter { !it.finishedAt.isNullOrBlank() }
            .sortedBy { it.startedAt }

        for (w in sortedAsc) {
            val startTs = Formatters.parseIsoMillis(w.startedAt)
            val dKey = Formatters.dayKeyFromIso(w.startedAt)

            var sessionBestVal: Double? = null
            var sessionBestTieReps = 0
            var sessionBestDetail = ""

            for (set in w.workoutSets) {
                if (set.isWarmup || !set.isCompleted) continue
                if (set.exerciseId != exercise.id && set.exercise?.id != exercise.id) continue

                val reps = set.reps ?: 0
                val rawLoad = set.loadValue ?: 0.0
                if (reps <= 0) continue

                val metricVal = when (exercise.loadUnit) {
                    LoadUnit.PLATES -> {
                        if (rawLoad <= 0.0) continue
                        (rawLoad * 10.0).roundToLong() / 10.0
                    }
                    LoadUnit.BW_PLUS -> {
                        val totalW = (latestBodyWeightKg ?: 0.0) + max(0.0, rawLoad)
                        if (totalW <= 0.0) continue
                        calculateEpley1Rm(totalW, reps)
                    }
                    LoadUnit.KG -> {
                        if (rawLoad <= 0.0) continue
                        calculateEpley1Rm(rawLoad, reps)
                    }
                }

                val detail = "${Formatters.formatLoad(exercise.loadUnit, rawLoad)} × $reps"
                val beatsSession = sessionBestVal == null ||
                    metricVal > sessionBestVal ||
                    (metricVal == sessionBestVal && reps > sessionBestTieReps)

                if (beatsSession) {
                    sessionBestVal = metricVal
                    sessionBestTieReps = reps
                    sessionBestDetail = detail
                }

                if (allTimeBestVal == null || metricVal > allTimeBestVal) {
                    allTimeBestVal = metricVal
                    allTimeBestDetail = detail
                }
            }

            if (sessionBestVal != null && startTs >= sinceTs) {
                val prev = bySessionDate[dKey]
                if (prev == null || sessionBestVal >= prev.value) {
                    bySessionDate[dKey] = ExerciseProgressPoint(
                        date = dKey,
                        value = sessionBestVal,
                        detail = sessionBestDetail,
                    )
                }
            }
        }

        return ExerciseProgressionResult(
            points = bySessionDate.values.sortedBy { it.date },
            unitLabel = unitLabel,
            metricTitle = metricTitle,
            allTimePrValue = allTimeBestVal,
            allTimePrDetail = allTimeBestDetail,
        )
    }

    /* ---------------- 4. Diet Analytics & Weight Correlation -------------- */

    fun computeDietAnalytics(
        meals: List<Meal>,
        profile: UserProfile?,
        bodyMetrics: List<BodyMetric>,
        period: StatsPeriod,
        sinceTs: Long,
        today: LocalDate = LocalDate.now(),
    ): DietPeriodAnalytics {
        val targets = resolveMacroTargets(profile)
        val dailyTotals = HashMap<String, Pair<Double, Double>>() // kcal to protein

        for (meal in meals) {
            val ts = Formatters.parseIsoMillis(meal.eatenAt)
            if (ts < sinceTs) continue
            val k = Formatters.dayKeyFromIso(meal.eatenAt)
            val cur = dailyTotals[k] ?: (0.0 to 0.0)
            dailyTotals[k] = (cur.first + meal.kcal) to (cur.second + meal.protein)
        }

        val loggedEntries = dailyTotals.values.filter { it.first > 0.0 || it.second > 0.0 }
        val loggedDaysCount = loggedEntries.size
        val loggedDaysPct = min(100, ((loggedDaysCount.toDouble() / max(1, period.days)) * 100.0).roundToInt())

        val avgDailyKcal = if (loggedDaysCount > 0) {
            (loggedEntries.sumOf { it.first } / loggedDaysCount).roundToInt()
        } else {
            0
        }
        val avgDailyProtein = if (loggedDaysCount > 0) {
            (loggedEntries.sumOf { it.second } / loggedDaysCount).roundToInt()
        } else {
            0
        }

        val calorieBars = ArrayList<BarDatum>()
        when (period) {
            StatsPeriod.WEEK_7D -> {
                for (i in 6 downTo 0) {
                    val d = today.minusDays(i.toLong())
                    calorieBars += BarDatum(
                        label = "%02d.%02d".format(d.dayOfMonth, d.monthValue),
                        value = (dailyTotals[d.toString()]?.first ?: 0.0).roundToInt().toDouble(),
                        highlight = i == 0,
                    )
                }
            }
            StatsPeriod.MONTH_30D -> {
                for (b in 9 downTo 0) {
                    val endOffset = b * 3
                    var sum = 0.0
                    var count = 0
                    val labelDate = today.minusDays(endOffset.toLong())
                    for (k in 0 until 3) {
                        val d = today.minusDays((endOffset + k).toLong())
                        val dayVal = dailyTotals[d.toString()]?.first ?: 0.0
                        if (dayVal > 0.0) {
                            sum += dayVal
                            count += 1
                        }
                    }
                    calorieBars += BarDatum(
                        label = "%02d.%02d".format(labelDate.dayOfMonth, labelDate.monthValue),
                        value = if (count > 0) (sum / count).roundToInt().toDouble() else 0.0,
                        highlight = b == 0,
                    )
                }
            }
            StatsPeriod.YEAR_365D -> {
                val byMonth = HashMap<String, Pair<Double, Int>>()
                for ((dKey, pair) in dailyTotals) {
                    if (pair.first <= 0.0) continue
                    val mKey = dKey.take(7)
                    val cur = byMonth[mKey] ?: (0.0 to 0)
                    byMonth[mKey] = (cur.first + pair.first) to (cur.second + 1)
                }
                val nowYm = YearMonth.from(today)
                for (m in 11 downTo 0) {
                    val ym = nowYm.minusMonths(m.toLong())
                    val mKey = "%04d-%02d".format(ym.year, ym.monthValue)
                    val bucket = byMonth[mKey]
                    calorieBars += BarDatum(
                        label = Formatters.SHORT_MONTHS[ym.monthValue - 1],
                        value = if (bucket != null && bucket.second > 0) {
                            (bucket.first / bucket.second).roundToInt().toDouble()
                        } else {
                            0.0
                        },
                        highlight = m == 0,
                    )
                }
            }
        }

        val weightTrend = BodyMetricsCalculator.computeWeightTrend(bodyMetrics)
        val delta = BodyMetricsCalculator.computePeriodWeightDelta(weightTrend.series, sinceTs)

        return DietPeriodAnalytics(
            targets = targets,
            avgDailyKcal = avgDailyKcal,
            avgDailyProtein = avgDailyProtein,
            loggedDaysCount = loggedDaysCount,
            loggedDaysPct = loggedDaysPct,
            calorieBars = calorieBars,
            weightDeltaKg = delta?.deltaKg,
        )
    }

    /* --------------- 5. Weekly AI Coach Payload Aggregation --------------- */

    fun buildWeeklyCoachSummary(
        workouts: List<Workout>,
        meals: List<Meal>,
        bodyMetrics: List<BodyMetric>,
        profile: UserProfile?,
        today: LocalDate = LocalDate.now(),
    ): WeeklyCoachSummaryPayload {
        val zone = ZoneId.systemDefault()
        val weekStartDate = today.minusDays(6)
        val prevWeekStartDate = today.minusDays(13)
        val weekStartTs = weekStartDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val prevWeekStartTs = prevWeekStartDate.atStartOfDay(zone).toInstant().toEpochMilli()

        val weekStart = weekStartDate.toString()
        val weekEnd = today.toString()

        val snapshot = BodyMetricsCalculator.extractLatestBodySnapshot(bodyMetrics)
        val weightTrend = BodyMetricsCalculator.computeWeightTrend(bodyMetrics)
        val heightCm = BodyMetricsCalculator.resolveProfileHeightCm(profile)
        val sex = BodyMetricsCalculator.resolveProfileSex(profile)
        val whtr = BodyMetricsCalculator.calculateWhtr(snapshot.waistCm, heightCm)
        val navy = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = sex,
            heightCm = heightCm,
            waistCm = snapshot.waistCm,
            neckCm = snapshot.neckCm,
            hipsCm = snapshot.hipsCm,
        )

        val current7dKpis = computeTrainingKpis(
            workouts = workouts,
            period = StatsPeriod.WEEK_7D,
            sinceTs = weekStartTs,
            latestBodyWeightKg = snapshot.weightKg,
            today = today,
        )

        val prevWorkoutsOnly = workouts.filter { w ->
            if (w.finishedAt.isNullOrBlank()) return@filter false
            val ts = Formatters.parseIsoMillis(w.startedAt)
            ts in prevWeekStartTs until weekStartTs
        }
        val prev7dKpis = computeTrainingKpis(
            workouts = prevWorkoutsOnly,
            period = StatsPeriod.WEEK_7D,
            sinceTs = prevWeekStartTs,
            latestBodyWeightKg = snapshot.weightKg,
            today = weekStartDate.minusDays(1),
        )

        val heatmap7d = computeMuscleHeatmap(
            workouts = workouts,
            sinceTs = weekStartTs,
            periodDays = 7,
            latestBodyWeightKg = snapshot.weightKg,
        )

        val targets = resolveMacroTargets(profile)
        val dailyDiet = HashMap<String, MacroTotals>()
        for (meal in meals) {
            val ts = Formatters.parseIsoMillis(meal.eatenAt)
            if (ts < weekStartTs) continue
            val k = Formatters.dayKeyFromIso(meal.eatenAt)
            val cur = dailyDiet[k] ?: MacroTotals()
            dailyDiet[k] = MacroTotals(
                kcal = cur.kcal + meal.kcal,
                protein = cur.protein + meal.protein,
                carbs = cur.carbs + meal.carbs,
                fat = cur.fat + meal.fat,
            )
        }
        val loggedDietDays = dailyDiet.values.filter { it.kcal > 0.0 }

        val waistEntries = bodyMetrics
            .filter { it.waistCm != null }
            .sortedBy { it.effectiveDate }
        val waistDeltaCm: Double? = if (waistEntries.size >= 2) {
            val diff = (waistEntries.last().waistCm ?: 0.0) - (waistEntries[waistEntries.size - 2].waistCm ?: 0.0)
            (diff * 10.0).roundToLong() / 10.0
        } else {
            null
        }

        val summaryObj = buildJsonObject {
            put(
                "period",
                buildJsonObject {
                    put("week_start", weekStart)
                    put("week_end", weekEnd)
                },
            )
            put("weekly_workout_goal", profile?.weeklyWorkoutGoal ?: 3)
            put(
                "training_last_7_days",
                buildJsonObject {
                    put("workouts_completed", current7dKpis.workoutsCount)
                    put("working_sets", current7dKpis.workingSetsCount)
                    put("tonnage_kg", current7dKpis.tonnageKg)
                    put("avg_duration_min", current7dKpis.avgDurationMin)
                },
            )
            put(
                "training_previous_7_days",
                buildJsonObject {
                    put("workouts_completed", prev7dKpis.workoutsCount)
                    put("working_sets", prev7dKpis.workingSetsCount)
                    put("tonnage_kg", prev7dKpis.tonnageKg)
                },
            )
            put(
                "muscle_volume_last_7_days",
                buildJsonArray {
                    for (m in heatmap7d.values) {
                        add(
                            buildJsonObject {
                                put("muscle", m.label)
                                put("muscle_id", m.muscleId)
                                put("effective_sets", m.effectiveSets)
                                put("direct_sets", m.primarySets)
                            },
                        )
                    }
                },
            )
            put(
                "nutrition_last_7_days",
                buildJsonObject {
                    put("logged_days_out_of_7", loggedDietDays.size)
                    put(
                        "daily_targets",
                        buildJsonObject {
                            put("kcal", targets.kcal.roundToInt())
                            put("protein", targets.protein.roundToInt())
                            put("carbs", targets.carbs.roundToInt())
                            put("fat", targets.fat.roundToInt())
                        },
                    )
                    if (loggedDietDays.isNotEmpty()) {
                        val n = loggedDietDays.size.toDouble()
                        put(
                            "average_eaten_on_logged_days",
                            buildJsonObject {
                                put("kcal", (loggedDietDays.sumOf { it.kcal } / n).roundToInt())
                                put("protein_g", roundMacro(loggedDietDays.sumOf { it.protein } / n))
                                put("carbs_g", roundMacro(loggedDietDays.sumOf { it.carbs } / n))
                                put("fat_g", roundMacro(loggedDietDays.sumOf { it.fat } / n))
                            },
                        )
                    } else {
                        put("average_eaten_on_logged_days", JsonNull)
                    }
                },
            )
            put(
                "body_metrics",
                buildJsonObject {
                    put("latest_weight_kg", weightTrend.latestWeightKg?.let { JsonPrimitive(it) } ?: JsonNull)
                    put("moving_avg_7d_kg", weightTrend.currentAvg7d?.let { JsonPrimitive(it) } ?: JsonNull)
                    put("weekly_weight_trend_kg", weightTrend.weeklyDeltaKg?.let { JsonPrimitive(it) } ?: JsonNull)
                    put("latest_waist_cm", snapshot.waistCm?.let { JsonPrimitive(it) } ?: JsonNull)
                    put("recent_waist_change_cm", waistDeltaCm?.let { JsonPrimitive(it) } ?: JsonNull)
                    put("whtr", whtr?.value?.let { JsonPrimitive(it) } ?: JsonNull)
                    val bf = (navy as? NavyBfCalculation.Success)?.bodyFatPct
                    put("us_navy_body_fat_pct", bf?.let { JsonPrimitive(it) } ?: JsonNull)
                },
            )
        }

        return WeeklyCoachSummaryPayload(
            weekStart = weekStart,
            weekEnd = weekEnd,
            summary = summaryObj,
        )
    }
}
