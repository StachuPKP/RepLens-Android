package com.local.replens

import com.local.replens.data.model.Exercise
import com.local.replens.data.model.LoadUnit
import com.local.replens.data.model.Workout
import com.local.replens.data.model.WorkoutSet
import com.local.replens.domain.AnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class AnalyticsEngineTest {

    @Test
    fun `calculateEpley1Rm returns exact weight for 1 rep and Epley estimate for multiple reps`() {
        assertEquals(120.0, AnalyticsEngine.calculateEpley1Rm(120.0, 1), 1e-6)
        // 100 * (1 + 6/30) = 120.0
        assertEquals(120.0, AnalyticsEngine.calculateEpley1Rm(100.0, 6), 1e-6)
        assertEquals(0.0, AnalyticsEngine.calculateEpley1Rm(0.0, 10), 1e-6)
    }

    @Test
    fun `calculateSetTonnageKg unifies kg and bw_plus with body weight while excluding plates`() {
        assertEquals(800.0, AnalyticsEngine.calculateSetTonnageKg(LoadUnit.KG, 80.0, 10, 82.0), 1e-6)
        // Pull-ups: 80 kg bodyweight + 15 kg belt x 6 reps = 570 kg
        assertEquals(570.0, AnalyticsEngine.calculateSetTonnageKg(LoadUnit.BW_PLUS, 15.0, 6, 80.0), 1e-6)
        // Bodyweight only (0 added kg) x 10 reps at 80 kg = 800 kg
        assertEquals(800.0, AnalyticsEngine.calculateSetTonnageKg(LoadUnit.BW_PLUS, 0.0, 10, 80.0), 1e-6)
        // Plates stack units are never summed into kg tonnage
        assertEquals(0.0, AnalyticsEngine.calculateSetTonnageKg(LoadUnit.PLATES, 8.5, 12, 80.0), 1e-6)
    }

    @Test
    fun `computeMuscleHeatmap weights primary muscles 1_0 and secondary muscles 0_5 while skipping warmups`() {
        val bench = Exercise(
            id = "ex-bench",
            name = "Wyciskanie sztangi na ławce płaskiej",
            loadUnit = LoadUnit.KG,
            primaryMuscles = listOf("chest"),
            secondaryMuscles = listOf("front_delts", "triceps"),
        )
        val workout = Workout(
            id = "w-1",
            startedAt = "2026-12-29T17:00:00Z",
            finishedAt = "2026-12-29T18:00:00Z",
            workoutSets = listOf(
                WorkoutSet(id = "s1", exerciseId = bench.id, loadValue = 60.0, reps = 10, isWarmup = true, isCompleted = true, exercise = bench),
                WorkoutSet(id = "s2", exerciseId = bench.id, loadValue = 100.0, reps = 8, isWarmup = false, isCompleted = true, exercise = bench),
                WorkoutSet(id = "s3", exerciseId = bench.id, loadValue = 100.0, reps = 7, isWarmup = false, isCompleted = true, exercise = bench),
                WorkoutSet(id = "s4", exerciseId = bench.id, loadValue = 100.0, reps = 6, isWarmup = false, isCompleted = true, exercise = bench),
            ),
        )

        val heatmap = AnalyticsEngine.computeMuscleHeatmap(
            workouts = listOf(workout),
            sinceTs = 0L,
            periodDays = 7,
            latestBodyWeightKg = 80.0,
        )

        val chest = heatmap.getValue("chest")
        assertEquals(3, chest.primarySets)
        assertEquals(0, chest.secondarySets)
        assertEquals(3.0, chest.effectiveSets, 1e-6)
        assertEquals(2100, chest.tonnageKg) // 100 * (8 + 7 + 6)

        val triceps = heatmap.getValue("triceps")
        assertEquals(0, triceps.primarySets)
        assertEquals(3, triceps.secondarySets)
        assertEquals(1.5, triceps.effectiveSets, 1e-6)
        assertEquals(1050, triceps.tonnageKg) // 0.5 weight
    }
}
