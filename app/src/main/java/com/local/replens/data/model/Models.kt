package com.local.replens.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class LoadUnit {
    @SerialName("kg")
    KG,

    @SerialName("plates")
    PLATES,

    @SerialName("bw_plus")
    BW_PLUS,
}

@Serializable
enum class MealSource {
    @SerialName("ai_photo")
    AI_PHOTO,

    @SerialName("ai_suggestion")
    AI_SUGGESTION,

    @SerialName("barcode")
    BARCODE,

    @SerialName("favorite")
    FAVORITE,

    @SerialName("manual")
    MANUAL,
}

@Serializable
enum class BiologicalSex {
    @SerialName("male")
    MALE,

    @SerialName("female")
    FEMALE;

    val dbValue: String get() = if (this == FEMALE) "female" else "male"

    companion object {
        fun fromRaw(raw: String?): BiologicalSex =
            if (raw.equals("female", ignoreCase = true)) FEMALE else MALE
    }
}

@Serializable
enum class AiConfidence {
    @SerialName("low")
    LOW,

    @SerialName("medium")
    MEDIUM,

    @SerialName("high")
    HIGH,
}

/* ------------------------------ User Profile ------------------------------ */

@Serializable
data class DietaryPreferences(
    @SerialName("disliked_foods")
    val dislikedFoods: List<String> = emptyList(),
    @SerialName("allergies")
    val allergies: List<String> = emptyList(),
    @SerialName("kitchen_equipment")
    val kitchenEquipment: List<String> = emptyList(),
    @SerialName("diet_notes")
    val dietNotes: String = "",
)

@Serializable
data class UserProfile(
    @SerialName("user_id")
    val userId: String,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("height_cm")
    val heightCm: Double? = null,
    @SerialName("sex")
    val sex: String? = "male",
    @SerialName("birth_year")
    val birthYear: Int? = null,
    @SerialName("birth_date")
    val birthDate: String? = null,
    @SerialName("gender")
    val gender: String? = null,
    @SerialName("kcal_target")
    val kcalTarget: Int? = null,
    @SerialName("protein_target")
    val proteinTarget: Int? = null,
    @SerialName("carbs_target")
    val carbsTarget: Int? = null,
    @SerialName("fat_target")
    val fatTarget: Int? = null,
    @SerialName("weekly_workout_goal")
    val weeklyWorkoutGoal: Int = 3,
    @SerialName("dietary_preferences")
    val dietaryPreferences: DietaryPreferences = DietaryPreferences(),
)

/* ------------------------------- Exercises -------------------------------- */

@Serializable
data class Exercise(
    val id: String = "",
    @SerialName("user_id")
    val userId: String? = null,
    val name: String,
    @SerialName("load_unit")
    val loadUnit: LoadUnit = LoadUnit.KG,
    @SerialName("primary_muscles")
    val primaryMuscles: List<String> = emptyList(),
    @SerialName("secondary_muscles")
    val secondaryMuscles: List<String> = emptyList(),
    @SerialName("equipment_note")
    val equipmentNote: String? = null,
    @SerialName("is_custom")
    val isCustom: Boolean = false,
)

@Serializable
data class ExerciseUpsertDto(
    @SerialName("user_id")
    val userId: String,
    val name: String,
    @SerialName("load_unit")
    val loadUnit: LoadUnit,
    @SerialName("primary_muscles")
    val primaryMuscles: List<String>,
    @SerialName("secondary_muscles")
    val secondaryMuscles: List<String>,
    @SerialName("equipment_note")
    val equipmentNote: String?,
    @SerialName("is_custom")
    val isCustom: Boolean = true,
)

/* --------------------------- Workout Templates ---------------------------- */

@Serializable
data class TemplateExerciseDto(
    val id: String = "",
    @SerialName("template_id")
    val templateId: String = "",
    @SerialName("exercise_id")
    val exerciseId: String = "",
    val position: Int = 0,
    @SerialName("target_sets")
    val targetSets: Int = 3,
    @SerialName("target_reps_min")
    val targetRepsMin: Int? = null,
    @SerialName("target_reps_max")
    val targetRepsMax: Int? = null,
    @SerialName("rest_seconds")
    val restSeconds: Int? = null,
    val notes: String? = null,
    val exercise: Exercise? = null,
)

@Serializable
data class WorkoutTemplate(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    val name: String,
    val notes: String? = null,
    @SerialName("sort_order")
    val sortOrder: Int = 0,
    @SerialName("created_at")
    val createdAt: String = "",
    @SerialName("updated_at")
    val updatedAt: String = "",
    @SerialName("template_exercises")
    val templateExercises: List<TemplateExerciseDto> = emptyList(),
)

