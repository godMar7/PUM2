package com.example.lista2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.time.measureTimedValue

// 1.2 modele danych
data class Movie(val id: Int, val title: String, val director: String, val year: Int, val genre: String)
data class MovieDetails(val movie: Movie, val description: String)
data class Review(val author: String, val rating: Int, val text: String)

// 1.1 10 roznych filmow
val moviesDb = listOf(
    Movie(1, "Incepcja", "Christopher Nolan", 2010, "Sci-Fi"),
    Movie(2, "Interstellar", "Christopher Nolan", 2014, "Sci-Fi"),
    Movie(3, "Matrix", "Lana i Lilly Wachowski", 1999, "Akcja / Sci-Fi"),
    Movie(4, "Skazani na Shawshank", "Frank Darabont", 1994, "Dramat"),
    Movie(5, "Ojciec chrzestny", "Francis Ford Coppola", 1972, "Gangsterski"),
    Movie(6, "Pulp Fiction", "Quentin Tarantino", 1994, "Kryminał"),
    Movie(7, "Mroczny Rycerz", "Christopher Nolan", 2008, "Akcja"),
    Movie(8, "Diuna", "Denis Villeneuve", 2021, "Sci-Fi"),
    Movie(9, "Blade Runner 2049", "Denis Villeneuve", 2017, "Sci-Fi"),
    Movie(10, "Gladiator", "Ridley Scott", 2000, "Historyczny")
)

// 1.3 fetchPopularMovies(): List<Movie> - po delay(2000) zwraca listę filmów
suspend fun fetchPopularMovies(): List<Movie> {
    delay(2000)
    return moviesDb
}

// 1.4 fetchMovieDetails(movieId: Int): MovieDetails - po delay(1500) zwraca dane i opis zależny od ID
suspend fun fetchMovieDetails(movieId: Int): MovieDetails {
    delay(1500)
    val movie = moviesDb.first { it.id == movieId }
    return MovieDetails(
        movie = movie,
        description = "Krótki opis filmu „${movie.title}” (${movie.year}) w reżyserii ${movie.director} z gatunku ${movie.genre}."
    )
}

// 1.5 fetchMovieReviews(movieId: Int): List<Review> - po delay(3000) zwraca min. 2 recenzje zależne od ID
suspend fun fetchMovieReviews(movieId: Int): List<Review> {
    delay(3000)
    val title = moviesDb.first { it.id == movieId }.title
    return listOf(
        Review("Kinoman", 9, "Świetny seans, „$title” trzyma w napięciu do samego końca."),
        Review("AnnaK", 8, "Bardzo dobra reżyseria i klimat w filmie „$title”.")
    )
}

// 1.6 fetchSimilarMovies(movieId: Int): List<Movie> - po delay(2000) zwraca min. 3 podobne filmy bez samego siebie
suspend fun fetchSimilarMovies(movieId: Int): List<Movie> {
    delay(2000)
    return moviesDb
        .filter { it.id != movieId } // wykluczenie wybranego filmu
        .drop((movieId - 1) % 7)     // wybór zależny od movieId
        .take(3)
}

// 3.2 i 3.3 wspolbiezne ładowanie przez coroutineScope + async + await() w jednej hierarchii rodzic-dzieci
suspend fun fetchDetailsConcurrent(movieId: Int): Triple<MovieDetails, List<Review>, List<Movie>> = coroutineScope {
    val detailsTask = async { fetchMovieDetails(movieId) }
    val reviewsTask = async { fetchMovieReviews(movieId) }
    val similarTask = async { fetchSimilarMovies(movieId) }
    Triple(detailsTask.await(), reviewsTask.await(), similarTask.await())
}

// 4.1 sekwencyjne ładowanie bez async  - wywolania jedno po drguim
suspend fun fetchDetailsSequential(movieId: Int): Triple<MovieDetails, List<Review>, List<Movie>> {
    val details = fetchMovieDetails(movieId)
    val reviews = fetchMovieReviews(movieId)
    val similar = fetchSimilarMovies(movieId)
    return Triple(details, reviews, similar)
}

