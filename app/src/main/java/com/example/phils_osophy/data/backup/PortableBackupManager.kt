package com.example.phils_osophy.data.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.phils_osophy.BuildConfig
import com.example.phils_osophy.data.local.LocalMediaImageStorage
import com.example.phils_osophy.data.local.PHILS_OSOPHY_DATABASE_VERSION
import com.example.phils_osophy.data.local.PhilsOsophyDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.time.LocalDate
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PortableBackupManager {
    const val MIME_TYPE = "application/zip"
    const val FILE_EXTENSION = ".philosophy-backup.zip"
    const val DEFAULT_FILE_NAME = "phils-osophy-backup$FILE_EXTENSION"

    private const val DATABASE_NAME = "phils_osophy.db"
    private const val DATABASE_ENTRY = "database/$DATABASE_NAME"
    private const val LEGACY_DATABASE_ENTRY = DATABASE_NAME
    private const val METADATA_ENTRY = "metadata.properties"
    private const val MEDIA_IMAGE_PREFIX = "media-images/"
    private const val FORMAT_VERSION = 1
    private const val MAX_DATABASE_BYTES = 256L * 1024L * 1024L
    private const val MAX_MEDIA_IMAGE_BYTES = 32L * 1024L * 1024L
    private const val BACKUP_SCHEMA = "portable_backup"
    private const val BACKUP_PREFERENCES = "portable_backup_preferences"
    private const val DESTINATION_URI_KEY = "destination_uri"
    private const val LAST_AUTOMATIC_BACKUP_DATE_KEY = "last_automatic_backup_date"

    private val primaryKeyUnionTables = listOf(
        "saved_movies",
        "saved_series",
        "saved_books",
        "saved_recipes",
        "watched_episodes",
        "note_folders",
        "notes"
    )

    fun configuredBackupUri(context: Context): Uri? =
        context.applicationContext
            .getSharedPreferences(BACKUP_PREFERENCES, Context.MODE_PRIVATE)
            .getString(DESTINATION_URI_KEY, null)
            ?.takeIf { value -> value.isNotBlank() }
            ?.let(Uri::parse)

    fun configureBackupDestination(
        context: Context,
        destination: Uri
    ): Result<Unit> = runCatching {
        val appContext = context.applicationContext
        appContext.contentResolver.takePersistableUriPermission(
            destination,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        appContext
            .getSharedPreferences(BACKUP_PREFERENCES, Context.MODE_PRIVATE)
            .edit()
            .putString(DESTINATION_URI_KEY, destination.toString())
            .apply()
    }

    suspend fun exportConfiguredBackup(
        context: Context
    ): Result<Unit> {
        val destination = configuredBackupUri(context)
            ?: return Result.failure(
                IllegalStateException(
                    "Choose the OneDrive backup file first."
                )
            )
        return exportBackup(
            context = context,
            destination = destination
        )
    }

    suspend fun runDailyBackupIfDue(
        context: Context
    ): Result<Boolean> {
        val appContext = context.applicationContext
        val destination = configuredBackupUri(appContext)
            ?: return Result.success(false)
        val preferences = appContext.getSharedPreferences(
            BACKUP_PREFERENCES,
            Context.MODE_PRIVATE
        )
        val today = LocalDate.now().toString()
        if (
            preferences.getString(
                LAST_AUTOMATIC_BACKUP_DATE_KEY,
                null
            ) == today
        ) {
            return Result.success(false)
        }

        val result = exportBackup(
            context = appContext,
            destination = destination
        )
        if (result.isSuccess) {
            preferences.edit()
                .putString(
                    LAST_AUTOMATIC_BACKUP_DATE_KEY,
                    today
                )
                .apply()
        }
        return result.map { true }
    }

    fun lastAutomaticBackupDate(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(BACKUP_PREFERENCES, Context.MODE_PRIVATE)
            .getString(LAST_AUTOMATIC_BACKUP_DATE_KEY, null)

    suspend fun exportBackup(
        context: Context,
        destination: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val database = PhilsOsophyDatabase.getInstance(appContext)

            checkpointDatabase(database)

            val databaseFile = appContext.getDatabasePath(DATABASE_NAME)
            require(databaseFile.isFile) {
                "Database file was not found."
            }

            val snapshot = File.createTempFile(
                "phils-osophy-backup-",
                ".db",
                appContext.cacheDir
            )

            try {
                databaseFile.inputStream().buffered().use { input ->
                    snapshot.outputStream().buffered().use { output ->
                        input.copyTo(output)
                    }
                }

                appContext.contentResolver
                    .openOutputStream(destination, "wt")
                    ?.let(::BufferedOutputStream)
                    ?.use { output ->
                        ZipOutputStream(output).use { zip ->
                            val metadata = Properties().apply {
                                setProperty("formatVersion", FORMAT_VERSION.toString())
                                setProperty(
                                    "databaseVersion",
                                    PHILS_OSOPHY_DATABASE_VERSION.toString()
                                )
                                setProperty(
                                    "createdAtEpochMillis",
                                    System.currentTimeMillis().toString()
                                )
                                setProperty("appVersionName", BuildConfig.VERSION_NAME)
                                setProperty("applicationId", BuildConfig.APPLICATION_ID)
                            }

                            zip.putNextEntry(ZipEntry(METADATA_ENTRY))
                            metadata.store(zip, "Phil's-osophy portable backup")
                            zip.closeEntry()

                            zip.putNextEntry(ZipEntry(DATABASE_ENTRY))
                            snapshot.inputStream().buffered().use { input ->
                                input.copyTo(zip)
                            }
                            zip.closeEntry()

                            LocalMediaImageStorage.directory(appContext)
                                .listFiles()
                                .orEmpty()
                                .filter { file -> file.isFile }
                                .forEach { file ->
                                    zip.putNextEntry(
                                        ZipEntry(MEDIA_IMAGE_PREFIX + file.name)
                                    )
                                    file.inputStream().buffered().use { input ->
                                        input.copyTo(zip)
                                    }
                                    zip.closeEntry()
                                }
                        }
                    }
                    ?: error("Could not open the selected backup destination.")
            } finally {
                snapshot.delete()
            }
        }
    }

    suspend fun restoreBackup(
        context: Context,
        source: Uri
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val stagedDatabase = File.createTempFile(
                "phils-osophy-restore-",
                ".db",
                appContext.cacheDir
            )
            val stagedImagesDirectory = File(
                appContext.cacheDir,
                "phils-osophy-restore-images-${System.nanoTime()}"
            ).apply { mkdirs() }
            val metadata = Properties()
            var foundMetadata = false
            var foundDatabase = false

            try {
                appContext.contentResolver
                    .openInputStream(source)
                    ?.let(::BufferedInputStream)
                    ?.use { input ->
                        ZipInputStream(input).use { zip ->
                            while (true) {
                                val entry = zip.nextEntry ?: break
                                when {
                                    entry.name == METADATA_ENTRY -> {
                                        metadata.load(zip)
                                        foundMetadata = true
                                    }

                                    isDatabaseEntry(entry.name) -> {
                                        require(!foundDatabase) {
                                            "The backup contains more than one database."
                                        }
                                        stagedDatabase.outputStream()
                                            .buffered()
                                            .use { output ->
                                                copyWithLimit(
                                                    input = zip,
                                                    output = output,
                                                    limitBytes = MAX_DATABASE_BYTES
                                                )
                                            }
                                        foundDatabase = true
                                    }

                                    isMediaImageEntry(entry.name) -> {
                                        val fileName = entry.name
                                            .removePrefix(MEDIA_IMAGE_PREFIX)
                                        require(fileName.isNotBlank()) {
                                            "Backup contains an invalid image entry."
                                        }
                                        val stagedImage = File(
                                            stagedImagesDirectory,
                                            fileName
                                        )
                                        stagedImage.outputStream()
                                            .buffered()
                                            .use { output ->
                                                copyWithLimit(
                                                    input = zip,
                                                    output = output,
                                                    limitBytes = MAX_MEDIA_IMAGE_BYTES
                                                )
                                            }
                                    }
                                }
                                zip.closeEntry()
                            }
                        }
                    }
                    ?: error("Could not open the selected backup file.")

                require(foundMetadata) {
                    "This file is not a Phil's-osophy backup."
                }
                require(foundDatabase && stagedDatabase.length() > 0L) {
                    "The backup does not contain a database."
                }

                val formatVersion = metadata
                    .getProperty("formatVersion")
                    ?.toIntOrNull()
                    ?: error("Backup format information is missing.")
                require(formatVersion == FORMAT_VERSION) {
                    "Unsupported backup format version: $formatVersion."
                }

                val applicationId = metadata.getProperty("applicationId")
                require(
                    applicationId == null ||
                        applicationId == BuildConfig.APPLICATION_ID
                ) {
                    "This backup belongs to a different application."
                }

                validateDatabase(stagedDatabase)
                mergeDatabase(appContext, stagedDatabase)
                mergeMediaImages(appContext, stagedImagesDirectory)
            } finally {
                stagedDatabase.delete()
                stagedImagesDirectory.deleteRecursively()
            }
        }
    }

    fun restartApplication(context: Context) {
        val appContext = context.applicationContext
        val launchIntent = appContext.packageManager
            .getLaunchIntentForPackage(appContext.packageName)
            ?: return
        val component = launchIntent.component ?: return
        val restartIntent = Intent.makeRestartActivityTask(component).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(restartIntent)
        Process.killProcess(Process.myPid())
    }

    private fun mergeDatabase(
        context: Context,
        stagedDatabase: File
    ) {
        val roomDatabase = PhilsOsophyDatabase.getInstance(context)
        checkpointDatabase(roomDatabase)

        val database = roomDatabase.openHelper.writableDatabase
        var attached = false
        try {
            database.execSQL(
                "ATTACH DATABASE ? AS $BACKUP_SCHEMA",
                arrayOf(stagedDatabase.absolutePath)
            )
            attached = true

            database.beginTransaction()
            try {
                primaryKeyUnionTables.forEach { tableName ->
                    mergeByPrimaryKey(
                        database = database,
                        tableName = tableName
                    )
                }
                mergeGames(database)

                if (tableExists(database, "main", "profile_stats_cache")) {
                    database.execSQL("DELETE FROM main.profile_stats_cache")
                }

                database.setTransactionSuccessful()
            } finally {
                database.endTransaction()
            }
        } finally {
            if (attached) {
                database.execSQL("DETACH DATABASE $BACKUP_SCHEMA")
            }
        }
    }

    private fun mergeByPrimaryKey(
        database: SupportSQLiteDatabase,
        tableName: String
    ) {
        if (!tableExists(database, BACKUP_SCHEMA, tableName)) {
            return
        }

        val commonColumns = commonColumns(
            database = database,
            tableName = tableName
        )
        require(commonColumns.isNotEmpty()) {
            "Backup table $tableName has no compatible columns."
        }

        val columnsSql = commonColumns.joinToString(", ") { column ->
            quoteIdentifier(column)
        }

        database.execSQL(
            "INSERT OR IGNORE INTO main.${quoteIdentifier(tableName)} " +
                "($columnsSql) " +
                "SELECT $columnsSql FROM $BACKUP_SCHEMA.${quoteIdentifier(tableName)}"
        )
    }

    private fun mergeGames(database: SupportSQLiteDatabase) {
        val tableName = "saved_games"
        if (!tableExists(database, BACKUP_SCHEMA, tableName)) {
            return
        }

        val commonColumns = commonColumns(
            database = database,
            tableName = tableName
        ).filterNot { column ->
            column == "id"
        }

        require("name" in commonColumns) {
            "Backup games are missing their names."
        }

        val columnsSql = commonColumns.joinToString(", ") { column ->
            quoteIdentifier(column)
        }
        val sourceColumnsSql = commonColumns.joinToString(", ") { column ->
            "source.${quoteIdentifier(column)}"
        }

        database.execSQL(
            "INSERT INTO main.${quoteIdentifier(tableName)} ($columnsSql) " +
                "SELECT $sourceColumnsSql " +
                "FROM $BACKUP_SCHEMA.${quoteIdentifier(tableName)} AS source " +
                "WHERE NOT EXISTS (" +
                "SELECT 1 FROM main.${quoteIdentifier(tableName)} AS current " +
                "WHERE lower(trim(current.name)) = lower(trim(source.name))" +
                ") AND source.rowid = (" +
                "SELECT MIN(candidate.rowid) " +
                "FROM $BACKUP_SCHEMA.${quoteIdentifier(tableName)} AS candidate " +
                "WHERE lower(trim(candidate.name)) = lower(trim(source.name))" +
                ")"
        )
    }

    private fun commonColumns(
        database: SupportSQLiteDatabase,
        tableName: String
    ): List<String> {
        val destinationColumns = tableColumns(
            database = database,
            schemaName = "main",
            tableName = tableName
        )
        val backupColumns = tableColumns(
            database = database,
            schemaName = BACKUP_SCHEMA,
            tableName = tableName
        )

        return destinationColumns.filter { column ->
            column in backupColumns
        }
    }

    private fun tableColumns(
        database: SupportSQLiteDatabase,
        schemaName: String,
        tableName: String
    ): List<String> = database.query(
        "PRAGMA $schemaName.table_info(${quoteIdentifier(tableName)})"
    ).use { cursor ->
        val nameColumnIndex = cursor.getColumnIndexOrThrow("name")
        buildList {
            while (cursor.moveToNext()) {
                add(cursor.getString(nameColumnIndex))
            }
        }
    }

    private fun tableExists(
        database: SupportSQLiteDatabase,
        schemaName: String,
        tableName: String
    ): Boolean = database.query(
        "SELECT 1 FROM $schemaName.sqlite_master " +
            "WHERE type = 'table' AND name = ? LIMIT 1",
        arrayOf(tableName)
    ).use { cursor ->
        cursor.moveToFirst()
    }

    private fun isDatabaseEntry(entryName: String): Boolean =
        entryName == DATABASE_ENTRY ||
            entryName == LEGACY_DATABASE_ENTRY

    private fun isMediaImageEntry(entryName: String): Boolean {
        if (!entryName.startsWith(MEDIA_IMAGE_PREFIX)) {
            return false
        }
        val fileName = entryName.removePrefix(MEDIA_IMAGE_PREFIX)
        return fileName.isNotBlank() &&
            '/' !in fileName &&
            '\\' !in fileName &&
            fileName != "." &&
            fileName != ".."
    }

    private fun mergeMediaImages(
        context: Context,
        stagedImagesDirectory: File
    ) {
        val destinationDirectory = LocalMediaImageStorage.directory(context)
        stagedImagesDirectory.listFiles().orEmpty()
            .filter { file -> file.isFile }
            .forEach { source ->
                val destination = File(destinationDirectory, source.name)
                if (!destination.exists()) {
                    source.copyTo(destination)
                }
            }
    }

    private fun quoteIdentifier(identifier: String): String =
        "`" + identifier.replace("`", "``") + "`"

    private fun checkpointDatabase(database: PhilsOsophyDatabase) {
        database.openHelper.writableDatabase
            .query("PRAGMA wal_checkpoint(FULL)")
            .use { cursor ->
                if (cursor.moveToFirst() && cursor.getInt(0) != 0) {
                    error("Database is busy. Try again.")
                }
            }
    }

    private fun validateDatabase(databaseFile: File) {
        val database = SQLiteDatabase.openDatabase(
            databaseFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        try {
            val userVersion = database.rawQuery(
                "PRAGMA user_version",
                null
            ).use { cursor ->
                if (!cursor.moveToFirst()) {
                    0
                } else {
                    cursor.getInt(0)
                }
            }

            require(userVersion in 1..PHILS_OSOPHY_DATABASE_VERSION) {
                if (userVersion > PHILS_OSOPHY_DATABASE_VERSION) {
                    "This backup was created by a newer app version."
                } else {
                    "The backup database version is invalid."
                }
            }

            val hasSavedMoviesTable = database.rawQuery(
                "SELECT 1 FROM sqlite_master " +
                    "WHERE type = 'table' AND name = 'saved_movies' LIMIT 1",
                null
            ).use { cursor ->
                cursor.moveToFirst()
            }

            require(hasSavedMoviesTable) {
                "The selected file is not a valid Phil's-osophy database."
            }
        } finally {
            database.close()
        }
    }

    private fun copyWithLimit(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        limitBytes: Long
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L

        while (true) {
            val count = input.read(buffer)
            if (count < 0) {
                break
            }
            total += count
            require(total <= limitBytes) {
                "Backup database is unexpectedly large."
            }
            output.write(buffer, 0, count)
        }
    }
}
