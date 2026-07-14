package com.example.quickcooking

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.quickcooking.data.db.AppDatabase
import com.example.quickcooking.data.import.InstagramRecipeImporter
import com.example.quickcooking.data.import.JsonLdRecipeImporter
import com.example.quickcooking.data.import.RecipeImporter
import com.example.quickcooking.data.import.RoutingRecipeImporter
import com.example.quickcooking.data.import.isInstagramUrl
import com.example.quickcooking.data.repository.RecipeRepository
import com.example.quickcooking.data.repository.RoomRecipeRepository
import com.example.quickcooking.data.settings.UserPreferencesRepository
import java.io.File

class QuickCookingApplication : Application() {

    val recipeRepository: RecipeRepository by lazy {
        val db = AppDatabase.create(this)
        RoomRecipeRepository(db.recipeDao())
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        val dataStore = PreferenceDataStoreFactory.create {
            File(filesDir, "user_prefs.preferences_pb")
        }
        UserPreferencesRepository(dataStore)
    }

    val recipeImporter: RecipeImporter by lazy {
        RoutingRecipeImporter(
            default = JsonLdRecipeImporter(),
            routes = listOf(
                { url: String -> isInstagramUrl(url) } to InstagramRecipeImporter(),
            ),
        )
    }
}
