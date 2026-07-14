package com.example.quickcooking.data.import

import com.example.quickcooking.domain.Recipe

interface RecipeImporter {
    /**
     * Parses previously fetched [html] into a [Recipe].
     * @param sourceUrl the page URL the html came from (stored on the recipe).
     * @throws ImportException if no usable recipe data can be extracted.
     */
    suspend fun parse(html: String, sourceUrl: String): Recipe
}

class ImportException(message: String, cause: Throwable? = null) : Exception(message, cause)
