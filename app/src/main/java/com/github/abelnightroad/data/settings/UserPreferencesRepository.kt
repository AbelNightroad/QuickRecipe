package com.github.abelnightroad.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

open class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>? = null,
) {
    private val themeKey = stringPreferencesKey("theme_name")
    private val darkKey = booleanPreferencesKey("is_dark_mode")

    open val userPreferences: Flow<UserPreferences> = dataStore?.data?.map { prefs ->
        UserPreferences(
            themeName = prefs[themeKey] ?: "Nord",
            isDarkMode = prefs[darkKey] ?: false,
        )
    } ?: MutableStateFlow(UserPreferences())

    open suspend fun setTheme(name: String) {
        dataStore?.edit { it[themeKey] = name }
    }

    open suspend fun setDarkMode(enabled: Boolean) {
        dataStore?.edit { it[darkKey] = enabled }
    }
}
