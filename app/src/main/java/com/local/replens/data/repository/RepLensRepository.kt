package com.local.replens.data.repository

import com.local.replens.core.Formatters
import com.local.replens.data.model.AiWeeklyReportData
import com.local.replens.data.model.AiWeeklyReportInsertDto
import com.local.replens.data.model.AiWeeklyReportRow
import com.local.replens.data.model.BiologicalSex
import com.local.replens.data.model.BodyMetric
import com.local.replens.data.model.BodyMetricUpsertDto
import com.local.replens.data.model.DietaryPreferences
import com.local.replens.data.model.Exercise
import com.local.replens.data.model.ExerciseUpsertDto
import com.local.replens.data.model.FavoriteMeal
import com.local.replens.data.model.FavoriteMealInsertDto
import com.local.replens.data.model.Meal
import com.local.replens.data.model.MealInsertDto
import com.local.replens.data.model.PreviousSet
import com.local.replens.data.model.TemplateExerciseInsertDto
import com.local.replens.data.model.UserProfile
import com.local.replens.data.model.Workout
import com.local.replens.data.model.WorkoutInsertDto
import com.local.replens.data.model.WorkoutSet
import com.local.replens.data.model.WorkoutSetInsertDto
import com.local.replens.data.model.WorkoutTemplate
import com.local.replens.data.model.WorkoutTemplateInsertDto
import com.local.replens.data.network.SupabaseModule
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.LocalDate

data class StarterPlanSpec(
    val name: String,
    val notes: String,
    val exercises: List<StarterPlanItem>,
)

data class StarterPlanItem(
    val name: String,
    val sets: Int,
    val min: Int,
    val max: Int,
    val rest: Int,
)

object RepLensRepository {

    private val client get() = SupabaseModule.client

    val STARTER_PLANS = listOf(
        StarterPlanSpec(
            name = "Upper A",
            notes = "Góra ciała: klatka, plecy, barki, ramiona",
            exercises = listOf(
                StarterPlanItem("Wyciskanie sztangi na ławce płaskiej", 3, 6, 8, 180),
                StarterPlanItem("Ściąganie drążka wyciągu górnego", 3, 8, 12, 120),
                StarterPlanItem("Wyciskanie hantli na ławce skośnej", 3, 8, 10, 120),
                StarterPlanItem("Wiosłowanie na wyciągu dolnym siedząc", 3, 10, 12, 90),
                StarterPlanItem("Wznosy hantli bokiem", 3, 12, 15, 60),
                StarterPlanItem("Prostowanie ramion na wyciągu górnym", 3, 10, 12, 60),
                StarterPlanItem("Uginanie młotkowe", 3, 10, 12, 60),
            ),
        ),
        StarterPlanSpec(
            name = "Lower A",
            notes = "Dół ciała + brzuch",
            exercises = listOf(
                StarterPlanItem("Przysiad ze sztangą", 3, 6, 8, 180),
                StarterPlanItem("Rumuński martwy ciąg", 3, 8, 10, 180),
                StarterPlanItem("Wypychanie na suwnicy (leg press)", 3, 10, 12, 120),
                StarterPlanItem("Uginanie nóg leżąc na maszynie", 3, 10, 15, 90),
                StarterPlanItem("Wspięcia na palce stojąc", 4, 12, 15, 60),
                StarterPlanItem("Allahy (spięcia na wyciągu klęcząc)", 3, 12, 15, 60),
            ),
        ),
        StarterPlanSpec(
            name = "FBW",
            notes = "Full Body Workout — całe ciało na jednej sesji",
            exercises = listOf(
                StarterPlanItem("Wypychanie na suwnicy (leg press)", 3, 8, 12, 120),
                StarterPlanItem("Wyciskanie hantli na ławce płaskiej", 3, 8, 10, 120),
                StarterPlanItem("Podciąganie nachwytem", 3, 6, 10, 120),
                StarterPlanItem("Wyciskanie żołnierskie (OHP)", 3, 8, 10, 120),
                StarterPlanItem("Face pull", 3, 12, 15, 60),
            ),
        ),
    )

