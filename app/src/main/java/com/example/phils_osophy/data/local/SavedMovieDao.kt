package com.example.phils_osophy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMovieDao {

    @Query(
        "SELECT * FROM saved_movies " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeAll(): Flow<List<SavedMovieEntity>>

    @Query("SELECT * FROM saved_movies")
    suspend fun getAll(): List<SavedMovieEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(movie: SavedMovieEntity)

    @Query("SELECT COALESCE(MIN(id), 0) - 1 FROM saved_movies WHERE id <= 0")
    suspend fun nextManualId(): Int

    @Query(
        "UPDATE saved_movies SET " +
            "title = :title, overview = :overview, releaseDate = :releaseDate, " +
            "runtimeMinutes = :runtimeMinutes, localImageFile = :localImageFile, " +
            "addedAtEpochMillis = :addedAtEpochMillis, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :movieId"
    )
    suspend fun updateMetadata(
        movieId: Int,
        title: String,
        overview: String,
        releaseDate: String,
        runtimeMinutes: Int,
        addedAtEpochMillis: Long,
        localImageFile: String
    )

    @Query(
        "UPDATE saved_movies " +
            "SET isFavorite = :isFavorite, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :movieId"
    )
    suspend fun updateFavorite(
        movieId: Int,
        isFavorite: Boolean
    )

    @Query(
        "UPDATE saved_movies " +
            "SET userRating = :userRating, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :movieId"
    )
    suspend fun updateRating(
        movieId: Int,
        userRating: Int
    )

    @Query(
        "UPDATE saved_movies " +
            "SET note = :note, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :movieId"
    )
    suspend fun updateNote(
        movieId: Int,
        note: String
    )

    @Query(
        "UPDATE saved_movies SET isNextWatch = :isNextWatch, " +
            "nextWatchAddedAtEpochMillis = CASE WHEN :isNextWatch = 1 THEN " +
            "CAST(strftime('%s', 'now') AS INTEGER) * 1000 ELSE NULL END, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :movieId"
    )
    suspend fun updateNextWatch(movieId: Int, isNextWatch: Boolean)

    @Query("DELETE FROM saved_movies WHERE id = :movieId")
    suspend fun deleteById(movieId: Int)
}
