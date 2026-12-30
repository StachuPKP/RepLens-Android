package com.local.replens

import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.BodyMetric
import com.local.replens.domain.BadgeTone
import com.local.replens.domain.BodyMetricsCalculator
import com.local.replens.domain.NavyBfCalculation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyMetricsCalculatorTest {

    @Test
    fun `computeWeightTrend calculates 7-day moving average and weekly delta`() {
        val entries = listOf(
            BodyMetric(id = "1", measuredDate = "2026-12-20", weightKg = 80.0, createdAt = "2026-12-20T08:00:00Z"),
            BodyMetric(id = "2", measuredDate = "2026-12-23", weightKg = 80.6, createdAt = "2026-12-23T08:00:00Z"),
            BodyMetric(id = "3", measuredDate = "2026-12-27", weightKg = 81.2, createdAt = "2026-12-27T08:00:00Z"),
        )

        val trend = BodyMetricsCalculator.computeWeightTrend(entries)
        assertEquals(3, trend.series.size)
        assertEquals(81.2, trend.latestWeightKg ?: 0.0, 1e-6)
        // Last point window [Dec 21..Dec 27] includes Dec 23 (80.6) & Dec 27 (81.2) -> avg 80.9
        assertEquals(80.9, trend.currentAvg7d ?: 0.0, 1e-6)
        assertNotNull(trend.weeklyDeltaKg)
        assertTrue((trend.weeklyDeltaKg ?: 0.0) > 0.0)
    }

    @Test
    fun `calculateWhtr classifies zones accurately`() {
        val optimal = BodyMetricsCalculator.calculateWhtr(waistCm = 82.0, heightCm = 180.0)
        assertNotNull(optimal)
        assertEquals(0.456, optimal!!.value, 1e-3)
        assertEquals(BadgeTone.ACCENT, optimal.tone)

        val elevated = BodyMetricsCalculator.calculateWhtr(waistCm = 96.0, heightCm = 180.0)
        assertNotNull(elevated)
        assertEquals(BadgeTone.WARNING, elevated!!.tone)
    }

    @Test
    fun `calculateUsNavyBodyFat handles male, female and invalid log10 geometry safely`() {
        val male = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = BiologicalSex.MALE,
            heightCm = 180.0,
            waistCm = 84.0,
            neckCm = 40.0,
            hipsCm = null,
        )
        assertTrue(male is NavyBfCalculation.Success)
        val maleBf = (male as NavyBfCalculation.Success).bodyFatPct
        assertTrue(maleBf in 12.0..18.0)

        val femaleMissingHips = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = BiologicalSex.FEMALE,
            heightCm = 168.0,
            waistCm = 70.0,
            neckCm = 33.0,
            hipsCm = null,
        )
        assertTrue(femaleMissingHips is NavyBfCalculation.Missing)
        assertEquals(
            NavyBfCalculation.MissingReason.HIPS,
            (femaleMissingHips as NavyBfCalculation.Missing).reason,
        )

        val invalidGeom = BodyMetricsCalculator.calculateUsNavyBodyFat(
            sex = BiologicalSex.MALE,
            heightCm = 180.0,
            waistCm = 38.0,
            neckCm = 40.0,
            hipsCm = null,
        )
        assertTrue(invalidGeom is NavyBfCalculation.Missing)
        assertEquals(
            NavyBfCalculation.MissingReason.INVALID_GEOMETRY,
            (invalidGeom as NavyBfCalculation.Missing).reason,
        )
    }

    @Test
    fun `calculateLbmAndFfmi computes LBM and height-normalized FFMI`() {
        val res = BodyMetricsCalculator.calculateLbmAndFfmi(
            weightKg = 82.0,
            heightCm = 180.0,
            bodyFatPct = 15.0,
            sex = BiologicalSex.MALE,
        )
        assertNotNull(res)
        assertEquals(69.7, res!!.lbmKg, 0.1)
        // At 180 cm (1.8 m), normalized FFMI == raw FFMI == 69.7 / 3.24 = 21.5
        assertEquals(21.5, res.ffmi, 0.1)
        assertEquals(21.5, res.normalizedFfmi, 0.1)
    }
}
