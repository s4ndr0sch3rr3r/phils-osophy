package com.example.phils_osophy.data.local

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

object LocalMediaImageStorage {
    const val DIRECTORY_NAME = "media_images"

    fun directory(context: Context): File =
        File(context.filesDir, DIRECTORY_NAME).apply { mkdirs() }

    fun resolve(context: Context, fileName: String): File? {
        if (fileName.isBlank()) return null
        val file = File(directory(context), fileName)
        return file.takeIf { it.isFile }
    }

    fun importImage(context: Context, source: Uri): String {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(source).orEmpty()
        val extension = when (mimeType.lowercase()) {
            "image/jpeg" -> ".jpg"
            "image/png" -> ".png"
            "image/webp" -> ".webp"
            "image/gif" -> ".gif"
            else -> ".img"
        }
        val fileName = UUID.randomUUID().toString() + extension
        val destination = File(directory(context), fileName)

        resolver.openInputStream(source)?.use { input ->
            destination.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        } ?: error("Could not open the selected image.")

        require(destination.length() > 0L) {
            "The selected image is empty."
        }
        return fileName
    }
}
