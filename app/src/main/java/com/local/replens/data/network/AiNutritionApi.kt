package com.local.replens.data.network

import com.local.replens.data.model.AiAnalyzedMeal
import com.local.replens.data.model.AiMealSuggestion
import com.local.replens.data.model.AiWeeklyReportData
import com.local.replens.data.model.DietaryPreferences
import com.local.replens.data.model.MacroTotals
import io.github.jan.supabase.auth.auth
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlin.math.max
import kotlin.math.roundToInt

data class WeeklyReportAiResult(
    val report: AiWeeklyReportData,
    val model: String,
)

@Serializable
private data class EdgeEnvelope(
    val data: JsonElement? = null,
    val model: String? = null,
    val error: String? = null,
    val message: String? = null,
)

@Serializable
private data class SuggestionsWrapper(
    val suggestions: List<AiMealSuggestion> = emptyList(),
)

object AiNutritionApi {

    private const val DEFAULT_MODEL = "gemini-2.5-flash-lite"

    private suspend fun invokeEdge(payload: JsonObject): Pair<JsonElement, String> {
        val token = SupabaseModule.client.auth.currentAccessTokenOrNull()
            ?: throw IllegalStateException("Brak aktywnej sesji. Zaloguj się ponownie.")

        val response = try {
            SupabaseModule.httpClient.post("${SupabaseModule.supabaseUrl}/functions/v1/ai-nutrition") {
                contentType(ContentType.Application.Json)
                header("Authorization", "Bearer $token")
                header("apikey", SupabaseModule.supabaseKey)
                setBody(SupabaseModule.appJson.encodeToString(JsonObject.serializer(), payload))
            }
        } catch (e: Exception) {
            throw IllegalStateException("Brak połączenia z internetem lub serwerem Supabase.", e)
        }

        if (response.status.value == 404) {
            throw IllegalStateException(
                "Funkcja Edge „ai-nutrition” nie jest wdrożona w projekcie Supabase. Sprawdź instrukcję w README.",
            )
        }

        val rawText = response.bodyAsText()
        val envelope = runCatching {
            SupabaseModule.appJson.decodeFromString(EdgeEnvelope.serializer(), rawText)
        }.getOrNull()

        if (response.status.value !in 200..299 || envelope?.data == null) {
            val msg = envelope?.error
                ?: envelope?.message
                ?: "Nie udało się wykonać analizy AI (kod HTTP ${response.status.value})."
            throw IllegalStateException(msg)
        }

        val model = envelope.model?.takeIf { it.isNotBlank() } ?: DEFAULT_MODEL
        return envelope.data to model
    }

    suspend fun analyzeMeal(
        imageBase64: String?,
        mimeType: String = "image/jpeg",
        textContext: String?,
    ): AiAnalyzedMeal {
        val body = buildJsonObject {
            put("action", "analyze_meal")
            if (!imageBase64.isNullOrBlank()) {
                put("imageBase64", imageBase64)
                put("mimeType", mimeType)
            }
            if (!textContext.isNullOrBlank()) {
                put("textContext", textContext.trim())
            }
        }
        val (dataElem, _) = invokeEdge(body)
        return SupabaseModule.appJson.decodeFromJsonElement(AiAnalyzedMeal.serializer(), dataElem)
    }

    suspend fun suggestMeals(
        remaining: MacroTotals,
        cravingText: String?,
        tags: List<String>,
        maxMinutes: Int?,
        dietaryPreferences: DietaryPreferences,
    ): List<AiMealSuggestion> {
        val body = buildJsonObject {
            put("action", "suggest_meals")
            put(
                "remaining",
                buildJsonObject {
                    put("kcal", max(0, remaining.kcal.roundToInt()))
                    put("protein", max(0, remaining.protein.roundToInt()))
                    put("carbs", max(0, remaining.carbs.roundToInt()))
                    put("fat", max(0, remaining.fat.roundToInt()))
                },
            )
            if (!cravingText.isNullOrBlank()) put("cravingText", cravingText.trim())
            if (tags.isNotEmpty()) {
                put("tags", buildJsonArray { tags.forEach { add(JsonPrimitive(it)) } })
            }
            if (maxMinutes != null && maxMinutes > 0) put("maxMinutes", maxMinutes)
            put(
                "dietaryPreferences",
                SupabaseModule.appJson.encodeToJsonElement(
                    DietaryPreferences.serializer(),
                    dietaryPreferences,
                ),
            )
        }
        val (dataElem, _) = invokeEdge(body)
        val parsed = SupabaseModule.appJson.decodeFromJsonElement(SuggestionsWrapper.serializer(), dataElem)
        return parsed.suggestions
    }

    suspend fun generateWeeklyReport(summary: JsonObject): WeeklyReportAiResult {
        val body = buildJsonObject {
            put("action", "weekly_report")
            put("summary", summary)
        }
        val (dataElem, model) = invokeEdge(body)
        val report = SupabaseModule.appJson.decodeFromJsonElement(AiWeeklyReportData.serializer(), dataElem)
        return WeeklyReportAiResult(report = report, model = model)
    }
}
