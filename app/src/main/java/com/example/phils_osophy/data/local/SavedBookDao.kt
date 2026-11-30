package com.example.phils_osophy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedBookDao {

    @Query(
        "SELECT * FROM saved_books " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeAll(): Flow<List<SavedBookEntity>>

    @Query(
        "SELECT * FROM saved_books " +
            "WHERE status = 'IN_PROGRESS' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeInProgress(): Flow<List<SavedBookEntity>>

    @Query(
        "SELECT * FROM saved_books " +
            "WHERE status = 'FINISHED' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeFinished(): Flow<List<SavedBookEntity>>

    @Query(
        "SELECT * FROM saved_books " +
            "WHERE status = 'TO_READ' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeToRead(): Flow<List<SavedBookEntity>>

    @Query(
        "SELECT * FROM saved_books " +
            "WHERE status = 'ABANDONED' " +
            "ORDER BY title COLLATE NOCASE ASC"
    )
    fun observeAbandoned(): Flow<List<SavedBookEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(book: SavedBookEntity)

    @Query(
        "UPDATE saved_books SET " +
            "title = :title, authors = :authors, description = :description, " +
            "firstPublishYear = :firstPublishYear, pageCount = :pageCount, " +
            "localImageFile = :localImageFile, addedAtEpochMillis = :addedAtEpochMillis, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :bookKey"
    )
    suspend fun updateMetadata(
        bookKey: String,
        title: String,
        authors: String,
        description: String,
        firstPublishYear: Int?,
        pageCount: Int,
        addedAtEpochMillis: Long,
        localImageFile: String
    )

    @Query(
        "UPDATE saved_books " +
            "SET status = :status, " +
            "readingProgressPercent = :readingProgressPercent, " +
            "finishedAtEpochMillis = :finishedAtEpochMillis, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :bookKey"
    )
    suspend fun updateReadingState(
        bookKey: String,
        status: String,
        readingProgressPercent: Int,
        finishedAtEpochMillis: Long?
    )

    @Query(
        "UPDATE saved_books " +
            "SET isFavorite = :isFavorite, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :bookKey"
    )
    suspend fun updateFavorite(
        bookKey: String,
        isFavorite: Boolean
    )

    @Query(
        "UPDATE saved_books SET userRating = :userRating, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :bookKey"
    )
    suspend fun updateRating(bookKey: String, userRating: Int)

    @Query(
        "UPDATE saved_books " +
            "SET note = :note, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :bookKey"
    )
    suspend fun updateNote(
        bookKey: String,
        note: String
    )

    @Query("DELETE FROM saved_books WHERE `key` = :bookKey")
    suspend fun deleteByKey(bookKey: String)
}