    /* ------------------------------ User Profile -------------------------- */

    suspend fun getUserProfile(userId: String): UserProfile? =
        client.from("user_profile")
            .select {
                filter { eq("user_id", userId) }
            }
            .decodeSingleOrNull<UserProfile>()

    suspend fun saveDietTargetsAndPreferences(
        userId: String,
        kcalTarget: Int,
        proteinTarget: Int,
        carbsTarget: Int,
        fatTarget: Int,
        preferences: DietaryPreferences,
    ) {
        val payload = buildJsonObject {
            put("user_id", userId)
            put("kcal_target", kcalTarget)
            put("protein_target", proteinTarget)
            put("carbs_target", carbsTarget)
            put("fat_target", fatTarget)
            put(
                "dietary_preferences",
                SupabaseModule.appJson.encodeToJsonElement(DietaryPreferences.serializer(), preferences),
            )
        }
        client.from("user_profile").upsert(payload) {
            onConflict = "user_id"
        }
    }

    suspend fun saveBodyProfile(
        userId: String,
        heightCm: Double,
        sex: BiologicalSex,
        birthYear: Int?,
        weeklyWorkoutGoal: Int,
    ) {
        val payload = buildJsonObject {
            put("user_id", userId)
            put("height_cm", heightCm)
            put("sex", sex.dbValue)
            put("gender", sex.dbValue)
            if (birthYear != null) put("birth_year", birthYear)
            put("weekly_workout_goal", weeklyWorkoutGoal.coerceIn(1, 14))
        }
        client.from("user_profile").upsert(payload) {
            onConflict = "user_id"
        }
    }

    /* ------------------------------- Exercises ---------------------------- */

    suspend fun getExercises(): List<Exercise> =
        client.from("exercises")
            .select {
                order("is_custom", Order.DESCENDING)
                order("name", Order.ASCENDING)
            }
            .decodeList<Exercise>()

    suspend fun getExerciseById(id: String): Exercise? =
        client.from("exercises")
            .select {
                filter { eq("id", id) }
            }
            .decodeSingleOrNull<Exercise>()

    suspend fun saveCustomExercise(existingId: String?, dto: ExerciseUpsertDto): Exercise {
        return if (existingId == null) {
            client.from("exercises")
                .insert(dto) { select() }
                .decodeSingle<Exercise>()
        } else {
            client.from("exercises")
                .update(dto) {
                    select()
                    filter { eq("id", existingId) }
                }
                .decodeSingle<Exercise>()
        }
    }

    suspend fun deleteCustomExercise(id: String) {
        client.from("exercises").delete {
            filter { eq("id", id) }
        }
    }

    /* --------------------------- Workout Templates ------------------------ */

    private val TEMPLATE_COLUMNS = Columns.raw(
        "*, template_exercises ( id, template_id, exercise_id, position, target_sets, target_reps_min, target_reps_max, rest_seconds, notes, exercise:exercises (*) )",
    )

    suspend fun getTemplates(): List<WorkoutTemplate> =
        client.from("workout_templates")
            .select(TEMPLATE_COLUMNS) {
                order("sort_order", Order.ASCENDING)
                order("created_at", Order.ASCENDING)
            }
            .decodeList<WorkoutTemplate>()

    suspend fun getTemplateById(id: String): WorkoutTemplate? =
        client.from("workout_templates")
            .select(TEMPLATE_COLUMNS) {
                filter { eq("id", id) }
            }
            .decodeSingleOrNull<WorkoutTemplate>()

