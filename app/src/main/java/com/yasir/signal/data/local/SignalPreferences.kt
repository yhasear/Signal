package com.yasir.signal.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "signal_prefs")

data class UserPrefs(
    val isDarkTheme: Boolean = false, // Defaults to clean Pure White theme
    val greeting: String = "Good morning, Yasir.",
    val wakeHour: Int = 6,
    val wakeMinute: Int = 30,
    val morningAlarmEnabled: Boolean = true
)

class SignalPreferences(private val context: Context) {
    private object Keys {
        val IS_DARK = booleanPreferencesKey("is_dark_theme")
        val GREETING = stringPreferencesKey("greeting_text")
        val WAKE_HOUR = intPreferencesKey("wake_hour")
        val WAKE_MINUTE = intPreferencesKey("wake_minute")
        val ALARM_ENABLED = booleanPreferencesKey("morning_alarm_enabled")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            isDarkTheme = prefs[Keys.IS_DARK] ?: false,
            greeting = prefs[Keys.GREETING] ?: "Good morning, Yasir.",
            wakeHour = prefs[Keys.WAKE_HOUR] ?: 6,
            wakeMinute = prefs[Keys.WAKE_MINUTE] ?: 30,
            morningAlarmEnabled = prefs[Keys.ALARM_ENABLED] ?: true
        )
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK] = isDark }
    }

    suspend fun setGreeting(greeting: String) {
        context.dataStore.edit { it[Keys.GREETING] = greeting.ifBlank { "Good morning, Yasir." } }
    }

    suspend fun setWakeTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.WAKE_HOUR] = hour
            it[Keys.WAKE_MINUTE] = minute
        }
    }

    suspend fun setAlarmEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_ENABLED] = enabled }
    }
}
