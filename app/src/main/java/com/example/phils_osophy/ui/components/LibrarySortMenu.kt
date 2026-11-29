package com.example.phils_osophy.ui.components

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

data class LibrarySortOption(
    val key: String,
    val label: String
)

@Composable
fun rememberLibrarySortSelection(
    preferenceKey: String,
    defaultKey: String
): MutableState<String> {
    val context = LocalContext.current.applicationContext
    val preferences = remember(context) {
        context.getSharedPreferences(
            "library_sort_preferences",
            android.content.Context.MODE_PRIVATE
        )
    }
    val initialValue = remember(preferenceKey, defaultKey, preferences) {
        preferences.getString(preferenceKey, null) ?: defaultKey
    }

    return remember(preferenceKey, preferences, initialValue) {
        PersistentSortState(
            initialValue = initialValue,
            onChanged = { selectedKey ->
                preferences.edit()
                    .putString(preferenceKey, selectedKey)
                    .apply()
            }
        )
    }
}

private class PersistentSortState(
    initialValue: String,
    private val onChanged: (String) -> Unit
) : MutableState<String> {
    private val delegate = mutableStateOf(initialValue)

    override var value: String
        get() = delegate.value
        set(value) {
            if (delegate.value != value) {
                delegate.value = value
                onChanged(value)
            }
        }

    override fun component1(): String = value

    override fun component2(): (String) -> Unit = { value = it }
}

@Composable
fun LibrarySortMenu(
    selectedKey: String,
    options: List<LibrarySortOption>,
    onSelected: (String) -> Unit
) {
    val expanded = remember { mutableStateOf(false) }
    val selectedLabel = options
        .firstOrNull { option -> option.key == selectedKey }
        ?.label
        ?: options.firstOrNull()?.label
        ?: "Sort"

    TextButton(onClick = { expanded.value = true }) {
        Text("Sort: $selectedLabel")
    }

    DropdownMenu(
        expanded = expanded.value,
        onDismissRequest = { expanded.value = false }
    ) {
        options.forEach { option ->
            DropdownMenuItem(
                text = {
                    Text(
                        if (option.key == selectedKey) {
                            "✓ ${option.label}"
                        } else {
                            option.label
                        }
                    )
                },
                onClick = {
                    onSelected(option.key)
                    expanded.value = false
                }
            )
        }
    }
}
