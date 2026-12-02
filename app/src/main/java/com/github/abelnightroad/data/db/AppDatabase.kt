package com.github.abelnightroad.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [RecipeEntity::class],
    version = 4,
    exportSchema = false,
)
@TypeConverters(StringListConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao

    companion object {
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN localCoverPath TEXT")
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recipes ADD COLUMN yields TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recipes ADD COLUMN prepTime TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE recipes ADD COLUMN cookTime TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE recipes SET sourceUrl = substr(sourceUrl, 1, instr(sourceUrl, '?') - 1) " +
                        "WHERE (sourceUrl LIKE '%instagram.com/%' OR sourceUrl LIKE '%instagr.am/%') " +
                        "AND instr(sourceUrl, '?') > 0",
                )
                db.execSQL(
                    "UPDATE recipes SET sourceUrl = substr(sourceUrl, 1, instr(sourceUrl, '#') - 1) " +
                        "WHERE (sourceUrl LIKE '%instagram.com/%' OR sourceUrl LIKE '%instagr.am/%') " +
                        "AND instr(sourceUrl, '#') > 0",
                )
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "quick_cooking.db")
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
