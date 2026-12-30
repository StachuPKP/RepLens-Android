package com.local.replens.domain

import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.UserProfile
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.roundToLong

enum class BadgeTone { NEUTRAL, ACCENT, WARNING }

data class WeightSeriesPoint(
    val date: String,
    val timestamp: Long,
    val weightKg: Double,
    val movingAvg7d: Double,
)

data class WeightTrendSummary(
    val series: List<WeightSeriesPoint>,
    val latestWeightKg: Double?,
    val latestDate: String?,
    val currentAvg7d: Double?,
    val weeklyDeltaKg: Double?,
)

data class PeriodWeightDelta(
    val startAvg: Double,
    val endAvg: Double,
    val deltaKg: Double,
)

data class LatestBodySnapshot(
    val weightKg: Double?,
    val waistCm: Double?,
    val neckCm: Double?,
    val hipsCm: Double?,
    val chestCm: Double?,
    val bicepCm: Double?,
    val thighCm: Double?,
)

data class WhtrResult(
    val value: Double,
    val zoneLabel: String,
    val tone: BadgeTone,
)

sealed class NavyBfCalculation {
    data class Success(val bodyFatPct: Double) : NavyBfCalculation()
    data class Missing(
        val reason: MissingReason,
        val hint: String,
    ) : NavyBfCalculation()

    enum class MissingReason {
        PROFILE_HEIGHT,
        CIRCUMFERENCES,
        HIPS,
        INVALID_GEOMETRY,
    }
}

data class FfmiResult(
    val lbmKg: Double,
    val ffmi: Double,
    val normalizedFfmi: Double,
    val categoryLabel: String,
)

object BodyMetricsCalculator {

    private const val DAY_MS = 86_400_000L

    fun resolveProfileSex(profile: UserProfile?): BiologicalSex {
        if (profile?.sex.equals("female", ignoreCase = true) ||
            profile?.gender.equals("female", ignoreCase = true)
        ) {
            return BiologicalSex.FEMALE
        }
        return BiologicalSex.MALE
    }

    fun resolveProfileHeightCm(profile: UserProfile?): Double? {
        val h = profile?.heightCm ?: return null
        return h.takeIf { it.isFinite() && it in 80.0..260.0 }
    }