@Serializable
data class WorkoutTemplateInsertDto(
    @SerialName("user_id")
    val userId: String,
    val name: String,
    val notes: String? = null,
    @SerialName("sort_order")
    val sortOrder: Int = 0,
)

@Serializable
data class TemplateExerciseInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("template_id")
    val templateId: String,
    @SerialName("exercise_id")
    val exerciseId: String,
    val position: Int,
    @SerialName("target_sets")
    val targetSets: Int,
    @SerialName("target_reps_min")
    val targetRepsMin: Int? = null,
    @SerialName("target_reps_max")
    val targetRepsMax: Int? = null,
    @SerialName("rest_seconds")
    val restSeconds: Int? = null,
)

/* -------------------------- Workouts & Sets ------------------------------- */

@Serializable
data class WorkoutSet(
    val id: String = "",
    @SerialName("workout_id")
    val workoutId: String = "",
    @SerialName("exercise_id")
    val exerciseId: String = "",
    @SerialName("exercise_order")
    val exerciseOrder: Int = 0,
    @SerialName("set_order")
    val setOrder: Int = 1,
    @SerialName("load_value")
    val loadValue: Double? = null,
    val reps: Int? = null,
    val rir: Int? = null,
    @SerialName("is_warmup")
    val isWarmup: Boolean = false,
    @SerialName("is_completed")
    val isCompleted: Boolean = false,
    val exercise: Exercise? = null,
)

@Serializable
data class Workout(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("template_id")
    val templateId: String? = null,
    val name: String = "Trening",
    @SerialName("started_at")
    val startedAt: String = "",
    @SerialName("finished_at")
    val finishedAt: String? = null,
    val notes: String? = null,
    @SerialName("workout_sets")
    val workoutSets: List<WorkoutSet> = emptyList(),
)

@Serializable
data class WorkoutInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("template_id")
    val templateId: String? = null,
    val name: String,
    @SerialName("started_at")
    val startedAt: String,
    @SerialName("finished_at")
    val finishedAt: String,
    val notes: String? = null,
)

@Serializable
data class WorkoutSetInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("workout_id")
    val workoutId: String,
    @SerialName("exercise_id")
    val exerciseId: String,
    @SerialName("exercise_order")
    val exerciseOrder: Int,
    @SerialName("set_order")
    val setOrder: Int,
    @SerialName("load_value")
    val loadValue: Double?,
    val reps: Int?,
    val rir: Int?,
    @SerialName("is_warmup")
    val isWarmup: Boolean,
    @SerialName("is_completed")
    val isCompleted: Boolean = true,
)

/** Ghost Data row returned by `get_previous_sets` RPC. */
@Serializable
data class PreviousSet(
    @SerialName("exercise_id")
    val exerciseId: String,
    @SerialName("workout_id")
    val workoutId: String,
    @SerialName("finished_at")
    val finishedAt: String,
    @SerialName("set_order")
    val setOrder: Int,
    @SerialName("load_value")
    val loadValue: Double? = null,
    val reps: Int? = null,
    val rir: Int? = null,
    @SerialName("is_warmup")
    val isWarmup: Boolean = false,
)

/* ------------------------ Active Workout (Offline) ------------------------ */

@Serializable
data class ActiveSet(
    val key: String,
    val load: String = "",
    val reps: String = "",
    val rir: String = "",
    val isWarmup: Boolean = false,
    val isCompleted: Boolean = false,
)

@Serializable
data class ActiveExercise(
    val key: String,
    val exercise: Exercise,
    val sets: List<ActiveSet>,
    val targetRepsMin: Int? = null,
    val targetRepsMax: Int? = null,
    val restSeconds: Int? = null,
)

@Serializable
data class ActiveWorkout(
    val version: Int = 1,
    val userId: String,
    val name: String,
    val templateId: String? = null,
    val startedAt: String,
    val notes: String = "",
    val exercises: List<ActiveExercise> = emptyList(),
)

@Serializable
data class RestTimerState(
    val endsAt: Long,
    val duration: Int,
)

/* --------------------------- Nutrition & Gemini --------------------------- */

@Serializable
data class MacroTotals(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
)

@Serializable
data class MealItem(
    val name: String,
    @SerialName("estimated_grams")
    val estimatedGrams: Double = 0.0,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
)

@Serializable
data class Meal(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("eaten_at")
    val eatenAt: String = "",
    val name: String,
    val source: MealSource = MealSource.MANUAL,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val items: List<MealItem>? = null,
    @SerialName("raw_input")
    val rawInput: String? = null,
    @SerialName("ai_notes")
    val aiNotes: String? = null,
    val confidence: AiConfidence? = null,
    val barcode: String? = null,
    @SerialName("photo_path")
    val photoPath: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
)

