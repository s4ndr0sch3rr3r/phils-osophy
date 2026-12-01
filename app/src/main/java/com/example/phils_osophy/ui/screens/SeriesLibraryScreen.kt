package com.example.phils_osophy.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.phils_osophy.data.local.LocalMediaImageStorage
import com.example.phils_osophy.data.local.SavedSeriesEntity
import com.example.phils_osophy.data.local.SeriesCompletionTracker
import com.example.phils_osophy.data.local.SeriesStatus
import com.example.phils_osophy.data.local.WatchedEpisodeEntity
import com.example.phils_osophy.data.remote.SeriesDto
import com.example.phils_osophy.data.remote.TmdbClient
import com.example.phils_osophy.ui.components.FavoriteIcon
import com.example.phils_osophy.ui.components.LibrarySortMenu
import com.example.phils_osophy.ui.components.LibrarySortOption
import com.example.phils_osophy.ui.components.rememberLibrarySortSelection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val TMDB_LIBRARY_POSTER_BASE_URL =
    "https://image.tmdb.org/t/p/w342"

private val LibraryFavoriteColor = Color(0xFFE53935)

private val SeriesSortOptions = listOf(
    LibrarySortOption("added_desc", "Date added · newest"),
    LibrarySortOption("added_asc", "Date added · oldest"),
    LibrarySortOption("updated_desc", "Updated · newest"),
    LibrarySortOption("updated_asc", "Updated · oldest"),
    LibrarySortOption("last_watched_desc", "Last watched · newest"),
    LibrarySortOption("last_watched_asc", "Last watched · oldest"),
    LibrarySortOption("finished_desc", "Finished · newest"),
    LibrarySortOption("finished_asc", "Finished · oldest"),
    LibrarySortOption("release_desc", "First aired · newest"),
    LibrarySortOption("release_asc", "First aired · oldest"),
    LibrarySortOption("name_asc", "Name · A–Z"),
    LibrarySortOption("name_desc", "Name · Z–A"),
    LibrarySortOption("rating_desc", "Your rating · highest"),
    LibrarySortOption("rating_asc", "Your rating · lowest"),
    LibrarySortOption("tmdb_desc", "TMDB rating · highest"),
    LibrarySortOption("favorites", "Favorites first")
)

