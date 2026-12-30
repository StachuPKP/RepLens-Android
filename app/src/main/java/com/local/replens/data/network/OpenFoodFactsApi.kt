package com.local.replens.data.network

import com.local.replens.data.model.MacroTotals
import com.local.replens.data.model.OpenFoodFactsProduct
import com.local.replens.domain.AnalyticsEngine
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToInt

object OpenFoodFactsApi {

    private val SERVING_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(?:g|ml)\b""", RegexOption.IGNORE_CASE)

    suspend fun fetchProduct(rawBarcode: String): OpenFoodFactsProduct? {
        val barcode = rawBarcode.trim().filter { it.isLetterOrDigit() }
        if (barcode.isEmpty()) return null

        val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
            "?fields=product_name,product_name_pl,brands,nutriments,serving_size,serving_quantity"

        val response = try {
            SupabaseModule.httpClient.get(url) {
                header("User-Agent", "RepLens/1.0 (Android; personal nutrition tracker)")
                header("Accept", "application/json")
            }
        } catch (e: Exception) {
            throw IllegalStateException("Brak połączenia z bazą Open Food Facts. Sprawdź dostęp do internetu.", e)
        }

        if (response.status.value == 404) return null
        if (response.status.value !in 200..299) {
            throw IllegalStateException("Baza Open Food Facts zwróciła błąd (${response.status.value}).")
        }

        val root = runCatching {
            SupabaseModule.appJson.parseToJsonElement(response.bodyAsText()).jsonObject
        }.getOrNull() ?: return null

        val status = root["status"]?.jsonPrimitive?.intOrNull
        if (status == 0) return null
        val product = root["product"] as? JsonObject ?: return null
        val nutriments = (product["nutriments"] as? JsonObject) ?: JsonObject(emptyMap())

        val kcalDirect = toNonNegativeDouble(nutriments["energy-kcal_100g"])
        val kj = toNonNegativeDouble(nutriments["energy-kj_100g"])
            ?: toNonNegativeDouble(nutriments["energy_100g"])
        val kcal100 = when {
            kcalDirect != null -> AnalyticsEngine.roundMacro(kcalDirect)
            kj != null -> AnalyticsEngine.roundMacro(kj / 4.184)
            else -> 0.0
        }

        val protein100 = AnalyticsEngine.roundMacro(toNonNegativeDouble(nutriments["proteins_100g"]) ?: 0.0)
        val carbs100 = AnalyticsEngine.roundMacro(toNonNegativeDouble(nutriments["carbohydrates_100g"]) ?: 0.0)
        val fat100 = AnalyticsEngine.roundMacro(toNonNegativeDouble(nutriments["fat_100g"]) ?: 0.0)

        val namePl = (product["product_name_pl"] as? JsonPrimitive)?.content?.trim().orEmpty()
        val nameGeneric = (product["product_name"] as? JsonPrimitive)?.content?.trim().orEmpty()
        val rawBrands = (product["brands"] as? JsonPrimitive)?.content?.trim().orEmpty()
        val brand = rawBrands.split(',').firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

        val finalName = when {
            namePl.isNotEmpty() -> namePl
            nameGeneric.isNotEmpty() -> nameGeneric
            brand != null -> "Produkt $brand"
            else -> "Produkt ($barcode)"
        }

        val servingSizeRaw = (product["serving_size"] as? JsonPrimitive)?.content?.trim().orEmpty()
        val servingGrams = parseServingGrams(product["serving_quantity"], servingSizeRaw)
        val servingLabel = when {
            servingSizeRaw.isNotEmpty() -> servingSizeRaw
            servingGrams != null -> "$servingGrams g"
            else -> null
        }

        return OpenFoodFactsProduct(
            barcode = barcode,
            name = finalName,
            brand = brand,
            per100g = MacroTotals(
                kcal = kcal100,
                protein = protein100,
                carbs = carbs100,
                fat = fat100,
            ),
            servingGrams = servingGrams,
            servingLabel = servingLabel,
        )
    }

    private fun toNonNegativeDouble(element: JsonElement?): Double? {
        val prim = element as? JsonPrimitive ?: return null
        val parsed = prim.content.replace(',', '.').toDoubleOrNull() ?: return null
        return parsed.takeIf { it.isFinite() && it >= 0.0 }
    }

    private fun parseServingGrams(servingQuantity: JsonElement?, servingSize: String): Int? {
        val qty = toNonNegativeDouble(servingQuantity)
        if (qty != null && qty > 0.0 && qty <= 2000.0) return qty.roundToInt()
        val match = SERVING_REGEX.find(servingSize)
        if (match != null) {
            val parsed = match.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (parsed != null && parsed.isFinite() && parsed > 0.0 && parsed <= 2000.0) {
                return parsed.roundToInt()
            }
        }
        return null
    }
}
