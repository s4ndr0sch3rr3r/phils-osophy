package com.example.phils_osophy.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey
    val key: String,
    val name: String,
    @ColumnInfo(defaultValue = "0")
    val createdAtEpochMillis: Long,
    @ColumnInfo(defaultValue = "0")
    val updatedAtEpochMillis: Long = createdAtEpochMillis
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey
    val key: String,
    val folderKey: String?,
    val title: String,
    val type: String,
    @ColumnInfo(defaultValue = "''")
    val content: String = "",
    @ColumnInfo(defaultValue = "0")
    val createdAtEpochMillis: Long,
    @ColumnInfo(defaultValue = "0")
    val updatedAtEpochMillis: Long = createdAtEpochMillis
)

enum class NoteType {
    TEXT,
    TODO
}