// 2.2 trasy nawi
@Serializable object MoviesListRoute
@Serializable data class MovieDetailsRoute(val movieId: Int)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = MoviesListRoute) {
                    composable<MoviesListRoute> {
                        MoviesListScreen(onMovieClick = { id ->
                            // 2.2 przekazanie ID w trasie
                            navController.navigate(MovieDetailsRoute(id))
                        })
                    }
                    composable<MovieDetailsRoute> { entry ->
                        // 2.2 odczytanie ID przez toRoute()
                        val route: MovieDetailsRoute = entry.toRoute()
                        MovieDetailsScreen(
                            movieId = route.movieId,
                            onBack = { navController.popBackStack() } // 2.2 Powrót do listy
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoviesListScreen(onMovieClick: (Int) -> Unit) {
    var movies by remember { mutableStateOf<List<Movie>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }

    // 2.1 i 2.3 i 2.4 pobieranie przy wejściu na ekran
    LaunchedEffect(Unit) {
        movies = fetchPopularMovies()
        loading = false
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Kino GURU") }) }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (loading) {
                // 2.1 wskaznik ładowania w trakcie oczekiwania
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                // 2.1 lista filmów w LazyColumn
                LazyColumn {
                    items(movies) { movie ->
                        ListItem(
                            headlineContent = { Text("${movie.title} (${movie.year})") },
                            supportingContent = { Text("${movie.director} • ${movie.genre}") },
                            modifier = Modifier.clickable { onMovieClick(movie.id) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailsScreen(movieId: Int, onBack: () -> Unit) {
    // 2.3 zakres korutyny do obsługi kliknięć przycisków
    val scope = rememberCoroutineScope()

    var isConcurrent by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<Triple<MovieDetails, List<Review>, List<Movie>>?>(null) }
    var measuredMs by remember { mutableStateOf<Long?>(null) }
    var usedModeLabel by remember { mutableStateOf("") }

    suspend fun loadData(concurrent: Boolean) {
        loading = true
        result = null // 3.4 nie pokazujemy częściowego lub starego zestawu w trakcie ładowania
        val modeName = if (concurrent) "Współbieżnie" else "Sekwencyjnie"

        // 4.2 i 4.4 pomiar czasu zegarem measureTimedValue
        val timed = measureTimedValue {
            if (concurrent) fetchDetailsConcurrent(movieId) else fetchDetailsSequential(movieId)
        }

        result = timed.value
        measuredMs = timed.duration.inWholeMilliseconds
        usedModeLabel = modeName
        loading = false
    }

    // 3.1 automatyczne pobranie w trybie współbieżnym po wejściu na ekran szczegółów
    LaunchedEffect(movieId) {
        loadData(true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Szczegóły filmu") },
                navigationIcon = {
                    // 2.2 przycisk Wstecz bez zależności od zewnętrznych ikon
                    TextButton(onClick = onBack) { Text("← Wstecz") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // 4.1 wybor trybu „Współbieżnie” lub „Sekwencyjnie”
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = isConcurrent, onClick = { isConcurrent = true })
                Text("Współbieżnie", Modifier.clickable { isConcurrent = true })
                Spacer(Modifier.width(16.dp))
                RadioButton(selected = !isConcurrent, onClick = { isConcurrent = false })
                Text("Sekwencyjnie", Modifier.clickable { isConcurrent = false })
            }

            // 4.1 i 2.3 przycisk „Wczytaj ponownie” uruchomiony przez scope.launch
            Button(
                onClick = { scope.launch { loadData(isConcurrent) } },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Wczytaj ponownie")
            }

            Spacer(Modifier.height(16.dp))

            if (loading) {
                CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            } else if (result != null) {
                val (details, reviews, similar) = result!!

                // 4.2 i 4.3 wyświetlenie zastosowanego trybu i zmierzonego czasu (bez wpisywania na stałe)
                Text(
                    text = "Tryb: $usedModeLabel | Czas: ${"%.2f".format(measuredMs!! / 1000.0)} s (${measuredMs} ms)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))

                Text("${details.movie.title} (${details.movie.year})", style = MaterialTheme.typography.headlineSmall)
                Text("${details.movie.director} • ${details.movie.genre}")
                Spacer(Modifier.height(12.dp))

                // 3.4 Sekcja „Opis”
                Text("Opis", style = MaterialTheme.typography.titleMedium)
                Text(details.description)
                Spacer(Modifier.height(12.dp))

                // 3.4 Sekcja „Recenzje”
                Text("Recenzje", style = MaterialTheme.typography.titleMedium)
                reviews.forEach { Text("• ${it.author} (${it.rating}/10): ${it.text}") }
                Spacer(Modifier.height(12.dp))

                // 3.4 Sekcja „Podobne filmy”
                Text("Podobne filmy", style = MaterialTheme.typography.titleMedium)
                similar.forEach { Text("• ${it.title} (${it.year}) – ${it.director}") }
            }
        }
    }
}