    suspend fun saveTemplate(
        userId: String,
        existingId: String?,
        name: String,
        notes: String?,
        items: List<TemplateExerciseInsertDto>,
    ): String {
        val templateId = if (existingId != null) {
            val patch = buildJsonObject {
                put("name", name)
                put("notes", notes)
            }
            client.from("workout_templates").update(patch) {
                filter { eq("id", existingId) }
            }
            client.from("template_exercises").delete {
                filter { eq("template_id", existingId) }
            }
            existingId
        } else {
            val inserted = client.from("workout_templates")
                .insert(WorkoutTemplateInsertDto(userId = userId, name = name, notes = notes)) {
                    select()
                }
                .decodeSingle<WorkoutTemplate>()
            inserted.id
        }

        if (items.isNotEmpty()) {
            val rows = items.mapIndexed { index, item ->
                item.copy(templateId = templateId, position = index)
            }
            client.from("template_exercises").insert(rows)
        }
        return templateId
    }

    suspend fun deleteTemplate(id: String) {
        client.from("workout_templates").delete {
            filter { eq("id", id) }
        }
    }

    suspend fun seedStarterPlans(userId: String): Boolean {
        val allExercises = getExercises()
        if (allExercises.isEmpty()) return false
        val byName = allExercises.associateBy { it.name.lowercase() }

        STARTER_PLANS.forEachIndexed { idx, plan ->
            val matched = plan.exercises.mapNotNull { item ->
                val ex = byName[item.name.lowercase()] ?: return@mapNotNull null
                item to ex
            }
            if (matched.isEmpty()) return@forEachIndexed

            val created = client.from("workout_templates")
                .insert(
                    WorkoutTemplateInsertDto(
                        userId = userId,
                        name = plan.name,
                        notes = plan.notes,
                        sortOrder = idx,
                    ),
                ) { select() }
                .decodeSingle<WorkoutTemplate>()

            val items = matched.mapIndexed { pos, (spec, ex) ->
                TemplateExerciseInsertDto(
                    userId = userId,
                    templateId = created.id,
                    exerciseId = ex.id,
                    position = pos,
                    targetSets = spec.sets,
                    targetRepsMin = spec.min,
                    targetRepsMax = spec.max,
                    restSeconds = spec.rest,
                )
            }
            client.from("template_exercises").insert(items)
        }
        return true
    }

    /* ------------------------- Workouts & Ghost Data ---------------------- */

    suspend fun getRecentWorkoutsSummary(limit: Long = 250): List<Workout> =
        client.from("workouts")
            .select(Columns.raw("*, workout_sets ( id, workout_id, exercise_id, is_warmup, is_completed )")) {
                order("started_at", Order.DESCENDING)
                limit(limit)
            }
            .decodeList<Workout>()
            .filter { !it.finishedAt.isNullOrBlank() }

    suspend fun getFullWorkoutsForStats(limit: Long = 350): List<Workout> =
        client.from("workouts")
            .select(Columns.raw("*, workout_sets ( *, exercise:exercises (*) )")) {
                order("started_at", Order.DESCENDING)
                limit(limit)
            }
            .decodeList<Workout>()
            .filter { !it.finishedAt.isNullOrBlank() }

    suspend fun getWorkoutWithSets(workoutId: String): Pair<Workout?, List<WorkoutSet>> {
        val workout = client.from("workouts")
            .select {
                filter { eq("id", workoutId) }
            }
            .decodeSingleOrNull<Workout>()

        val sets = client.from("workout_sets")
            .select(Columns.raw("*, exercise:exercises (*)")) {
                filter { eq("workout_id", workoutId) }
                order("exercise_order", Order.ASCENDING)
                order("set_order", Order.ASCENDING)
            }
            .decodeList<WorkoutSet>()

        return workout to sets
    }

    suspend fun insertCompletedWorkout(
        workoutDto: WorkoutInsertDto,
        setDtosFactory: (workoutId: String) -> List<WorkoutSetInsertDto>,
    ): String {
        val created = try {
            client.from("workouts")
                .insert(workoutDto) { select() }
                .decodeSingle<Workout>()
        } catch (e: Exception) {
            // If referenced template was deleted meanwhile, retry with templateId = null
            if (workoutDto.templateId != null) {
                client.from("workouts")
                    .insert(workoutDto.copy(templateId = null)) { select() }
                    .decodeSingle<Workout>()
            } else {
                throw e
            }
        }

        try {
            val sets = setDtosFactory(created.id)
            client.from("workout_sets").insert(sets)
        } catch (e: Exception) {
            runCatching {
                client.from("workouts").delete { filter { eq("id", created.id) } }
            }
            throw e
        }
        return created.id
    }

