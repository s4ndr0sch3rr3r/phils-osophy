package com.example.phils_osophy.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException

enum class ManualMediaKind {
    MOVIE,
    SERIES,
    BOOK
}

data class ManualMetadataValues(
    val title: String,
    val creators: String = "",
    val description: String = "",
    val releaseDate: String = "",
    val length: Int = 0,
    val addedAtEpochMillis: Long = System.currentTimeMillis(),
    val localImageFile: String = ""
)

@Composable
fun ManualMetadataDialog(
    kind: ManualMediaKind,
    initialValues: ManualMetadataValues,
    dialogTitle: String,
    confirmLabel: String,
    onConfirm: (ManualMetadataValues) -> Unit,
    onCancel: () -> Unit
) {
    var title by remember(initialValues) { mutableStateOf(initialValues.title) }
    var creators by remember(initialValues) { mutableStateOf(initialValues.creators) }
    var description by remember(initialValues) {
        mutableStateOf(initialValues.description)
    }
    var releaseDate by remember(initialValues) {
        mutableStateOf(initialValues.releaseDate)
    }
    var length by remember(initialValues) {
        mutableStateOf(
            initialValues.length.takeIf { it > 0 }?.toString().orEmpty()
        )
    }
    var addedDate by remember(initialValues) {
        mutableStateOf(formatManualAddedDate(initialValues.addedAtEpochMillis))
    }
    var localImageFile by remember(initialValues) {
        mutableStateOf(initialValues.localImageFile)
    }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(dialogTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (kind == ManualMediaKind.SERIES) "Series title" else "Title") },
                    singleLine = true
                )

                if (kind == ManualMediaKind.BOOK) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = creators,
                        onValueChange = { creators = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Author(s)") },
                        singleLine = true
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = addedDate,
                    onValueChange = { addedDate = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Date added (YYYY-MM-DD)") },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = releaseDate,
                    onValueChange = { releaseDate = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (kind == ManualMediaKind.BOOK) {
                                "First publication year"
                            } else if (kind == ManualMediaKind.SERIES) {
                                "First air date (YYYY-MM-DD)"
                            } else {
                                "Release date (YYYY-MM-DD)"
                            }
                        )
                    },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = length,
                    onValueChange = { value ->
                        length = value.filter { character -> character.isDigit() }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            when (kind) {
                                ManualMediaKind.MOVIE -> "Runtime (minutes)"
                                ManualMediaKind.SERIES -> "Episode runtime (minutes)"
                                ManualMediaKind.BOOK -> "Page count"
                            }
                        )
                    },
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(10.dp))
                LocalImagePickerField(
                    currentImageFile = localImageFile,
                    onImageSelected = { fileName ->
                        localImageFile = fileName
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Description") },
                    minLines = 3,
                    maxLines = 6
                )

                validationMessage?.let { message ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isBlank()) {
                        validationMessage = "Title is required."
                        return@Button
                    }

                    val addedAt = try {
                        parseManualAddedDate(addedDate)
                    } catch (_: DateTimeParseException) {
                        validationMessage = "Date added must use YYYY-MM-DD."
                        return@Button
                    }

                    val cleanReleaseDate = releaseDate.trim()
                    if (kind == ManualMediaKind.BOOK && cleanReleaseDate.isNotBlank()) {
                        val year = cleanReleaseDate.toIntOrNull()
                        if (year == null || year !in 1..9999) {
                            validationMessage = "Publication year must be a valid year."
                            return@Button
                        }
                    } else if (cleanReleaseDate.isNotBlank()) {
                        try {
                            LocalDate.parse(cleanReleaseDate)
                        } catch (_: DateTimeParseException) {
                            validationMessage = "Release date must use YYYY-MM-DD."
                            return@Button
                        }
                    }

                    onConfirm(
                        ManualMetadataValues(
                            title = cleanTitle,
                            creators = creators.trim(),
                            description = description.trim(),
                            releaseDate = cleanReleaseDate,
                            length = length.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            addedAtEpochMillis = addedAt,
                            localImageFile = localImageFile
                        )
                    )
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    )
}

fun formatManualAddedDate(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp.coerceAtLeast(0L))
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toString()

fun parseManualAddedDate(value: String): Long =
    LocalDate.parse(value.trim())
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()
