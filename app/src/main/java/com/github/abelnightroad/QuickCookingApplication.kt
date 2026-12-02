package com.github.abelnightroad

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.github.abelnightroad.data.db.AppDatabase
import com.github.abelnightroad.data.import.InstagramRecipeImporter
import com.github.abelnightroad.data.import.JsonLdRecipeImporter
import com.github.abelnightroad.data.import.RecipeImporter
import com.github.abelnightroad.data.import.RoutingRecipeImporter
import com.github.abelnightroad.data.import.isInstagramUrl
import com.github.abelnightroad.data.discover.AaronAndClaireSource
import com.github.abelnightroad.data.discover.AmericasTestKitchenSource
import com.github.abelnightroad.data.discover.DiscoverSource
import com.github.abelnightroad.data.discover.PinchOfYumSource
import com.github.abelnightroad.data.discover.RecipeTinEatsSource
import com.github.abelnightroad.data.discover.SeriousEatsSource
import com.github.abelnightroad.data.discover.TheFeedFeedSource
import com.github.abelnightroad.data.image.CoverImageStore
import com.github.abelnightroad.data.image.FileCoverImageStore
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.repository.RoomRecipeRepository
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import java.io.File

class QuickCookingApplication : Application() {

    val recipeRepository: RecipeRepository by lazy {
        val db = AppDatabase.create(this)
        RoomRecipeRepository(db.recipeDao())
    }

    val coverImageStore: CoverImageStore by lazy {
        FileCoverImageStore(File(filesDir, "covers"))
    }

    val discoverSources: List<DiscoverSource> by lazy {
        listOf(
            RecipeTinEatsSource(),
            SeriousEatsSource(),
            AaronAndClaireSource(),
            AmericasTestKitchenSource(),
            PinchOfYumSource(),
            TheFeedFeedSource(),
        )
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