@Serializable
data class MealInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("eaten_at")
    val eatenAt: String,
    val name: String,
    val source: MealSource,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val items: List<MealItem>? = null,
    @SerialName("raw_input")
    val rawInput: String? = null,
    @SerialName("ai_notes")
    val aiNotes: String? = null,
    val confidence: AiConfidence? = null,
    val barcode: String? = null,
    @SerialName("photo_path")
    val photoPath: String? = null,
)

@Serializable
data class FavoriteMeal(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    val name: String,
    val source: MealSource = MealSource.FAVORITE,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val items: List<MealItem>? = null,
    @SerialName("raw_input")
    val rawInput: String? = null,
    @SerialName("ai_notes")
    val aiNotes: String? = null,
    @SerialName("use_count")
    val useCount: Int = 0,
    @SerialName("last_used_at")
    val lastUsedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
)

@Serializable
data class FavoriteMealInsertDto(
    @SerialName("user_id")
    val userId: String,
    val name: String,
    val source: MealSource = MealSource.FAVORITE,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val items: List<MealItem>? = null,
    @SerialName("raw_input")
    val rawInput: String? = null,
    @SerialName("ai_notes")
    val aiNotes: String? = null,
)

@Serializable
data class AiAnalyzedMeal(
    @SerialName("meal_name")
    val mealName: String,
    val items: List<MealItem> = emptyList(),
    val total: MacroTotals,
    val confidence: AiConfidence = AiConfidence.MEDIUM,
    val notes: String = "",
)

@Serializable
data class AiMealSuggestion(
    val name: String,
    @SerialName("prep_time_min")
    val prepTimeMin: Int = 15,
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    @SerialName("why_it_fits")
    val whyItFits: String = "",
)

data class OpenFoodFactsProduct(
    val barcode: String,
    val name: String,
    val brand: String?,
    val per100g: MacroTotals,
    val servingGrams: Int?,
    val servingLabel: String?,
)

/* ------------------------ Body Metrics & Weekly AI ------------------------ */

@Serializable
data class BodyMetric(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("measured_date")
    val measuredDate: String = "",
    @SerialName("measured_at")
    val measuredAt: String? = null,
    @SerialName("weight_kg")
    val weightKg: Double? = null,
    @SerialName("neck_cm")
    val neckCm: Double? = null,
    @SerialName("waist_cm")
    val waistCm: Double? = null,
    @SerialName("hips_cm")
    val hipsCm: Double? = null,
    @SerialName("chest_cm")
    val chestCm: Double? = null,
    @SerialName("bicep_cm")
    val bicepCm: Double? = null,
    @SerialName("biceps_cm")
    val bicepsCm: Double? = null,
    @SerialName("thigh_cm")
    val thighCm: Double? = null,
    val notes: String? = null,
    @SerialName("created_at")
    val createdAt: String = "",
) {
    val effectiveDate: String
        get() = (measuredDate.ifBlank { measuredAt ?: "" }).take(10)

    val effectiveBicepCm: Double?
        get() = bicepCm ?: bicepsCm
}

@Serializable
data class BodyMetricUpsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("measured_date")
    val measuredDate: String,
    @SerialName("measured_at")
    val measuredAt: String,
    @SerialName("weight_kg")
    val weightKg: Double? = null,
    @SerialName("neck_cm")
    val neckCm: Double? = null,
    @SerialName("waist_cm")
    val waistCm: Double? = null,
    @SerialName("hips_cm")
    val hipsCm: Double? = null,
    @SerialName("chest_cm")
    val chestCm: Double? = null,
    @SerialName("bicep_cm")
    val bicepCm: Double? = null,
    @SerialName("biceps_cm")
    val bicepsCm: Double? = null,
    @SerialName("thigh_cm")
    val thighCm: Double? = null,
    val notes: String? = null,
)

@Serializable
data class AiWeeklyReportData(
    val headline: String = "",
    @SerialName("overall_score")
    val overallScore: Int = 0,
    @SerialName("training_review")
    val trainingReview: String = "",
    @SerialName("nutrition_and_body_review")
    val nutritionAndBodyReview: String = "",
    @SerialName("action_items")
    val actionItems: List<String> = emptyList(),
    @SerialName("motivation_note")
    val motivationNote: String = "",
)

@Serializable
data class AiWeeklyReportRow(
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("week_start")
    val weekStart: String = "",
    @SerialName("week_end")
    val weekEnd: String = "",
    val model: String = "",
    @SerialName("report_json")
    val reportJson: AiWeeklyReportData,
    @SerialName("created_at")
    val createdAt: String = "",
)

@Serializable
data class AiWeeklyReportInsertDto(
    @SerialName("user_id")
    val userId: String,
    @SerialName("week_start")
    val weekStart: String,
    @SerialName("week_end")
    val weekEnd: String,
    val model: String,
    @SerialName("report_json")
    val reportJson: AiWeeklyReportData,
)
