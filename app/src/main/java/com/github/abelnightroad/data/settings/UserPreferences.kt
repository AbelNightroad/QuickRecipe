package com.github.abelnightroad.data.settings

data class UserPreferences(
    val themeName: String = "Nord",
    val isDarkMode: Boolean = false,
    val lastUpdateCheck: Long = 0L,
)