@Composable
fun SeriesLibraryScreen(
    inProgressSeries: List<SavedSeriesEntity>,
    finishedSeries: List<SavedSeriesEntity>,
    toWatchSeries: List<SavedSeriesEntity>,
    stoppedSeries: List<SavedSeriesEntity>,
    watchedEpisodes: List<WatchedEpisodeEntity>,
    onAddSeries: (SeriesDto, SeriesStatus) -> Unit,
    onAddManualSeries: (ManualMetadataValues) -> Unit,
    onSeriesClick: (Int) -> Unit,
    onFavoriteClick: (seriesId: Int, isFavorite: Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    BackHandler(onBack = onBackClick)

    var query by remember { mutableStateOf("") }
    var sortKey by rememberLibrarySortSelection(
        preferenceKey = "series",
        defaultKey = "added_desc"
    )
    var remoteSearchResults by remember {
        mutableStateOf<List<SeriesDto>>(emptyList())
    }
    var isLoading by remember { mutableStateOf(false) }
    var hasSearched by remember { mutableStateOf(false) }
    var showFavoritesOnly by remember { mutableStateOf(false) }
    var isSearchBarVisible by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingSeries by remember { mutableStateOf<SeriesDto?>(null) }
    var showManualAddDialog by remember { mutableStateOf(false) }
    val expandedSeriesSections = remember {
        mutableStateMapOf<String, Boolean>()
    }
    val applicationContext = LocalContext.current.applicationContext
    val completionTracker = remember(applicationContext) {
        SeriesCompletionTracker(applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()
    val searchBarScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                when {
                    available.y < -2f -> isSearchBarVisible = false
                    available.y > 2f -> isSearchBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    val allSavedSeries = remember(
        inProgressSeries,
        finishedSeries,
        toWatchSeries,
        stoppedSeries
    ) {
        (
            inProgressSeries +
                finishedSeries +
                toWatchSeries +
                stoppedSeries
            ).distinctBy { series -> series.id }
    }
    val savedSeriesIds = remember(allSavedSeries) {
        allSavedSeries.map { series -> series.id }.toSet()
    }
    val lastWatchedBySeries = remember(watchedEpisodes) {
        watchedEpisodes
            .groupBy { episode -> episode.seriesId }
            .mapValues { (_, episodes) ->
                episodes.maxOfOrNull { episode -> episode.watchedAtEpochMillis }
            }
    }
    val cleanQuery = query.trim()
    val localSearchResults = if (hasSearched) {
        sortSeries(
            allSavedSeries.filter { series ->
                (!showFavoritesOnly || series.isFavorite) &&
                    series.name.contains(cleanQuery, ignoreCase = true)
            },
            sortKey,
            lastWatchedBySeries
        )
    } else {
        emptyList()
    }
    val visibleRemoteResults = remoteSearchResults.filterNot { series ->
        series.id in savedSeriesIds
    }

    fun resetSearch() {
        hasSearched = false
        remoteSearchResults = emptyList()
        errorMessage = null
        isLoading = false
    }

    fun filtered(
        series: List<SavedSeriesEntity>
    ): List<SavedSeriesEntity> = sortSeries(
        series.filter { savedSeries ->
            !showFavoritesOnly || savedSeries.isFavorite
        },
        sortKey,
        lastWatchedBySeries
    )

    fun markFinishedEpisodes(
        seriesId: Int,
        status: SeriesStatus
    ) {
        if (status == SeriesStatus.FINISHED) {
            coroutineScope.launch {
                completionTracker.markAllEpisodesWatched(seriesId)
            }
        }
    }

    LaunchedEffect(query, showFavoritesOnly) {
        val submittedQuery = query.trim()

        if (submittedQuery.isBlank()) {
            resetSearch()
            return@LaunchedEffect
        }

        hasSearched = true
        errorMessage = null
        remoteSearchResults = emptyList()

        if (showFavoritesOnly) {
            isLoading = false
            return@LaunchedEffect
        }

        isLoading = true
        try {
            remoteSearchResults = TmdbClient.api
                .searchSeries(submittedQuery)
                .results
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            remoteSearchResults = emptyList()
            errorMessage = exception.localizedMessage
                ?: "Series search failed."
        } finally {
            if (query.trim() == submittedQuery && !showFavoritesOnly) {
                isLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(searchBarScrollConnection)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 66.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Series (${allSavedSeries.size})",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium
            )
            TextButton(
                onClick = {
                    showFavoritesOnly = !showFavoritesOnly
                    query = ""
                    isSearchBarVisible = true
                    resetSearch()
                }
            ) {
                FavoriteIcon(
                    isFavorite = showFavoritesOnly,
                    size = 30.dp,
                    activeColor = LibraryFavoriteColor,
                    inactiveColor = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            LibrarySortMenu(
                selectedKey = sortKey,
                options = SeriesSortOptions,
                onSelected = { sortKey = it }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedVisibility(visible = isSearchBarVisible) {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { newQuery ->
                        query = newQuery
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            if (showFavoritesOnly) {
                                "Search within favorites"
                            } else {
                                "Search for a series"
                            }
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Text(
                                    text = "×",
                                    color = LibraryFavoriteColor,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        if (!hasSearched) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                librarySectionItems(
                    title = "En cours",
                    series = inProgressSeries
                        .filter { savedSeries ->
                            !showFavoritesOnly || savedSeries.isFavorite
                        }
                        .sortedWith(
                            compareByDescending<SavedSeriesEntity> { savedSeries ->
                                lastWatchedBySeries[savedSeries.id]
                                    ?: savedSeries.updatedAtEpochMillis
                            }.thenByDescending { savedSeries ->
                                savedSeries.updatedAtEpochMillis
                            }
                        ),
                    isExpanded = expandedSeriesSections["En cours"] == true,
                    onToggleExpanded = {
                        expandedSeriesSections["En cours"] =
                            expandedSeriesSections["En cours"] != true
                    },
                    onSeriesClick = onSeriesClick,
                    onFavoriteClick = onFavoriteClick
                )
                librarySectionItems(
                    title = "Séries terminées",
                    series = filtered(finishedSeries),
                    isExpanded = expandedSeriesSections["Séries terminées"] == true,
                    onToggleExpanded = {
                        expandedSeriesSections["Séries terminées"] =
                            expandedSeriesSections["Séries terminées"] != true
                    },
                    onSeriesClick = onSeriesClick,
                    onFavoriteClick = onFavoriteClick
                )
                librarySectionItems(
                    title = "Séries à regarder",
                    series = filtered(toWatchSeries),
                    isExpanded = expandedSeriesSections["Séries à regarder"] == true,
                    onToggleExpanded = {
                        expandedSeriesSections["Séries à regarder"] =
                            expandedSeriesSections["Séries à regarder"] != true
                    },
                    onSeriesClick = onSeriesClick,
                    onFavoriteClick = onFavoriteClick
                )
                librarySectionItems(
                    title = "Séries arrêtées",
                    series = filtered(stoppedSeries),
                    isExpanded = expandedSeriesSections["Séries arrêtées"] == true,
                    onToggleExpanded = {
                        expandedSeriesSections["Séries arrêtées"] =
                            expandedSeriesSections["Séries arrêtées"] != true
                    },
                    onSeriesClick = onSeriesClick,
                    onFavoriteClick = onFavoriteClick
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (localSearchResults.isNotEmpty()) {
                    item(key = "local-series-heading") {
                        SeriesSearchHeading("In your library")
                    }
                    items(
                        items = localSearchResults,
                        key = { series -> "local-${series.id}" }
                    ) { series ->
                        LibrarySearchResult(
                            name = series.name,
                            firstAirDate = series.firstAirDate,
                            overview = series.overview,
                            posterPath = series.posterPath,
                            onImageClick = {
                                onSeriesClick(series.id)
                            }
                        )
                    }
                }

                if (!showFavoritesOnly) {
                    item(key = "tmdb-series-heading") {
                        SeriesSearchHeading("TMDB results")
                    }

                    if (isLoading) {
                        item(key = "tmdb-series-loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    errorMessage?.let { message ->
                        item(key = "tmdb-series-error") {
                            Text(
                                text = message,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    items(
                        items = visibleRemoteResults,
                        key = { series -> "remote-${series.id}" }
                    ) { series ->
                        LibrarySearchResult(
                            name = series.name,
                            firstAirDate = series.firstAirDate,
                            overview = series.overview,
                            posterPath = series.posterPath,
                            onAddClick = {
                                pendingSeries = series
                            }
                        )
                    }
                }

                if (
                    !isLoading &&
                    errorMessage == null &&
                    localSearchResults.isEmpty() &&
                    visibleRemoteResults.isEmpty()
                ) {
                    item(key = "series-empty") {
                        Text("No series found.")
                    }
                }

                if (!showFavoritesOnly && !isLoading) {
                    item(key = "series-manual-add") {
                        Button(
                            onClick = { showManualAddDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Can't find it? Add series manually")
                        }
                    }
                }
            }
        }
    }

    if (showManualAddDialog) {
        ManualMetadataDialog(
            kind = ManualMediaKind.SERIES,
            initialValues = ManualMetadataValues(title = cleanQuery),
            dialogTitle = "Add series manually",
            confirmLabel = "Add series",
            onConfirm = { values ->
                onAddManualSeries(values)
                showManualAddDialog = false
            },
            onCancel = { showManualAddDialog = false }
        )
    }

    pendingSeries?.let { series ->
        LibraryAddDialog(
            series = series,
            onAdd = { status ->
                onAddSeries(series, status)
                markFinishedEpisodes(
                    seriesId = series.id,
                    status = status
                )
                pendingSeries = null
            },
            onCancel = {
                pendingSeries = null
            }
        )
    }
}

private fun LazyListScope.librarySectionItems(
    title: String,
    series: List<SavedSeriesEntity>,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSeriesClick: (Int) -> Unit,
    onFavoriteClick: (
        seriesId: Int,
        isFavorite: Boolean
    ) -> Unit
) {
    val sectionKey = "series-section-$title"

    item(
        key = "$sectionKey-header",
        contentType = "library-section-header"
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpanded)
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isExpanded) "⌃" else "⌄",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    item(
        key = "$sectionKey-top-gap",
        contentType = "library-section-gap"
    ) {
        Spacer(modifier = Modifier.height(10.dp))
    }

    when {
        series.isEmpty() -> {
            item(
                key = "$sectionKey-empty",
                contentType = "library-section-empty"
            ) {
                Text(
                    text = "No series in this category.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        isExpanded -> {
            val rowCount = (series.size + 2) / 3
            items(
                count = rowCount,
                key = { rowIndex ->
                    "$sectionKey-row-${series[rowIndex * 3].id}"
                },
                contentType = { "series-grid-row" }
            ) { rowIndex ->
                val startIndex = rowIndex * 3
                val endIndex = minOf(startIndex + 3, series.size)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    for (seriesIndex in startIndex until endIndex) {
                        val savedSeries = series[seriesIndex]
                        LibrarySeriesPoster(
                            series = savedSeries,
                            onClick = {
                                onSeriesClick(savedSeries.id)
                            },
                            onFavoriteClick = {
                                onFavoriteClick(
                                    savedSeries.id,
                                    !savedSeries.isFavorite
                                )
                            }
                        )
                    }
                }
            }
        }

        else -> {
            item(
                key = "$sectionKey-preview",
                contentType = "series-horizontal-preview"
            ) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(
                        items = series,
                        key = { savedSeries -> savedSeries.id },
                        contentType = { "series-card" }
                    ) { savedSeries ->
                        LibrarySeriesPoster(
                            series = savedSeries,
                            onClick = {
                                onSeriesClick(savedSeries.id)
                            },
                            onFavoriteClick = {
                                onFavoriteClick(
                                    savedSeries.id,
                                    !savedSeries.isFavorite
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    item(
        key = "$sectionKey-bottom-gap",
        contentType = "library-section-gap"
    ) {
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun LibrarySeriesPoster(
    series: SavedSeriesEntity,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    val localImage = LocalMediaImageStorage.resolve(
        LocalContext.current,
        series.localImageFile
    )
    val posterUrl = series.posterPath
        ?.takeIf { path -> path.isNotBlank() }
        ?.let { path -> "$TMDB_LIBRARY_POSTER_BASE_URL$path" }
    val imageModel: Any? = localImage ?: posterUrl
    var isLoading by remember(imageModel) {
        mutableStateOf(imageModel != null)
    }
    var hasError by remember(imageModel) {
        mutableStateOf(false)
    }

    Column(modifier = Modifier.width(104.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 104.dp, height = 156.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageModel)
                            .crossfade(true)
                            .build(),
                        contentDescription = "${series.name} poster",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onLoading = {
                            isLoading = true
                            hasError = false
                        },
                        onSuccess = {
                            isLoading = false
                            hasError = false
                        },
                        onError = {
                            isLoading = false
                            hasError = true
                        }
                    )
                }

                if (imageModel == null || isLoading || hasError) {
                    Text(
                        text = series.name,
                        modifier = Modifier.padding(10.dp),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FavoriteIcon(
                    isFavorite = series.isFavorite,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .background(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(50)
                        )
                        .clickable(onClick = onFavoriteClick)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    size = 20.dp,
                    activeColor = LibraryFavoriteColor,
                    inactiveColor = Color.White
                )

                UserRatingBadge(
                    rating = series.userRating,
                    modifier = Modifier.padding(6.dp),
                    starSize = 20.sp
                )
            }
        }

        MediaCardTitle(title = series.name)
    }
}

@Composable
private fun SeriesSearchHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun LibrarySearchResult(
    name: String,
    firstAirDate: String,
    overview: String,
    posterPath: String?,
    onImageClick: (() -> Unit)? = null,
    onAddClick: (() -> Unit)? = null
) {
    Card(
    modifier = Modifier
        .fillMaxWidth()
        .then(
            if (onImageClick != null) {
                Modifier.clickable(onClick = onImageClick)
            } else {
                Modifier
            }
        )
) {
        Row(modifier = Modifier.padding(12.dp)) {
            val posterUrl = posterPath?.let { path ->
                "$TMDB_LIBRARY_POSTER_BASE_URL$path"
            }

            Box(
                modifier = Modifier
                    .size(width = 96.dp, height = 144.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .then(
                        if (onImageClick != null) {
                            Modifier.clickable(onClick = onImageClick)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (posterUrl != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(posterUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "$name poster",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = name,
                        modifier = Modifier.padding(8.dp),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium
                )
                if (firstAirDate.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "First aired: $firstAirDate",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = overview,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                onAddClick?.let { addClick ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(onClick = addClick) {
                        Text("+ Add")
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryAddDialog(
    series: SeriesDto,
    onAdd: (SeriesStatus) -> Unit,
    onCancel: () -> Unit
) {
    var selectedStatus by remember(series.id) {
        mutableStateOf(SeriesStatus.TO_WATCH)
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Add ${series.name}") },
        text = {
            LibraryStatusChoices(
                selectedStatus = selectedStatus,
                onStatusSelected = { status ->
                    selectedStatus = status
                }
            )
        },
        confirmButton = {
            Button(onClick = { onAdd(selectedStatus) }) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun LibraryStatusChoices(
    selectedStatus: SeriesStatus,
    onStatusSelected: (SeriesStatus) -> Unit
) {
    Column {
        SeriesStatus.values().forEach { status ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onStatusSelected(status)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = status == selectedStatus,
                    onClick = {
                        onStatusSelected(status)
                    }
                )
                Text(status.libraryDisplayName())
            }
        }
    }
}

private fun SeriesStatus.libraryDisplayName(): String = when (this) {
    SeriesStatus.IN_PROGRESS -> "En cours"
    SeriesStatus.FINISHED -> "Séries terminées"
    SeriesStatus.TO_WATCH -> "Séries à regarder"
    SeriesStatus.STOPPED -> "Séries arrêtées"
}


private fun sortSeries(
    series: List<SavedSeriesEntity>,
    sortKey: String,
    lastWatchedBySeries: Map<Int, Long?>
): List<SavedSeriesEntity> = when (sortKey) {
    "added_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> { it.addedAtEpochMillis }
            .thenBy { it.name.lowercase() }
    )
    "updated_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.updatedAtEpochMillis }
            .thenBy { it.name.lowercase() }
    )
    "updated_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> { it.updatedAtEpochMillis }
            .thenBy { it.name.lowercase() }
    )
    "last_watched_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> {
            lastWatchedBySeries[it.id] ?: Long.MIN_VALUE
        }.thenBy { it.name.lowercase() }
    )
    "last_watched_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> {
            lastWatchedBySeries[it.id] ?: Long.MAX_VALUE
        }.thenBy { it.name.lowercase() }
    )
    "finished_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> {
            it.finishedAtEpochMillis ?: Long.MIN_VALUE
        }.thenBy { it.name.lowercase() }
    )
    "finished_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> {
            it.finishedAtEpochMillis ?: Long.MAX_VALUE
        }.thenBy { it.name.lowercase() }
    )
    "release_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.firstAirDate }
            .thenBy { it.name.lowercase() }
    )
    "release_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> {
            it.firstAirDate.takeIf(String::isNotBlank) ?: "9999-99-99"
        }.thenBy { it.name.lowercase() }
    )
    "name_asc" -> series.sortedBy { it.name.lowercase() }
    "name_desc" -> series.sortedByDescending { it.name.lowercase() }
    "rating_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.userRating }
            .thenBy { it.name.lowercase() }
    )
    "rating_asc" -> series.sortedWith(
        compareBy<SavedSeriesEntity> { it.userRating }
            .thenBy { it.name.lowercase() }
    )
    "tmdb_desc" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.voteAverage }
            .thenBy { it.name.lowercase() }
    )
    "favorites" -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.isFavorite }
            .thenByDescending { it.addedAtEpochMillis }
    )
    else -> series.sortedWith(
        compareByDescending<SavedSeriesEntity> { it.addedAtEpochMillis }
            .thenBy { it.name.lowercase() }
    )
}
