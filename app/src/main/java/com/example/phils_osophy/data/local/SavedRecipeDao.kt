package com.example.phils_osophy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedRecipeDao {

    @Query(
        "SELECT * FROM saved_recipes " +
            "WHERE status = 'IN_PROGRESS' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeInProgress(): Flow<List<SavedRecipeEntity>>

    @Query(
        "SELECT * FROM saved_recipes " +
            "WHERE status = 'FINISHED' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeFinished(): Flow<List<SavedRecipeEntity>>

    @Query(
        "SELECT * FROM saved_recipes " +
            "WHERE status = 'TO_TRY' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeToTry(): Flow<List<SavedRecipeEntity>>

    @Query(
        "SELECT * FROM saved_recipes " +
            "WHERE status = 'STOPPED' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeStopped(): Flow<List<SavedRecipeEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(recipe: SavedRecipeEntity)

    @Query(
        "UPDATE saved_recipes SET " +
            "status = :status, " +
            "finishedAtEpochMillis = CASE " +
            "WHEN :status = 'FINISHED' THEN COALESCE(" +
            "finishedAtEpochMillis, CAST(strftime('%s', 'now') AS INTEGER) * 1000) " +
            "ELSE NULL END, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :recipeKey"
    )
    suspend fun updateStatus(recipeKey: String, status: String)

    @Query(
        "UPDATE saved_recipes " +
            "SET isFavorite = :isFavorite, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :recipeKey"
    )
    suspend fun updateFavorite(recipeKey: String, isFavorite: Boolean)

    @Query(
        "UPDATE saved_recipes SET " +
            "difficulty = :difficulty, " +
            "prepTimeMinutes = :prepTimeMinutes, " +
            "totalTimeMinutes = :totalTimeMinutes, " +
            "ingredients = :ingredients, " +
            "cookingSteps = :cookingSteps, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :recipeKey"
    )
    suspend fun updateDetails(
        recipeKey: String,
        difficulty: String,
        prepTimeMinutes: Int,
        totalTimeMinutes: Int,
        ingredients: String,
        cookingSteps: String
    )

    @Query(
        "UPDATE saved_recipes SET localImageFile = :localImageFile, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :recipeKey"
    )
    suspend fun updateImage(recipeKey: String, localImageFile: String)

    @Query("DELETE FROM saved_recipes WHERE `key` = :recipeKey")
    suspend fun deleteByKey(recipeKey: String)
}
