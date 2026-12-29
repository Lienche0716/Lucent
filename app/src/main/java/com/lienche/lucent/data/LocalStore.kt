package com.lienche.lucent.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class LocalStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lucent_store", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(settings)).apply()
    }

    fun loadHistory(): List<HistoryRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<HistoryRecord>>(raw) }.getOrDefault(emptyList())
    }

    fun saveHistory(records: List<HistoryRecord>) {
        val capped = records.take(MAX_HISTORY)
        prefs.edit().putString(KEY_HISTORY, json.encodeToString(capped)).apply()
    }

    companion object {
        private const val KEY_SETTINGS = "app_settings_v1"
        private const val KEY_HISTORY = "parse_history_v1"
        private const val MAX_HISTORY = 100
    }
}
