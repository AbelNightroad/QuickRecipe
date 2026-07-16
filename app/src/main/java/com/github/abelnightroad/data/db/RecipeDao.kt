package com.github.abelnightroad.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RecipeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<RecipeEntity>)

    @Transaction
    suspend fun replaceAll(entities: List<RecipeEntity>) {
        deleteAll()
        insertAll(entities)
    }

    @Update
    suspend fun update(entity: RecipeEntity)

    @Delete
    suspend fun delete(entity: RecipeEntity)

    @Query("SELECT * FROM recipes ORDER BY title COLLATE NOCASE ASC")
    fun observeAllByName(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes ORDER BY cuisine COLLATE NOCASE ASC, title COLLATE NOCASE ASC")
    fun observeAllByCuisine(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id")
    fun getById(id: Long): Flow<RecipeEntity?>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getByIdOneShot(id: Long): RecipeEntity?

    @Query("SELECT * FROM recipes")
    suspend fun getAll(): List<RecipeEntity>

    @Query("DELETE FROM recipes")
    suspend fun deleteAll()

    fun observeAllSorted(sortKey: SortKey): Flow<List<RecipeEntity>> = when (sortKey) {
        SortKey.NAME -> observeAllByName()
        SortKey.CUISINE -> observeAllByCuisine()
    }
}