    private fun parseLocalNoonMillis(yyyyMmDd: String): Long =
        runCatching {
            LocalDate.parse(yyyyMmDd.take(10))
                .atTime(12, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrElse { System.currentTimeMillis() }

    private fun round1(v: Double): Double = (v * 10.0).roundToLong() / 10.0
    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0
    private fun round3(v: Double): Double = (v * 1000.0).roundToLong() / 1000.0

    fun computeWeightTrend(entries: List<BodyMetric>): WeightTrendSummary {
        val byDate = HashMap<String, Pair<Double, String>>()
        for (entry in entries) {
            val w = entry.weightKg
            if (w == null || !w.isFinite() || w <= 0.0) continue
            val d = entry.effectiveDate
            if (d.isBlank()) continue
            val existing = byDate[d]
            if (existing == null || entry.createdAt >= existing.second) {
                byDate[d] = w to entry.createdAt
            }
        }

        val sortedDates = byDate.keys.sorted()
        if (sortedDates.isEmpty()) {
            return WeightTrendSummary(
                series = emptyList(),
                latestWeightKg = null,
                latestDate = null,
                currentAvg7d = null,
                weeklyDeltaKg = null,
            )
        }

        data class RawPt(val date: String, val ts: Long, val w: Double)
        val rawPoints = sortedDates.map { d ->
            RawPt(d, parseLocalNoonMillis(d), byDate.getValue(d).first)
        }

        val series = rawPoints.mapIndexed { idx, pt ->
            val windowStart = pt.ts - 6L * DAY_MS
            var sum = 0.0
            var count = 0
            for (j in idx downTo 0) {
                if (rawPoints[j].ts < windowStart) break
                sum += rawPoints[j].w
                count += 1
            }
            val avg = if (count > 0) round2(sum / count) else pt.w
            WeightSeriesPoint(
                date = pt.date,
                timestamp = pt.ts,
                weightKg = pt.w,
                movingAvg7d = avg,
            )
        }

        val last = series.last()
        var weeklyDelta: Double? = null
        if (series.size >= 2) {
            val targetTs = last.timestamp - 7L * DAY_MS
            var bestCandidate: WeightSeriesPoint? = null
            var bestDiff = Long.MAX_VALUE
            for (i in series.size - 2 downTo 0) {
                val candidate = series[i]
                val daysBack = (last.timestamp - candidate.timestamp).toDouble() / DAY_MS.toDouble()
                if (daysBack < 2.0) continue
                val diff = abs(candidate.timestamp - targetTs)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestCandidate = candidate
                }
            }
            if (bestCandidate != null) {
                val daysSpan = max(1.0, (last.timestamp - bestCandidate.timestamp).toDouble() / DAY_MS.toDouble())
                val normalized = ((last.movingAvg7d - bestCandidate.movingAvg7d) / daysSpan) * 7.0
                if (normalized.isFinite()) {
                    weeklyDelta = round2(normalized)
                }
            }
        }

        return WeightTrendSummary(
            series = series,
            latestWeightKg = last.weightKg,
            latestDate = last.date,
            currentAvg7d = last.movingAvg7d,
            weeklyDeltaKg = weeklyDelta,
        )
    }

    fun computePeriodWeightDelta(series: List<WeightSeriesPoint>, sinceTs: Long): PeriodWeightDelta? {
        val inWindow = series.filter { it.timestamp >= sinceTs }
        if (inWindow.size < 2) return null
        val first = inWindow.first()
        val last = inWindow.last()
        return PeriodWeightDelta(
            startAvg = first.movingAvg7d,
            endAvg = last.movingAvg7d,
            deltaKg = round2(last.movingAvg7d - first.movingAvg7d),
        )
    }

    fun extractLatestBodySnapshot(entries: List<BodyMetric>): LatestBodySnapshot {
        val sortedDesc = entries.sortedWith(
            compareByDescending<BodyMetric> { it.effectiveDate }
                .thenByDescending { it.createdAt },
        )

        fun pick(selector: (BodyMetric) -> Double?): Double? {
            for (row in sortedDesc) {
                val v = selector(row)
                if (v != null && v.isFinite() && v > 0.0) return v
            }
            return null
        }

        return LatestBodySnapshot(
            weightKg = pick { it.weightKg },
            waistCm = pick { it.waistCm },
            neckCm = pick { it.neckCm },
            hipsCm = pick { it.hipsCm },
            chestCm = pick { it.chestCm },
            bicepCm = pick { it.effectiveBicepCm },
            thighCm = pick { it.thighCm },
        )
    }

    fun calculateWhtr(waistCm: Double?, heightCm: Double?): WhtrResult? {
        if (waistCm == null || heightCm == null || waistCm <= 20.0 || heightCm <= 80.0) return null
        val ratio = waistCm / heightCm
        if (!ratio.isFinite() || ratio <= 0.0) return null
        val value = round3(ratio)
        return when {
            value < 0.43 -> WhtrResult(value, "Szczupła (<0,43)", BadgeTone.NEUTRAL)
            value <= 0.50 -> WhtrResult(value, "Optymalnie (0,43–0,50)", BadgeTone.ACCENT)
            value <= 0.58 -> WhtrResult(value, "Podwyższone (0,50–0,58)", BadgeTone.WARNING)
            else -> WhtrResult(value, "Wysokie (>0,58)", BadgeTone.WARNING)
        }
    }

    fun calculateUsNavyBodyFat(
        sex: BiologicalSex,
        heightCm: Double?,
        waistCm: Double?,
        neckCm: Double?,
        hipsCm: Double?,
    ): NavyBfCalculation {
        if (heightCm == null || heightCm < 80.0) {
            return NavyBfCalculation.Missing(
                NavyBfCalculation.MissingReason.PROFILE_HEIGHT,
                "Uzupełnij wzrost (cm) w parametrach profilu, aby wyliczyć US Navy BF% i FFMI.",
            )
        }
        if (waistCm == null || neckCm == null) {
            return NavyBfCalculation.Missing(
                NavyBfCalculation.MissingReason.CIRCUMFERENCES,
                "Dodaj pomiar obwodu talii oraz szyi, aby odblokować estymację BF%, LBM i FFMI.",
            )
        }

        if (sex == BiologicalSex.FEMALE) {
            if (hipsCm == null) {
                return NavyBfCalculation.Missing(
                    NavyBfCalculation.MissingReason.HIPS,
                    "Dla kobiet wzór US Navy wymaga również pomiaru obwodu bioder (cm).",
                )
            }
            val diff = waistCm + hipsCm - neckCm
            if (diff <= 5.0) {
                return NavyBfCalculation.Missing(
                    NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                    "Sprawdź obwody: suma talii i bioder musi być wyraźnie większa od obwodu szyi.",
                )
            }
            val denom = 1.29579 - 0.35004 * log10(diff) + 0.221 * log10(heightCm)
            if (denom <= 0.0) {
                return NavyBfCalculation.Missing(
                    NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                    "Sprawdź poprawność wpisanych obwodów.",
                )
            }
            val bf = 495.0 / denom - 450.0
            if (!bf.isFinite() || bf < 3.0 || bf > 70.0) {
                return NavyBfCalculation.Missing(
                    NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                    "Wpisane obwody dają wynik poza skalą (3–70%).",
                )
            }
            return NavyBfCalculation.Success(round1(bf))
        }

        // Male formula
        val diff = waistCm - neckCm
        if (diff <= 2.0) {
            return NavyBfCalculation.Missing(
                NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                "Obwód talii musi być większy od obwodu szyi o co najmniej 2 cm.",
            )
        }
        val denom = 1.0324 - 0.19077 * log10(diff) + 0.15456 * log10(heightCm)
        if (denom <= 0.0) {
            return NavyBfCalculation.Missing(
                NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                "Sprawdź poprawność wpisanych obwodów.",
            )
        }
        val bf = 495.0 / denom - 450.0
        if (!bf.isFinite() || bf < 2.0 || bf > 65.0) {
            return NavyBfCalculation.Missing(
                NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
                "Wpisane obwody dają wynik poza skalą (2–65%).",
            )
        }
        return NavyBfCalculation.Success(round1(bf))
    }

    fun calculateLbmAndFfmi(
        weightKg: Double?,
        heightCm: Double?,
        bodyFatPct: Double?,
        sex: BiologicalSex,
    ): FfmiResult? {
        if (weightKg == null || heightCm == null || bodyFatPct == null) return null
        if (weightKg <= 20.0 || heightCm <= 80.0 || bodyFatPct <= 0.0 || bodyFatPct >= 75.0) return null

        val heightM = heightCm / 100.0
        val lbm = weightKg * (1.0 - bodyFatPct / 100.0)
        val rawFfmi = lbm / (heightM * heightM)
        val normalized = rawFfmi + 6.1 * (1.8 - heightM)

        if (!lbm.isFinite() || !rawFfmi.isFinite() || !normalized.isFinite()) return null

        val category = if (sex == BiologicalSex.FEMALE) {
            when {
                normalized < 15.0 -> "Początkujący poziom masy mięśniowej"
                normalized < 17.0 -> "Wysportowana sylwetka"
                normalized < 19.0 -> "Zaawansowana sylwetka siłowa"
                else -> "Poziom atletyczny / wyczynowy"
            }
        } else {
            when {
                normalized < 19.0 -> "Bazowy poziom masy mięśniowej"
                normalized < 21.0 -> "Wysportowana sylwetka"
                normalized < 23.0 -> "Zaawansowana sylwetka siłowa"
                else -> "Poziom bardzo wysoki / atletyczny"
            }
        }

        return FfmiResult(
            lbmKg = round1(lbm),
            ffmi = round1(rawFfmi),
            normalizedFfmi = round1(normalized),
            categoryLabel = category,
        )
    }
}
