package com.myfit.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** The AI services that can estimate meals. Each has its own key; you can switch any time on the Profile tab. */
enum class AiProvider(
    val label: String,
    val company: String,
    val keyUrl: String,
    val keyHint: String,
    /** Used when no model is picked. Aliases that follow the provider's newest model where one exists. */
    val defaultModel: String,
) {
    CLAUDE("Claude", "Anthropic", "console.anthropic.com → API Keys", "sk-ant-…", "claude-opus-5-5"),
    GEMINI("Gemini", "Google", "aistudio.google.com → Get API key", "AIza…", "gemini-flash-latest"),
    OPENAI("ChatGPT", "OpenAI", "platform.openai.com → API keys", "sk-…", "gpt-5.6"),
}

/** Estimates a meal from a description and/or a JPEG photo. */
interface MealAi {
    suspend fun estimate(description: String, photoJpeg: ByteArray?): MealEstimate
}

object MealAis {
    fun create(provider: AiProvider, key: String, model: String?): MealAi {
        val m = model?.takeIf { it.isNotBlank() } ?: provider.defaultModel
        return when (provider) {
            AiProvider.CLAUDE -> MealEstimator(key, m)
            AiProvider.GEMINI -> GeminiEstimator(key, m)
            AiProvider.OPENAI -> OpenAiEstimator(key, m)
        }
    }

    /** Models this key can use, newest-looking first, so the model list stays current without an app update. */
    suspend fun listModels(provider: AiProvider, key: String): List<String> = withContext(Dispatchers.IO) {
        when (provider) {
            AiProvider.CLAUDE -> {
                val o = Http.get("https://api.anthropic.com/v1/models?limit=100", mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"))
                o.optJSONArray("data").objects().map { it.optString("id") }
            }
            AiProvider.GEMINI -> {
                val o = Http.get("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200", mapOf("x-goog-api-key" to key))
                o.optJSONArray("models").objects()
                    .filter { m -> m.optJSONArray("supportedGenerationMethods").strings().contains("generateContent") }
                    .map { it.optString("name").removePrefix("models/") }
                    .filter { it.startsWith("gemini") }
            }
            AiProvider.OPENAI -> {
                val o = Http.get("https://api.openai.com/v1/models", mapOf("Authorization" to "Bearer $key"))
                o.optJSONArray("data").objects().map { it.optString("id") }
                    .filter { it.startsWith("gpt-") && !it.contains("audio") && !it.contains("realtime") && !it.contains("transcribe") && !it.contains("tts") }
            }
        }.distinct().sortedDescending()
    }
}

internal fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
internal fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }

/** Minimal JSON over HTTPS, so Gemini and OpenAI need no extra libraries. */
internal object Http {
    class HttpError(val code: Int, val body: String) : Exception("HTTP $code")

    fun get(url: String, headers: Map<String, String>): JSONObject = request("GET", url, headers, null)

    fun post(url: String, headers: Map<String, String>, body: JSONObject): JSONObject = request("POST", url, headers, body)

    private fun request(method: String, url: String, headers: Map<String, String>, body: JSONObject?): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = method
            c.connectTimeout = 20_000
            c.readTimeout = 120_000
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw HttpError(code, text)
            return JSONObject(text)
        } finally {
            c.disconnect()
        }
    }
}

/** True for failures that usually pass on their own: the service is overloaded, or the connection dropped. */
internal fun isTransient(e: Exception): Boolean = when (e) {
    is Http.HttpError -> e.code in 500..599
    is java.io.IOException -> true
    else -> false
}

/**
 * Runs [block] up to [attempts] times, waiting a little longer each time, while it fails with a transient error.
 * Meal estimates change nothing on the server, so repeating one is safe.
 */
internal suspend fun <T> withRetry(attempts: Int = 3, block: () -> T): T {
    var delayMs = 1_500L
    repeat(attempts - 1) {
        try {
            return block()
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            kotlinx.coroutines.delay(delayMs)
            delayMs *= 3
        }
    }
    return block()
}

