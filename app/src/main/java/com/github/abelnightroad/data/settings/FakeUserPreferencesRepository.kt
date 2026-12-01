package com.github.abelnightroad.data.settings

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeUserPreferencesRepository(
    initial: UserPreferences = UserPreferences(),
) : UserPreferencesRepository(null) {

    private val store = MutableStateFlow(initial)

    override val userPreferences: Flow<UserPreferences> = store

    override suspend fun setTheme(name: String) {
        store.value = store.value.copy(themeName = name)
    }

    override suspend fun setDarkMode(enabled: Boolean) {
        store.value = store.value.copy(isDarkMode = enabled)
    }

    override suspend fun recordUpdateCheck(time: Long) {
        store.value = store.value.copy(lastUpdateCheck = time)
    }
}
