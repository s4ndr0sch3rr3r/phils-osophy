package com.example.phils_osophy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedSeriesDao {

    @Query(
        "SELECT * FROM saved_series " +
            "WHERE status = 'IN_PROGRESS' " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeInProgress(): Flow<List<SavedSeriesEntity>>

    @Query(
        "SELECT * FROM saved_series " +
            "WHERE status = 'FINISHED' " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeFinished(): Flow<List<SavedSeriesEntity>>

    @Query(
        "SELECT * FROM saved_series " +
            "WHERE status = 'TO_WATCH' " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeToWatch(): Flow<List<SavedSeriesEntity>>

    @Query(
        "SELECT * FROM saved_series " +
            "WHERE status = 'STOPPED' " +
            "ORDER BY name COLLATE NOCASE ASC"
    )
    fun observeStopped(): Flow<List<SavedSeriesEntity>>

    @Query("SELECT * FROM saved_series WHERE id = :seriesId LIMIT 1")
    suspend fun getById(seriesId: Int): SavedSeriesEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(series: SavedSeriesEntity)

    @Query("SELECT COALESCE(MIN(id), 0) - 1 FROM saved_series WHERE id <= 0")
    suspend fun nextManualId(): Int

    @Query(
        "UPDATE saved_series SET " +
            "name = :name, overview = :overview, firstAirDate = :firstAirDate, " +
            "episodeRuntimeMinutes = :episodeRuntimeMinutes, " +
            "localImageFile = :localImageFile, addedAtEpochMillis = :addedAtEpochMillis, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun updateMetadata(
        seriesId: Int,
        name: String,
        overview: String,
        firstAirDate: String,
        episodeRuntimeMinutes: Int,
        addedAtEpochMillis: Long,
        localImageFile: String
    )

    @Query(
        "UPDATE saved_series " +
            "SET status = :status, " +
            "finishedAtEpochMillis = CASE " +
            "WHEN :status = 'FINISHED' THEN COALESCE(" +
            "finishedAtEpochMillis, CAST(strftime('%s', 'now') AS INTEGER) * 1000) " +
            "ELSE NULL END, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun updateStatus(
        seriesId: Int,
        status: String
    )

    @Query(
        "UPDATE saved_series " +
            "SET isFavorite = :isFavorite, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun updateFavorite(
        seriesId: Int,
        isFavorite: Boolean
    )

    @Query(
        "UPDATE saved_series SET userRating = :userRating, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun updateRating(seriesId: Int, userRating: Int)

    @Query(
        "UPDATE saved_series " +
            "SET note = :note, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun updateNote(
        seriesId: Int,
        note: String
    )

    @Query(
        "UPDATE saved_series SET " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE id = :seriesId"
    )
    suspend fun touch(seriesId: Int)

    @Query("DELETE FROM saved_series WHERE id = :seriesId")
    suspend fun deleteById(seriesId: Int)
}