/** Turns an HTTP failure into a message a person can act on. */
internal fun friendlyError(name: String, e: Exception): EstimateException = when (e) {
    is Http.HttpError -> when (e.code) {
        400 -> EstimateException("$name couldn't read that request. Try a different photo or description. (${detail(e.body)})")
        401, 403 -> EstimateException("Your $name API key was rejected. Check it on the Profile tab.")
        404 -> EstimateException("$name doesn't know that model. Pick another one on the Profile tab.")
        429 -> EstimateException("Too many requests to $name, or the key has no credit left. Wait a minute or check your account.")
        529 -> EstimateException("$name is busy right now. Try again in a moment.")
        503 -> EstimateException("$name is overloaded right now (tried 3 times). Try again in a minute, or pick another model on the Profile tab.")
        in 500..599 -> EstimateException("$name had a server problem (tried 3 times). Try again in a minute. ${detail(e.body)}".trim())
        else -> EstimateException("$name returned an error (${e.code}). ${detail(e.body)}")
    }
    is java.net.SocketTimeoutException -> EstimateException("$name took too long to answer (tried 3 times). Try again in a minute.")
    is java.net.UnknownHostException -> EstimateException("No internet connection. Check Wi-Fi or mobile data and try again.")
    is java.io.IOException -> EstimateException("The connection to $name dropped (tried 3 times). Try again in a minute.")
    else -> EstimateException("$name: ${e.message}")
}

private fun detail(body: String): String = runCatching {
    JSONObject(body).optJSONObject("error")?.optString("message")
}.getOrNull()?.takeIf { it.isNotBlank() }?.take(160) ?: ""

/** Google Gemini (generateContent with a JSON response schema). */
class GeminiEstimator(private val key: String, private val model: String) : MealAi {
    override suspend fun estimate(description: String, photoJpeg: ByteArray?): MealEstimate = withContext(Dispatchers.IO) {
        val parts = JSONArray()
        if (photoJpeg != null) {
            parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", b64(photoJpeg))))
        }
        parts.put(JSONObject().put("text", userText(description, photoJpeg != null)))
        val body = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", MEAL_SYSTEM_PROMPT))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put(
                "generationConfig",
                JSONObject().put("responseMimeType", "application/json").put("responseJsonSchema", JSONObject(mealSchema())),
            )
        fun call(m: String) = Http.post(
            "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent",
            mapOf("x-goog-api-key" to key), body,
        )
        var usedFallback = false
        val res = try {
            withRetry { call(model) }
        } catch (e: Exception) {
            // Google's newest Flash model is often overloaded (HTTP 503). The Lite model usually has room.
            if (e is Http.HttpError && e.code == 503 && model != GEMINI_FALLBACK_MODEL) {
                usedFallback = true
                try {
                    withRetry(attempts = 2) { call(GEMINI_FALLBACK_MODEL) }
                } catch (e2: Exception) {
                    throw friendlyError("Gemini", e2)
                }
            } else {
                throw friendlyError("Gemini", e)
            }
        }
        val cand = res.optJSONArray("candidates").objects().firstOrNull()
            ?: throw EstimateException("Gemini declined to estimate this one. Try describing the meal in words.")
        val text = cand.optJSONObject("content")?.optJSONArray("parts").objects().joinToString("") { it.optString("text") }
        val meal = parseMeal(text, "Gemini")
        if (usedFallback) meal.copy(notes = listOf(meal.notes, "$model was busy, so the lighter $GEMINI_FALLBACK_MODEL estimated this.").filter { it.isNotBlank() }.joinToString(" ")) else meal
    }
}

private const val GEMINI_FALLBACK_MODEL = "gemini-flash-lite-latest"

/** OpenAI (Chat Completions with a strict JSON schema). */
class OpenAiEstimator(private val key: String, private val model: String) : MealAi {
    override suspend fun estimate(description: String, photoJpeg: ByteArray?): MealEstimate = withContext(Dispatchers.IO) {
        val content = JSONArray().put(JSONObject().put("type", "text").put("text", userText(description, photoJpeg != null)))
        if (photoJpeg != null) {
            content.put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64," + b64(photoJpeg))))
        }
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", MEAL_SYSTEM_PROMPT))
                    .put(JSONObject().put("role", "user").put("content", content)),
            )
            .put(
                "response_format",
                JSONObject().put("type", "json_schema").put(
                    "json_schema",
                    JSONObject().put("name", "meal_estimate").put("strict", true).put("schema", JSONObject(mealSchema())),
                ),
            )
        val res = try {
            withRetry { Http.post("https://api.openai.com/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body) }
        } catch (e: Exception) {
            throw friendlyError("ChatGPT", e)
        }
        val msg = res.optJSONArray("choices").objects().firstOrNull()?.optJSONObject("message")
        if (msg == null || (msg.has("refusal") && !msg.isNull("refusal"))) {
            throw EstimateException("ChatGPT declined to estimate this one. Try describing the meal in words.")
        }
        parseMeal(msg.optString("content"), "ChatGPT")
    }
}

private fun b64(bytes: ByteArray): String = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
