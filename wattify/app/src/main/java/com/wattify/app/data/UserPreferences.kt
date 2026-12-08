package com.wattify.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.wattifyStore by preferencesDataStore(name = "wattify_preferences")

data class UserPreferences(
    val theme: String = "system",
    val haptics: Boolean = true,
    val alertsEnabled: Boolean = false,
    val alertAt80: Boolean = true,
    val alertAt100: Boolean = true,
    val onboardingComplete: Boolean = false
)

class PreferencesRepository(private val context: Context) {
    val preferences: Flow<UserPreferences> = context.wattifyStore.data.map { p ->
        UserPreferences(
            theme = p[THEME] ?: "system",
            haptics = p[HAPTICS] ?: true,
            alertsEnabled = p[ALERTS] ?: false,
            alertAt80 = p[ALERT_80] ?: true,
            alertAt100 = p[ALERT_100] ?: true,
            onboardingComplete = p[ONBOARDING] ?: false
        )
    }

    suspend fun setTheme(value: String) { context.wattifyStore.edit { it[THEME] = value } }
    suspend fun setHaptics(value: Boolean) { context.wattifyStore.edit { it[HAPTICS] = value } }
    suspend fun setAlerts(value: Boolean) { context.wattifyStore.edit { it[ALERTS] = value } }
    suspend fun setAlert80(value: Boolean) { context.wattifyStore.edit { it[ALERT_80] = value } }
    suspend fun setAlert100(value: Boolean) { context.wattifyStore.edit { it[ALERT_100] = value } }
    suspend fun finishOnboarding() { context.wattifyStore.edit { it[ONBOARDING] = true } }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val HAPTICS = booleanPreferencesKey("haptics")
        val ALERTS = booleanPreferencesKey("alerts")
        val ALERT_80 = booleanPreferencesKey("alert_80")
        val ALERT_100 = booleanPreferencesKey("alert_100")
        val ONBOARDING = booleanPreferencesKey("onboarding_complete")
    }
}
