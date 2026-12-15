package com.myfit.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

data class FoodItem(
    val name: String,
    val portion: String,
    val kcal: Int,
    val proteinG: Float,
    val carbsG: Float,
    val fatG: Float,
)

data class MealEstimate(
    val title: String,
    val items: List<FoodItem>,
    val notes: String,
) {
    val kcal: Int get() = items.sumOf { it.kcal }
    val proteinG: Float get() = items.sumOf { it.proteinG.toDouble() }.toFloat()
    val carbsG: Float get() = items.sumOf { it.carbsG.toDouble() }.toFloat()
    val fatG: Float get() = items.sumOf { it.fatG.toDouble() }.toFloat()
}

class EstimateException(message: String) : Exception(message)

/** Asks Claude (Messages API over plain HTTPS) to estimate calories and macros from a meal description and/or photo. */
class MealEstimator(private val apiKey: String, private val model: String = AiProvider.CLAUDE.defaultModel) : MealAi {

    override suspend fun estimate(description: String, photoJpeg: ByteArray?): MealEstimate = withContext(Dispatchers.IO) {
        val content = JSONArray()
        if (photoJpeg != null) {
            content.put(
                JSONObject().put("type", "image").put(
                    "source",
                    JSONObject().put("type", "base64").put("media_type", "image/jpeg")
                        .put("data", android.util.Base64.encodeToString(photoJpeg, android.util.Base64.NO_WRAP)),
                ),
            )
        }
        content.put(JSONObject().put("type", "text").put("text", userText(description, photoJpeg != null)))
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 16000)
            .put("system", MEAL_SYSTEM_PROMPT)
            .put(
                "output_config",
                JSONObject().put("effort", "medium")
                    .put("format", JSONObject().put("type", "json_schema").put("schema", JSONObject(mealSchema()))),
            )
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
            // If a safety check declines the request, let the API retry it on a fallback model.
            .put("fallbacks", "default")
        val res = try {
            withRetry { Http.post(
                "https://api.anthropic.com/v1/messages",
                mapOf(
                    "x-api-key" to apiKey,
                    "anthropic-version" to "2023-06-01",
                    "anthropic-beta" to "server-side-fallback-2026-07-01",
                ),
                body,
            ) }
        } catch (e: Exception) {
            throw friendlyError("Claude", e)
        }
        if (res.optString("stop_reason") == "refusal") {
            throw EstimateException("Claude declined to estimate this one. Try describing the meal in words.")
        }
        val json = res.optJSONArray("content").objects()
            .filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
        parseMeal(json, "Claude")
    }
}

/** The request text for any provider. */
internal fun userText(description: String, hasPhoto: Boolean): String = when {
    description.isBlank() -> "Estimate the nutrition of the meal in this photo."
    hasPhoto -> "Estimate the nutrition of this meal. The photo shows it; my description: $description"
    else -> "Estimate the nutrition of this meal: $description"
}

/** Reads the JSON answer (same shape from every provider). */
internal fun parseMeal(json: String, name: String): MealEstimate {
        val root = try {
            JSONObject(json)
        } catch (e: Exception) {
            throw EstimateException("Couldn't read $name's answer. Please try again.")
        }
        val arr = root.optJSONArray("items")
        val items = (0 until (arr?.length() ?: 0)).map { i ->
            val o = arr!!.getJSONObject(i)
            FoodItem(
                name = o.optString("name"),
                portion = o.optString("portion"),
                kcal = o.optDouble("kcal", 0.0).roundToInt(),
                proteinG = o.optDouble("protein_g", 0.0).toFloat(),
                carbsG = o.optDouble("carbs_g", 0.0).toFloat(),
                fatG = o.optDouble("fat_g", 0.0).toFloat(),
            )
        }
        if (items.isEmpty()) throw EstimateException("$name didn't find any food in that. Try adding more detail.")
        return MealEstimate(root.optString("title", "Meal"), items, root.optString("notes"))
    }

/** JSON schema of the answer, shared by all providers. */
internal fun mealSchema(): Map<String, Any> {
    val str = mapOf("type" to "string")
    val num = mapOf("type" to "number")
    val item = mapOf(
        "type" to "object",
        "properties" to mapOf(
            "name" to str,
            "portion" to mapOf("type" to "string", "description" to "Amount, e.g. '2 large eggs (100 g)'"),
            "kcal" to mapOf("type" to "integer"),
            "protein_g" to num,
            "carbs_g" to num,
            "fat_g" to num,
        ),
        "required" to listOf("name", "portion", "kcal", "protein_g", "carbs_g", "fat_g"),
        "additionalProperties" to false,
    )
    return mapOf(
        "type" to "object",
        "properties" to mapOf(
            "title" to mapOf("type" to "string", "description" to "Short name for the whole meal"),
            "items" to mapOf("type" to "array", "items" to item),
            "notes" to mapOf("type" to "string", "description" to "One short sentence on the main uncertainty, or empty"),
        ),
        "required" to listOf("title", "items", "notes"),
        "additionalProperties" to false,
    )
}

internal const val MEAL_SYSTEM_PROMPT =
    "You estimate the nutrition of meals for someone's personal food log. " +
        "List each distinct food or drink as its own item with its portion, calories, protein, carbs and fat. " +
        "For portions, use what the person says first, then what the photo shows, and otherwise a typical single serving. " +
        "Count cooking oil, butter, sauces, dressings and drinks when they are mentioned or visible, since they are easy to miss. " +
        "Give realistic middle-of-the-range estimates rather than optimistic ones. " +
        "Write food names in the language the person used."
