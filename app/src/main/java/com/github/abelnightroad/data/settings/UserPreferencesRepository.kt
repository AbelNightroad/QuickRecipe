package com.github.abelnightroad.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

open class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>? = null,
) {
    private val themeKey = stringPreferencesKey("theme_name")
    private val darkKey = booleanPreferencesKey("is_dark_mode")
    private val lastUpdateCheckKey = longPreferencesKey("last_update_check")

    open val userPreferences: Flow<UserPreferences> = dataStore?.data?.map { prefs ->
        UserPreferences(
            themeName = prefs[themeKey] ?: "Nord",
            isDarkMode = prefs[darkKey] ?: false,
            lastUpdateCheck = prefs[lastUpdateCheckKey] ?: 0L,
        )
    } ?: MutableStateFlow(UserPreferences())

    open suspend fun setTheme(name: String) {
        dataStore?.edit { it[themeKey] = name }
    }

    open suspend fun setDarkMode(enabled: Boolean) {
        dataStore?.edit { it[darkKey] = enabled }
    }

    open suspend fun recordUpdateCheck(time: Long = System.currentTimeMillis()) {
        dataStore?.edit { it[lastUpdateCheckKey] = time }
    }
}
