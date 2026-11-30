package com.example.phils_osophy.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.phils_osophy.data.local.LocalMediaImageStorage
import com.example.phils_osophy.data.local.SavedMovieEntity
import com.example.phils_osophy.ui.components.FavoriteIcon
import com.example.phils_osophy.ui.components.LibrarySortMenu
import com.example.phils_osophy.ui.components.LibrarySortOption
import com.example.phils_osophy.ui.components.rememberLibrarySortSelection

private const val TMDB_POSTER_BASE_URL =
    "https://image.tmdb.org/t/p/w342"

private val FavoriteColor = Color(0xFFE53935)

private val MovieSortOptions = listOf(
    LibrarySortOption("added_desc", "Date added · newest"),
    LibrarySortOption("added_asc", "Date added · oldest"),
    LibrarySortOption("updated_desc", "Updated · newest"),
    LibrarySortOption("updated_asc", "Updated · oldest"),
    LibrarySortOption("watched_desc", "Watched · newest"),
    LibrarySortOption("watched_asc", "Watched · oldest"),
    LibrarySortOption("release_desc", "Release date · newest"),
    LibrarySortOption("release_asc", "Release date · oldest"),
    LibrarySortOption("name_asc", "Name · A–Z"),
    LibrarySortOption("name_desc", "Name · Z–A"),
    LibrarySortOption("rating_desc", "Your rating · highest"),
    LibrarySortOption("rating_asc", "Your rating · lowest"),
    LibrarySortOption("tmdb_desc", "TMDB rating · highest"),
    LibrarySortOption("favorites", "Favorites first")
)

@Composable
fun MovieListScreen(
    movies: List<SavedMovieEntity>,
    onMovieClick: (Int) -> Unit,
    onFavoriteClick: (movieId: Int, isFavorite: Boolean) -> Unit,
    onBackClick: () -> Unit
) {
    var sortKey by rememberLibrarySortSelection(
        preferenceKey = "movies",
        defaultKey = "added_desc"
    )
    val sortedMovies = remember(movies, sortKey) {
        sortMovies(movies, sortKey)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 8.dp)
    ) {
        TextButton(onClick = onBackClick) {
            Text("← Back")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My movie list",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium
            )
            LibrarySortMenu(
                selectedKey = sortKey,
                options = MovieSortOptions,
                onSelected = { sortKey = it }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SavedMovieGrid(
            movies = sortedMovies,
            onMovieClick = onMovieClick,
            onFavoriteClick = onFavoriteClick,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun SavedMovieGrid(
    movies: List<SavedMovieEntity>,
    onMovieClick: (Int) -> Unit,
    onFavoriteClick: (movieId: Int, isFavorite: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = "No movies added yet."
) {
    if (movies.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(emptyMessage)
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(
            items = movies,
            key = { movie -> movie.id }
        ) { movie ->
            MoviePosterTile(
                movie = movie,
                onClick = {
                    onMovieClick(movie.id)
                },
                onFavoriteClick = {
                    onFavoriteClick(
                        movie.id,
                        !movie.isFavorite
                    )
                }
            )
        }
    }
}

@Composable
private fun MoviePosterTile(
    movie: SavedMovieEntity,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit
) {
    val localImage = LocalMediaImageStorage.resolve(
        LocalContext.current,
        movie.localImageFile
    )
    val posterUrl = movie.posterPath
        ?.takeIf { path -> path.isNotBlank() }
        ?.let { path -> "$TMDB_POSTER_BASE_URL$path" }
    val imageModel: Any? = localImage ?: posterUrl

    var isLoaded by remember(imageModel) {
        mutableStateOf(false)
    }
    var hasError by remember(imageModel) {
        mutableStateOf(false)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Card(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (imageModel != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageModel)
                            .crossfade(true)
                            .build(),
                        contentDescription = "${movie.title} poster",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onLoading = {
                            isLoaded = false
                            hasError = false
                        },
                        onSuccess = {
                            isLoaded = true
                            hasError = false
                        },
                        onError = {
                            isLoaded = false
                            hasError = true
                        }
                    )
                }

                if (imageModel == null || !isLoaded || hasError) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.76f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = movie.title,
                            modifier = Modifier.padding(10.dp),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .clickable(onClick = onFavoriteClick),
                    contentAlignment = Alignment.Center
                ) {
                    FavoriteIcon(
                        isFavorite = movie.isFavorite,
                        size = 26.dp,
                        activeColor = FavoriteColor,
                        inactiveColor = Color.White
                    )
                }

                UserRatingBadge(
                    rating = movie.userRating,
                    modifier = Modifier.padding(6.dp)
                )

            }
        }

        MediaCardTitle(title = movie.title)
    }
}


private fun sortMovies(
    movies: List<SavedMovieEntity>,
    sortKey: String
): List<SavedMovieEntity> = when (sortKey) {
    "added_asc" -> movies.sortedWith(
        compareBy<SavedMovieEntity> { it.addedAtEpochMillis }
            .thenBy { it.title.lowercase() }
    )
    "updated_desc" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.updatedAtEpochMillis }
            .thenBy { it.title.lowercase() }
    )
    "updated_asc" -> movies.sortedWith(
        compareBy<SavedMovieEntity> { it.updatedAtEpochMillis }
            .thenBy { it.title.lowercase() }
    )
    "watched_desc" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> {
            it.watchedAtEpochMillis ?: Long.MIN_VALUE
        }.thenBy { it.title.lowercase() }
    )
    "watched_asc" -> movies.sortedWith(
        compareBy<SavedMovieEntity> {
            it.watchedAtEpochMillis ?: Long.MAX_VALUE
        }.thenBy { it.title.lowercase() }
    )
    "release_desc" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.releaseDate }
            .thenBy { it.title.lowercase() }
    )
    "release_asc" -> movies.sortedWith(
        compareBy<SavedMovieEntity> {
            it.releaseDate.takeIf(String::isNotBlank) ?: "9999-99-99"
        }.thenBy { it.title.lowercase() }
    )
    "name_asc" -> movies.sortedBy { it.title.lowercase() }
    "name_desc" -> movies.sortedByDescending { it.title.lowercase() }
    "rating_desc" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.userRating }
            .thenBy { it.title.lowercase() }
    )
    "rating_asc" -> movies.sortedWith(
        compareBy<SavedMovieEntity> { it.userRating }
            .thenBy { it.title.lowercase() }
    )
    "tmdb_desc" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.voteAverage }
            .thenBy { it.title.lowercase() }
    )
    "favorites" -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.isFavorite }
            .thenByDescending { it.addedAtEpochMillis }
    )
    else -> movies.sortedWith(
        compareByDescending<SavedMovieEntity> { it.addedAtEpochMillis }
            .thenBy { it.title.lowercase() }
    )
}
