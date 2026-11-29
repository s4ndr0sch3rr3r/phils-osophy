package com.example.phils_osophy.data.backup

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import com.example.phils_osophy.BuildConfig
import com.example.phils_osophy.data.local.PHILS_OSOPHY_DATABASE_VERSION
import com.example.phils_osophy.data.local.PhilsOsophyDatabase
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PortableBackupManager {
    const val MIME_TYPE = "application/zip"
    const val FILE_EXTENSION = ".philosophy-backup.zip"

    private const val DATABASE_NAME = "phils_osophy.db"
    private const val DATABASE_ENTRY = "database/$DATABASE_NAME"
    private const val METADATA_ENTRY = "metadata.properties"
    private const val FORMAT_VERSION = 1
    private const val MAX_DATABASE_BYTES = 256L * 1024L * 1024L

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
                                when (entry.name) {
                                    METADATA_ENTRY -> {
                                        metadata.load(zip)
                                        foundMetadata = true
                                    }

                                    DATABASE_ENTRY -> {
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
                replaceDatabase(appContext, stagedDatabase)
            } finally {
                stagedDatabase.delete()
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

    private fun replaceDatabase(
        context: Context,
        stagedDatabase: File
    ) {
        val targetDatabase = context.getDatabasePath(DATABASE_NAME)
        val databaseDirectory = requireNotNull(targetDatabase.parentFile) {
            "Database directory was not found."
        }
        databaseDirectory.mkdirs()

        val replacementDatabase = File(
            databaseDirectory,
            "$DATABASE_NAME.restore-ready"
        )
        val previousDatabase = File(
            databaseDirectory,
            "$DATABASE_NAME.before-restore"
        )

        replacementDatabase.delete()
        previousDatabase.delete()

        stagedDatabase.inputStream().buffered().use { input ->
            replacementDatabase.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        }
        validateDatabase(replacementDatabase)

        val currentDatabase = PhilsOsophyDatabase.getInstance(context)
        checkpointDatabase(currentDatabase)
        currentDatabase.close()
        deleteDatabaseSidecars(targetDatabase)

        var movedCurrentAside = false
        try {
            if (targetDatabase.exists()) {
                require(targetDatabase.renameTo(previousDatabase)) {
                    "Could not prepare the current database for restore."
                }
                movedCurrentAside = true
            }

            require(replacementDatabase.renameTo(targetDatabase)) {
                "Could not install the restored database."
            }

            previousDatabase.delete()
            deleteDatabaseSidecars(targetDatabase)
        } catch (error: Throwable) {
            if (movedCurrentAside && !targetDatabase.exists()) {
                previousDatabase.renameTo(targetDatabase)
            }
            replacementDatabase.delete()
            throw error
        }
    }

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

    private fun deleteDatabaseSidecars(databaseFile: File) {
        File(databaseFile.path + "-wal").delete()
        File(databaseFile.path + "-shm").delete()
        File(databaseFile.path + "-journal").delete()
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
