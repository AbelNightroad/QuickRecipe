package com.github.abelnightroad.data.image

/**
 * In-memory stand-in for [FileCoverImageStore] (same pattern as FakeRecipeRepository).
 */
class FakeCoverImageStore : CoverImageStore {

    var failSave: Boolean = false
    val savedUrls = mutableListOf<String>()
    val deletedPaths = mutableListOf<String>()
    var clearCount: Int = 0
        private set

    override suspend fun save(url: String): String? {
        if (failSave) return null
        savedUrls += url
        return "/fake/covers/${savedUrls.size}.img"
    }

    override fun delete(path: String?) {
        if (path != null) deletedPaths += path
    }

    override fun clear() {
        clearCount++
    }
}