    suspend fun deleteWorkout(workoutId: String) {
        client.from("workouts").delete {
            filter { eq("id", workoutId) }
        }
    }

    suspend fun getPreviousSets(exerciseIds: List<String>): List<PreviousSet> {
        if (exerciseIds.isEmpty()) return emptyList()
        val params = buildJsonObject {
            put(
                "p_exercise_ids",
                buildJsonArray { exerciseIds.forEach { add(JsonPrimitive(it)) } },
            )
        }
        return client.postgrest.rpc("get_previous_sets", params).decodeList<PreviousSet>()
    }

    /* ----------------------- Meals, Favorites & Storage ------------------- */

    suspend fun getMealsForDate(date: LocalDate): List<Meal> {
        val (startIso, endIso) = Formatters.getLocalDayBounds(date)
        return client.from("meals")
            .select {
                filter {
                    gte("eaten_at", startIso)
                    lte("eaten_at", endIso)
                }
                order("eaten_at", Order.ASCENDING)
            }
            .decodeList<Meal>()
    }

    suspend fun getMealsSince(sinceIso: String, limit: Long = 2500): List<Meal> =
        client.from("meals")
            .select {
                filter { gte("eaten_at", sinceIso) }
                order("eaten_at", Order.DESCENDING)
                limit(limit)
            }
            .decodeList<Meal>()

    suspend fun insertMeal(dto: MealInsertDto) {
        client.from("meals").insert(dto)
    }

    suspend fun insertMealsBatch(dtos: List<MealInsertDto>) {
        if (dtos.isEmpty()) return
        client.from("meals").insert(dtos)
    }

    suspend fun updateMeal(
        mealId: String,
        name: String,
        kcal: Double,
        protein: Double,
        carbs: Double,
        fat: Double,
    ) {
        val patch = buildJsonObject {
            put("name", name)
            put("kcal", kcal)
            put("protein", protein)
            put("carbs", carbs)
            put("fat", fat)
        }
        client.from("meals").update(patch) {
            filter { eq("id", mealId) }
        }
    }

    suspend fun deleteMeal(mealId: String) {
        client.from("meals").delete {
            filter { eq("id", mealId) }
        }
    }

    /** Uploads compressed meal JPEG to user's private Storage folder `meal-photos/{userId}/...`. */
    suspend fun uploadMealPhoto(userId: String, jpegBytes: ByteArray): String? = runCatching {
        val path = "$userId/meal_${System.currentTimeMillis()}.jpg"
        client.storage.from("meal-photos").upload(path = path, data = jpegBytes) {
            upsert = true
        }
        path
    }.getOrNull()

    suspend fun getFavoriteMeals(): List<FavoriteMeal> =
        client.from("favorite_meals")
            .select {
                order("use_count", Order.DESCENDING)
                order("created_at", Order.DESCENDING)
            }
            .decodeList<FavoriteMeal>()

    suspend fun insertFavoriteMeal(dto: FavoriteMealInsertDto): FavoriteMeal =
        client.from("favorite_meals")
            .insert(dto) { select() }
            .decodeSingle<FavoriteMeal>()

    suspend fun incrementFavoriteUseCount(fav: FavoriteMeal) {
        val patch = buildJsonObject {
            put("use_count", fav.useCount + 1)
            put("last_used_at", Instant.now().toString())
        }
        client.from("favorite_meals").update(patch) {
            filter { eq("id", fav.id) }
        }
    }

    suspend fun deleteFavoriteMeal(id: String) {
        client.from("favorite_meals").delete {
            filter { eq("id", id) }
        }
    }

    /* ---------------------- Body Metrics & Weekly AI ---------------------- */

