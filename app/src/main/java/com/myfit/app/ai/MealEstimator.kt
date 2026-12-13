package com.myfit.app.ai

import android.util.Base64
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.BadRequestException
import com.anthropic.errors.InternalServerException
import com.anthropic.errors.OverloadedException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.messages.Base64ImageSource
import com.anthropic.models.messages.ContentBlockParam
import com.anthropic.models.messages.ImageBlockParam
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.TextBlockParam
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/** Asks Claude to estimate calories and macros from a meal description and/or photo. */
class MealEstimator(apiKey: String, private val model: String = AiProvider.CLAUDE.defaultModel) : MealAi {

    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).build()

    override suspend fun estimate(description: String, photoJpeg: ByteArray?): MealEstimate = withContext(Dispatchers.IO) {
        val blocks = buildList {
            if (photoJpeg != null) {
                add(
                    ContentBlockParam.ofImage(
                        ImageBlockParam.builder()
                            .source(
                                Base64ImageSource.builder()
                                    .mediaType(Base64ImageSource.MediaType.IMAGE_JPEG)
                                    .data(Base64.encodeToString(photoJpeg, Base64.NO_WRAP))
                                    .build()
                            )
                            .build()
                    )
                )
            }
            add(ContentBlockParam.ofText(TextBlockParam.builder().text(userText(description, photoJpeg != null)).build()))
        }

        val params = MessageCreateParams.builder()
            .model(model)
            .maxTokens(16000L)
            .system(MEAL_SYSTEM_PROMPT)
            .outputConfig(
                OutputConfig.builder()
                    .effort(OutputConfig.Effort.MEDIUM)
                    .format(JsonOutputFormat.builder().schema(schema()).build())
                    .build()
            )
            .addUserMessageOfContentBlockParams(blocks)
            // If a safety check declines the request, let the API retry it on a fallback model.
            .putAdditionalHeader("anthropic-beta", "server-side-fallback-2026-07-01")
            .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"))
            .build()

        val response = try {
            client.messages().create(params)
        } catch (e: UnauthorizedException) {
            throw EstimateException("Your Claude API key was rejected. Check it on the Profile tab.")
        } catch (e: PermissionDeniedException) {
            throw EstimateException("This API key isn't allowed to use Claude. Check your account on console.anthropic.com.")
        } catch (e: RateLimitException) {
            throw EstimateException("Too many requests right now. Wait a minute and try again.")
        } catch (e: BadRequestException) {
            throw EstimateException("Claude couldn't read that request (${e.message}). Try a different photo or description.")
        } catch (e: OverloadedException) {
            throw EstimateException("Claude is busy right now. Try again in a moment.")
        } catch (e: InternalServerException) {
            throw EstimateException("Claude had a server problem. Try again in a moment.")
        } catch (e: AnthropicServiceException) {
            throw EstimateException("Claude returned an error: ${e.message}")
        } catch (e: AnthropicIoException) {
            throw EstimateException("No connection to Claude. Check your internet and try again.")
        }

        if (response.stopReason().orElse(null) == StopReason.REFUSAL) {
            throw EstimateException("Claude declined to estimate this one. Try describing the meal in words.")
        }
        val json = response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("")
        parseMeal(json, "Claude")
    }

    private fun schema(): JsonOutputFormat.Schema {
        val s = mealSchema()
        return JsonOutputFormat.Schema.builder()
            .putAdditionalProperty("type", JsonValue.from("object"))
            .putAdditionalProperty("properties", JsonValue.from(s["properties"]))
            .putAdditionalProperty("required", JsonValue.from(s["required"]))
            .putAdditionalProperty("additionalProperties", JsonValue.from(false))
            .build()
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
