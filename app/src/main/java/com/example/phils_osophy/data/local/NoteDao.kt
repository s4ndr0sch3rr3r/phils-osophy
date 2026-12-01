package com.example.phils_osophy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM note_folders ORDER BY updatedAtEpochMillis DESC, name COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAtEpochMillis DESC, title COLLATE NOCASE ASC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolder(folder: NoteFolderEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNote(note: NoteEntity)

    @Query(
        "UPDATE note_folders SET name = :name, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :key"
    )
    suspend fun renameFolder(key: String, name: String)

    @Query(
        "UPDATE notes SET title = :title, content = :content, folderKey = :folderKey, " +
            "updatedAtEpochMillis = CAST(strftime('%s', 'now') AS INTEGER) * 1000 " +
            "WHERE `key` = :key"
    )
    suspend fun updateNote(
        key: String,
        title: String,
        content: String,
        folderKey: String?
    )

    @Query("DELETE FROM notes WHERE `key` = :key")
    suspend fun deleteNote(key: String)

    @Query("DELETE FROM notes WHERE folderKey = :folderKey")
    suspend fun deleteNotesInFolder(folderKey: String)

    @Query("DELETE FROM note_folders WHERE `key` = :key")
    suspend fun deleteFolder(key: String)
}
