package com.example.quickcooking.domain

enum class Cuisine(val displayName: String) {
    CHINESE("Chinese"),
    THAI("Thai"),
    JAPANESE("Japanese"),
    OTHER("Other");

    companion object {
        fun fromDisplayName(name: String): Cuisine =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) } ?: OTHER
    }
}
