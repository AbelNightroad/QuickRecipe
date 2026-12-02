package com.github.abelnightroad.data.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class Migration3To4Test {

    @Test
    fun `migration adds meta columns and strips instagram query params`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(configuration)
        val db = helper.writableDatabase
        db.execSQL(
            """
            CREATE TABLE recipes (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL,
                ingredients TEXT NOT NULL,
                steps TEXT NOT NULL,
                cuisine TEXT NOT NULL,
                notes TEXT NOT NULL,
                sourceUrl TEXT,
                imageUrl TEXT,
                localCoverPath TEXT,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            "INSERT INTO recipes (title, ingredients, steps, cuisine, notes, sourceUrl, createdAt, updatedAt) " +
                "VALUES ('T', '[\"a\"]', '[\"s\"]', '[]', '', " +
                "'https://www.instagram.com/reel/ABC123/?igsh=trash', 1, 1)",
        )
        db.execSQL(
            "INSERT INTO recipes (title, ingredients, steps, cuisine, notes, sourceUrl, createdAt, updatedAt) " +
                "VALUES ('U', '[\"a\"]', '[\"s\"]', '[]', '', 'https://example.com/r?x=1', 1, 1)",
        )

        AppDatabase.MIGRATION_3_4.migrate(db)

        db.query("PRAGMA table_info(recipes)").use { cursor ->
            val columns = mutableListOf<String>()
            while (cursor.moveToNext()) {
                columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
            }
            assertTrue("yields missing from $columns", "yields" in columns)
            assertTrue("prepTime missing from $columns", "prepTime" in columns)
            assertTrue("cookTime missing from $columns", "cookTime" in columns)
        }
        db.query("SELECT title, sourceUrl FROM recipes ORDER BY title").use { cursor ->
            val urls = mutableMapOf<String, String?>()
            while (cursor.moveToNext()) {
                urls[cursor.getString(0)] = cursor.getString(1)
            }
            assertEquals("https://www.instagram.com/reel/ABC123/", urls["T"])
            assertEquals("https://example.com/r?x=1", urls["U"])
        }
        helper.close()
    }
}