    suspend fun getBodyMetrics(limit: Long = 400): List<BodyMetric> =
        client.from("body_metrics")
            .select {
                order("measured_date", Order.DESCENDING)
                order("created_at", Order.DESCENDING)
                limit(limit)
            }
            .decodeList<BodyMetric>()
            .sortedWith(
                compareByDescending<BodyMetric> { it.effectiveDate }
                    .thenByDescending { it.createdAt },
            )

    suspend fun saveQuickWeight(userId: String, todayDate: String, existingTodayId: String?, weightKg: Double) {
        if (existingTodayId != null) {
            val patch = buildJsonObject { put("weight_kg", weightKg) }
            client.from("body_metrics").update(patch) {
                filter { eq("id", existingTodayId) }
            }
        } else {
            client.from("body_metrics").insert(
                BodyMetricUpsertDto(
                    userId = userId,
                    measuredDate = todayDate,
                    measuredAt = todayDate,
                    weightKg = weightKg,
                ),
            )
        }
    }

    suspend fun saveBodyMeasurement(existingId: String?, dto: BodyMetricUpsertDto) {
        if (existingId != null) {
            client.from("body_metrics").update(dto) {
                filter { eq("id", existingId) }
            }
        } else {
            client.from("body_metrics").insert(dto)
        }
    }

    suspend fun deleteBodyMetric(id: String) {
        client.from("body_metrics").delete {
            filter { eq("id", id) }
        }
    }

    suspend fun getWeeklyReports(limit: Long = 30): List<AiWeeklyReportRow> =
        client.from("ai_weekly_reports")
            .select {
                order("created_at", Order.DESCENDING)
                limit(limit)
            }
            .decodeList<AiWeeklyReportRow>()

    suspend fun insertWeeklyReport(
        userId: String,
        weekStart: String,
        weekEnd: String,
        model: String,
        report: AiWeeklyReportData,
    ): AiWeeklyReportRow =
        client.from("ai_weekly_reports")
            .insert(
                AiWeeklyReportInsertDto(
                    userId = userId,
                    weekStart = weekStart,
                    weekEnd = weekEnd,
                    model = model,
                    reportJson = report,
                ),
            ) { select() }
            .decodeSingle<AiWeeklyReportRow>()

    suspend fun deleteWeeklyReport(id: String) {
        client.from("ai_weekly_reports").delete {
            filter { eq("id", id) }
        }
    }

    /* -------------------------- Full JSON Export -------------------------- */

    suspend fun buildFullJsonBackup(
        userEmail: String?,
        profile: UserProfile?,
        bodyMetrics: List<BodyMetric>,
    ): String {
        val workouts = client.from("workouts")
            .select(Columns.raw("*, workout_sets (*)")) {
                order("started_at", Order.DESCENDING)
            }
            .decodeList<Workout>()
        val meals = client.from("meals")
            .select { order("eaten_at", Order.DESCENDING) }
            .decodeList<Meal>()
        val reports = getWeeklyReports(100)

        val prettyJson = kotlinx.serialization.json.Json {
            prettyPrint = true
            encodeDefaults = true
        }
        val payload = buildJsonObject {
            put("app", "RepLens Android")
            put("exported_at", Instant.now().toString())
            put("user_email", userEmail ?: "")
            if (profile != null) {
                put("user_profile", prettyJson.encodeToJsonElement(UserProfile.serializer(), profile))
            }
            put(
                "body_metrics",
                buildJsonArray {
                    bodyMetrics.forEach { add(prettyJson.encodeToJsonElement(BodyMetric.serializer(), it)) }
                },
            )
            put(
                "workouts",
                buildJsonArray {
                    workouts.forEach { add(prettyJson.encodeToJsonElement(Workout.serializer(), it)) }
                },
            )
            put(
                "meals",
                buildJsonArray {
                    meals.forEach { add(prettyJson.encodeToJsonElement(Meal.serializer(), it)) }
                },
            )
            put(
                "ai_weekly_reports",
                buildJsonArray {
                    reports.forEach { add(prettyJson.encodeToJsonElement(AiWeeklyReportRow.serializer(), it)) }
                },
            )
        }
        return prettyJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), payload)
    }
}
