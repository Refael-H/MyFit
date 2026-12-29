package com.myfit.app.data

import android.content.Context
import com.myfit.app.ai.AiProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small app settings kept in the app's private storage on the phone. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun keyPref(p: AiProvider) = if (p == AiProvider.CLAUDE) KEY_API else "api_key_${p.name.lowercase()}"
    private fun modelPref(p: AiProvider) = "ai_model_${p.name.lowercase()}"

    private val _provider = MutableStateFlow(
        runCatching { AiProvider.valueOf(prefs.getString(KEY_PROVIDER, null) ?: "") }.getOrDefault(AiProvider.CLAUDE)
    )

    /** Which AI estimates meals. */
    val provider: StateFlow<AiProvider> = _provider.asStateFlow()

    private val _keys = MutableStateFlow(AiProvider.entries.associateWith { prefs.getString(keyPref(it), "").orEmpty() })

    /** One API key per provider, so switching back and forth keeps them. */
    val keys: StateFlow<Map<AiProvider, String>> = _keys.asStateFlow()

    private val _models = MutableStateFlow(AiProvider.entries.associateWith { prefs.getString(modelPref(it), "").orEmpty() })

    /** Chosen model per provider; blank means the provider's default. */
    val models: StateFlow<Map<AiProvider, String>> = _models.asStateFlow()

    private val _apiKey = MutableStateFlow(_keys.value[_provider.value].orEmpty())

    /** The key of the active provider. */
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    fun setProvider(p: AiProvider) {
        prefs.edit().putString(KEY_PROVIDER, p.name).apply()
        _provider.value = p
        _apiKey.value = _keys.value[p].orEmpty()
    }

    fun setKey(p: AiProvider, value: String) {
        val trimmed = value.trim()
        prefs.edit().putString(keyPref(p), trimmed).apply()
        _keys.value = _keys.value + (p to trimmed)
        if (p == _provider.value) _apiKey.value = trimmed
    }

    fun setModel(p: AiProvider, model: String) {
        prefs.edit().putString(modelPref(p), model.trim()).apply()
        _models.value = _models.value + (p to model.trim())
    }

    private val _stepSource = MutableStateFlow(prefs.getString(KEY_STEPS, null))

    /** The app whose step count is shown (package name), or null for "your watch if available". */
    val stepSource: StateFlow<String?> = _stepSource.asStateFlow()

    fun setStepSource(pkg: String?) {
        prefs.edit().putString(KEY_STEPS, pkg).apply()
        _stepSource.value = pkg
    }

    private val _sore = MutableStateFlow(
        (1..7).associateWith { day ->
            prefs.getString(sorePref(day), "").orEmpty().split(',')
                .mapNotNull { n -> runCatching { com.myfit.app.domain.Muscle.valueOf(n) }.getOrNull() }.toSet()
        }.filterValues { it.isNotEmpty() }
    )

    /** Sore muscles marked per gym day (1 = Monday … 7 = Sunday). Their exercises are skipped until the workout is done. */
    val sore: StateFlow<Map<Int, Set<com.myfit.app.domain.Muscle>>> = _sore.asStateFlow()

    fun setSore(dayOfWeek: Int, muscles: Set<com.myfit.app.domain.Muscle>) {
        prefs.edit().putString(sorePref(dayOfWeek), muscles.joinToString(",") { it.name }).apply()
        _sore.value = if (muscles.isEmpty()) _sore.value - dayOfWeek else _sore.value + (dayOfWeek to muscles)
    }

    private fun sorePref(day: Int) = "sore_$day"

    /** Exercises added by hand to one workout, so they are still there when it is resumed. */
    fun extras(sessionId: Long): List<String> {
        val (id, list) = prefs.getString(KEY_EXTRAS, null)?.split(':', limit = 2)?.takeIf { it.size == 2 } ?: return emptyList()
        return if (id == sessionId.toString()) list.split(',').filter { it.isNotBlank() } else emptyList()
    }

    /** Only the latest workout's extras are kept. */
    fun setExtras(sessionId: Long, exerciseIds: List<String>) {
        prefs.edit().putString(KEY_EXTRAS, "$sessionId:${exerciseIds.joinToString(",")}").apply()
    }

    private companion object {
        const val KEY_EXTRAS = "workout_extras"
        const val KEY_API = "claude_api_key"
        const val KEY_PROVIDER = "ai_provider"
        const val KEY_STEPS = "step_source"
    }
}
