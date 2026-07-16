package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Recipe

/**
 * Dispatches [parse] to a [RecipeImporter] selected by the source URL host, falling
 * back to [default] for any URL that matches no route.
 */
class RoutingRecipeImporter(
    private val default: RecipeImporter,
    private val routes: List<Pair<(String) -> Boolean, RecipeImporter>>,
) : RecipeImporter {

    override suspend fun parse(html: String, sourceUrl: String): Recipe {
        val importer = routes.firstOrNull { it.first(sourceUrl) }?.second ?: default
        return importer.parse(html, sourceUrl)
    }
}
