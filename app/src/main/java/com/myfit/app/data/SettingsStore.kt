package com.myfit.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small app settings kept in the app's private storage on the phone. */
class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _apiKey = MutableStateFlow(prefs.getString(KEY_API, "").orEmpty())
    val apiKey: StateFlow<String> = _apiKey.asStateFlow()

    fun setApiKey(value: String) {
        val trimmed = value.trim()
        prefs.edit().putString(KEY_API, trimmed).apply()
        _apiKey.value = trimmed
    }

    private val _stepSource = MutableStateFlow(prefs.getString(KEY_STEPS, null))

    /** The app whose step count is shown (package name), or null for "your watch if available". */
    val stepSource: StateFlow<String?> = _stepSource.asStateFlow()

    fun setStepSource(pkg: String?) {
        prefs.edit().putString(KEY_STEPS, pkg).apply()
        _stepSource.value = pkg
    }

    private companion object {
        const val KEY_API = "claude_api_key"
        const val KEY_STEPS = "step_source"
    }
}
