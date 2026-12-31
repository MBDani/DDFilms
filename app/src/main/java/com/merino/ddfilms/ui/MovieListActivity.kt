package com.merino.ddfilms.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merino.ddfilms.R
import com.merino.ddfilms.api.FirebaseManager
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.api.TMDBService
import com.merino.ddfilms.configuration.ApiKeyManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.MovieDetails
import com.merino.ddfilms.ui.components.DateEditMode
import com.merino.ddfilms.ui.components.EditAddedDateBottomSheet
import com.merino.ddfilms.ui.components.MoviePosterCard
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.utils.AnalyticsHelper
import com.merino.ddfilms.utils.LanguageManager
import com.merino.ddfilms.utils.MovieDateUtils
import com.merino.ddfilms.utils.StringUtils.MOVIE_LIST
import com.merino.ddfilms.utils.Utils.showMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

class MovieListActivity : AppCompatActivity() {

    private val firebaseManager = FirebaseManager.getInstance()
    private lateinit var tmdbService: TMDBService
    private val movieListState = mutableStateOf<List<Movie>>(emptyList())
    private val usersListState = mutableStateOf<List<String>>(emptyList())
    private val isLoadingState = mutableStateOf(true)
    private val isEditModeState = mutableStateOf(false)
    private val showBottomSheetState = mutableStateOf(false)
    private val showDeleteDialogState = mutableStateOf(false)
    private val showEditTitleDialogState = mutableStateOf(false)
    private val dateEditModeState = mutableStateOf<DateEditMode?>(null)
    private val selectedMovieIdsState = mutableStateOf<Set<Int>>(emptySet())

    private var listID: String? = null
    private var listNameState = mutableStateOf("")
    private var userID: String? = null
    private var skipNextOnResumeReload = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val apiKey = ApiKeyManager.getInstance().apiKey ?: ""
        tmdbService = TMDBClient.getClient(apiKey).create(TMDBService::class.java)

        listID = intent.getStringExtra("listID") ?: intent.getStringExtra("documentID")
        listNameState.value = intent.getStringExtra("listName") ?: getString(R.string.unnamed_list)
        userID = firebaseManager.getCurrentUserUID()

        setExitSharedElementCallback(object : androidx.core.app.SharedElementCallback() {
            override fun onSharedElementEnd(
                sharedElementNames: MutableList<String>?,
                sharedElements: MutableList<View>?,
                sharedElementSnapshots: MutableList<View>?
            ) {
                sharedElements?.forEach { view ->
                    view.visibility = View.VISIBLE
                    view.alpha = 1f
                }
            }
        })

        setContent {
            CinematicTheme {
                MovieListScreen(
                    listName = listNameState.value,
                    movies = movieListState.value,
                    usersList = usersListState.value,
                    isLoading = isLoadingState.value,
                    isEditMode = isEditModeState.value,
                    selectedMovieIds = selectedMovieIdsState.value,
                    dateEditMode = dateEditModeState.value,
                    showBottomSheet = showBottomSheetState.value,
                    showDeleteDialog = showDeleteDialogState.value,
                    showEditTitleDialog = showEditTitleDialogState.value,
                    onBackClick = { finish() },
                    onEditModeToggle = {
                        val next = !isEditModeState.value
                        isEditModeState.value = next
                        if (!next) {
                            selectedMovieIdsState.value = emptySet()
                        }
                    },
                    onToggleMovieSelection = { movieId ->
                        val current = selectedMovieIdsState.value
                        selectedMovieIdsState.value = if (movieId in current) current - movieId else current + movieId
                    },
                    onClearSelection = { selectedMovieIdsState.value = emptySet() },
                    onOpenDateEditMode = { mode -> dateEditModeState.value = mode },
                    onDismissDateEditSheet = { dateEditModeState.value = null },
                    onConfirmDateEdit = { mode, newDate ->
                        dateEditModeState.value = null
                        when (mode) {
                            is DateEditMode.SingleMovie -> updateSingleMovieDate(mode.movie, newDate)
                            is DateEditMode.SelectedMovies -> updateSelectedMoviesDate(mode.movieIds, newDate)
                            is DateEditMode.DateGroup -> updateGroupDate(mode.groupDate, newDate)
                            is DateEditMode.PreselectForAdd -> Unit
                        }
                    },
                    onMoreClick = { showBottomSheetState.value = true },
                    onDismissBottomSheet = { showBottomSheetState.value = false },
                    onEditListClick = {
                        showBottomSheetState.value = false
                        showEditTitleDialogState.value = true
                    },
                    onDismissEditTitleDialog = { showEditTitleDialogState.value = false },
                    onSaveNewListName = { newName ->
                        showEditTitleDialogState.value = false
                        updateListName(newName)
                    },
                    onShareListClick = {
                        showBottomSheetState.value = false
                        shareList()
                    },
                    onDeleteListClick = {
                        showBottomSheetState.value = false
                        showDeleteDialogState.value = true
                    },
                    onDismissDeleteDialog = { showDeleteDialogState.value = false },
                    onConfirmDeleteList = {
                        showDeleteDialogState.value = false
                        deleteList()
                    },
                    onAddMovieClick = { initialDate ->
                        openSearchToAddMovies(initialDate)
                    },
                    onMovieClick = { movie, view ->
                        val tName = view?.transitionName ?: if (movie.id != 0) "moviePoster_${movie.id}" else "moviePosterTransition"
                        val intent = Intent(this@MovieListActivity, MovieDetailActivity::class.java).apply {
                            putExtra("movie", movie)
                            putExtra("transition_name", tName)
                        }
                        if (view != null) {
                            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(
                                this@MovieListActivity,
                                view,
                                tName
                            )
                            androidx.core.app.ActivityCompat.startActivity(this@MovieListActivity, intent, options.toBundle())
                        } else {
                            startActivity(intent)
                        }
                    },
                    onDeleteMovieClick = { movie ->
                        deleteMovieFromList(movie)
                    },
                    onUpdateAddedBy = { movie, newAddedBy ->
                        updateMovieAddedBy(movie, newAddedBy)
                    }
                )
            }
        }

        skipNextOnResumeReload = true
        loadMoviesFromList()
    }

    override fun onResume() {
        super.onResume()
        if (skipNextOnResumeReload) {
            skipNextOnResumeReload = false
            return
        }
        loadMoviesFromList(showLoading = false)
    }

    private fun loadMoviesFromList(showLoading: Boolean = true) {
        val id = listID ?: return
        if (showLoading && movieListState.value.isEmpty()) {
            isLoadingState.value = true
        }
        firebaseManager.getMoviesFromList(id, MOVIE_LIST) { movies, error ->
            isLoadingState.value = false
            if (error != null) {
                showMessage(applicationContext, error.message)
            } else if (movies != null) {
                val list = movies.reversed()
                movieListState.value = list
                loadListUsers()
                fetchMissingTranslations(list, id)
            }
        }
    }

    private fun fetchMissingTranslations(movies: List<Movie>, listID: String) {
        ApiKeyManager.getInstance().fetchApiKey { apiKey, error ->
            if (error != null || apiKey.isNullOrBlank() || isDestroyed || isFinishing) return@fetchApiKey
            tmdbService = TMDBClient.getClient(apiKey).create(TMDBService::class.java)

            val lang = LanguageManager.getTmdbLanguage(this)
            val isEs = lang.startsWith("es", ignoreCase = true)

            var anyUpdated = false
            var remainingCalls = 0

            for (movie in movies) {
                val needsFetch = if (isEs) {
                    movie.titleEs.isNullOrBlank() || movie.overviewEs.isNullOrBlank()
                } else {
                    movie.titleEn.isNullOrBlank() || movie.overviewEn.isNullOrBlank() ||
                            (!movie.overviewEn.isNullOrBlank() && movie.overviewEn == movie.overviewEs)
                }

                if (needsFetch && movie.id != 0) {
                    remainingCalls++
                    tmdbService.getMovieDetails(movie.id, apiKey, lang).enqueue(object : Callback<MovieDetails> {
                        override fun onResponse(call: Call<MovieDetails>, response: Response<MovieDetails>) {
                            if (response.isSuccessful && response.body() != null) {
                                val details = response.body()!!
                                val fetchedTitle = details.title?.takeIf { it.isNotBlank() }
                                val fetchedOverview = details.overview?.takeIf { it.isNotBlank() }

                                if (isEs) {
                                    if (fetchedTitle != null) movie.titleEs = fetchedTitle
                                    if (fetchedOverview != null) movie.overviewEs = fetchedOverview
                                } else {
                                    if (fetchedTitle != null) movie.titleEn = fetchedTitle
                                    if (fetchedOverview != null) movie.overviewEn = fetchedOverview
                                }

                                if (movie.overview.isNullOrBlank()) {
                                    movie.overview = fetchedOverview ?: movie.overviewEs ?: movie.overviewEn
                                }
                                if (movie.title.isNullOrBlank()) {
                                    movie.title = fetchedTitle ?: movie.titleEs ?: movie.titleEn ?: movie.originalTitle
                                }

                                anyUpdated = true

                                // If this language has no overview on TMDB, try alternate language as fallback so description is never empty
                                if (fetchedOverview == null && movie.overview.isNullOrBlank()) {
                                    val altLang = if (isEs) "en-US" else "es-ES"
                                    tmdbService.getMovieDetails(movie.id, apiKey, altLang).enqueue(object : Callback<MovieDetails> {
                                        override fun onResponse(c: Call<MovieDetails>, r: Response<MovieDetails>) {
                                            if (r.isSuccessful && r.body() != null) {
                                                val altOverview = r.body()!!.overview?.takeIf { it.isNotBlank() }
                                                if (altOverview != null) {
                                                    if (isEs) movie.overviewEn = altOverview else movie.overviewEs = altOverview
                                                    if (movie.overview.isNullOrBlank()) movie.overview = altOverview
                                                    movieListState.value = movieListState.value.toList()
                                                    firebaseManager.updateMovieListMovies(listID, MOVIE_LIST, MovieDateUtils.sortMoviesForStorage(movieListState.value))
                                                }
                                            }
                                        }
                                        override fun onFailure(c: Call<MovieDetails>, t: Throwable) {}
                                    })
                                }
                            }
                            remainingCalls--
                            if (remainingCalls <= 0 && anyUpdated) {
                                movieListState.value = movieListState.value.toList()
                                firebaseManager.updateMovieListMovies(listID, MOVIE_LIST, MovieDateUtils.sortMoviesForStorage(movieListState.value))
                            }
                        }

                        override fun onFailure(call: Call<MovieDetails>, t: Throwable) {
                            remainingCalls--
                            if (remainingCalls <= 0 && anyUpdated) {
                                movieListState.value = movieListState.value.toList()
                                firebaseManager.updateMovieListMovies(listID, MOVIE_LIST, MovieDateUtils.sortMoviesForStorage(movieListState.value))
                            }
                        }
                    })
                }
            }
        }
    }

    private fun loadListUsers() {
        val id = listID ?: return
        firebaseManager.getListUsersIDsAndNames(id) { mapUsersResult, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
            } else if (mapUsersResult != null) {
                val rawNames = ArrayList(mapUsersResult.values)
                val uniqueUsers = ArrayList<String>()
                for (user in rawNames) {
                    if (!uniqueUsers.contains(user)) {
                        uniqueUsers.add(user)
                    }
                }
                usersListState.value = uniqueUsers
            }
        }
    }

    private fun updateMovieAddedBy(movie: Movie, newAddedBy: String) {
        val id = listID ?: return
        movie.addedBy = newAddedBy
        firebaseManager.updateMovieAddedBy(movie.id, newAddedBy, id) { result, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
            } else if (result != null) {
                showMessage(applicationContext, getString(R.string.movie_updated_success))
                movieListState.value = movieListState.value.toList()
            }
        }
    }

    private fun updateListName(newName: String) {
        val id = listID ?: return
        if (newName.isBlank()) return
        firebaseManager.updateListName(id, newName) { result, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
            } else if (result != null) {
                listNameState.value = newName
                showMessage(applicationContext, getString(R.string.movie_updated_success))
            }
        }
    }

    private fun openSearchToAddMovies(initialDate: String? = null) {
        val intent = Intent(this, SearchActivity::class.java).apply {
            putExtra("collection", MOVIE_LIST)
            putExtra("documentID", listID)
            putExtra("listName", listNameState.value)
            val moviesID = movieListState.value.map { it.id }.toIntArray()
            putExtra("moviesID", moviesID)
            if (!initialDate.isNullOrBlank()) {
                putExtra("initialAddedDate", initialDate)
            }
        }
        startActivity(intent)
    }

    private fun updateSingleMovieDate(movie: Movie, newDate: String) {
        val id = listID ?: return
        val normalized = MovieDateUtils.normalizeDateString(newDate) ?: newDate
        val currentNorm = MovieDateUtils.normalizeDateString(movie.createdAt)
        if (currentNorm == normalized) return

        movieListState.value = movieListState.value.map { item ->
            if (item.id == movie.id) item.copy(createdAt = normalized) else item
        }

        firebaseManager.updateMoviesAddedDate(MOVIE_LIST, id, setOf(movie.id), normalized) { _, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
                loadMoviesFromList(showLoading = false)
            } else {
                showMessage(applicationContext, getString(R.string.date_updated_success))
            }
        }
    }

    private fun updateSelectedMoviesDate(movieIds: Set<Int>, newDate: String) {
        val id = listID ?: return
        if (movieIds.isEmpty()) return
        val normalized = MovieDateUtils.normalizeDateString(newDate) ?: newDate

        movieListState.value = movieListState.value.map { item ->
            if (item.id in movieIds) item.copy(createdAt = normalized) else item
        }
        selectedMovieIdsState.value = emptySet()
        isEditModeState.value = false

        firebaseManager.updateMoviesAddedDate(MOVIE_LIST, id, movieIds, normalized) { _, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
                loadMoviesFromList(showLoading = false)
            } else {
                showMessage(applicationContext, getString(R.string.date_updated_success))
            }
        }
    }

    private fun updateGroupDate(oldDate: String, newDate: String) {
        val id = listID ?: return
        val oldNorm = MovieDateUtils.normalizeDateString(oldDate) ?: oldDate
        val normalized = MovieDateUtils.normalizeDateString(newDate) ?: newDate
        if (oldNorm == normalized) return

        movieListState.value = movieListState.value.map { item ->
            if (MovieDateUtils.normalizeDateString(item.createdAt) == oldNorm) {
                item.copy(createdAt = normalized)
            } else {
                item
            }
        }

        firebaseManager.updateDateGroupAddedDate(MOVIE_LIST, id, oldNorm, normalized) { _, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
                loadMoviesFromList(showLoading = false)
            } else {
                showMessage(applicationContext, getString(R.string.date_updated_success))
            }
        }
    }

    private fun deleteMovieFromList(movie: Movie) {
        val id = listID ?: return
        movieListState.value = movieListState.value.filterNot { it.id == movie.id }
        selectedMovieIdsState.value = selectedMovieIdsState.value - movie.id

        firebaseManager.deleteMovieFromList(MOVIE_LIST, id, movie) { _, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
                loadMoviesFromList(showLoading = false)
            }
        }
    }

    private fun deleteList() {
        val id = listID ?: return
        firebaseManager.deleteList(id) { result, error ->
            if (error != null) {
                showMessage(applicationContext, error.message)
            } else if (result != null) {
                finish()
            }
        }
    }

    private fun shareList() {
        val id = listID ?: return
        AnalyticsHelper.logListShared(this)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${getString(R.string.menu_lists)}: ${listNameState.value}")
            putExtra(
                Intent.EXTRA_TEXT,
                "${listNameState.value} - DDFilms ID: $id"
            )
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_list)))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieListScreen(
    listName: String,
    movies: List<Movie>,
    usersList: List<String>,
    isLoading: Boolean,
    isEditMode: Boolean,
    selectedMovieIds: Set<Int>,
    dateEditMode: DateEditMode?,
    showBottomSheet: Boolean,
    showDeleteDialog: Boolean,
    showEditTitleDialog: Boolean,
    onBackClick: () -> Unit,
    onEditModeToggle: () -> Unit,
    onToggleMovieSelection: (Int) -> Unit,
    onClearSelection: () -> Unit,
    onOpenDateEditMode: (DateEditMode) -> Unit,
    onDismissDateEditSheet: () -> Unit,
    onConfirmDateEdit: (DateEditMode, String) -> Unit,
    onMoreClick: () -> Unit,
    onDismissBottomSheet: () -> Unit,
    onEditListClick: () -> Unit,
    onDismissEditTitleDialog: () -> Unit,
    onSaveNewListName: (String) -> Unit,
    onShareListClick: () -> Unit,
    onDeleteListClick: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onConfirmDeleteList: () -> Unit,
    onAddMovieClick: (String?) -> Unit,
    onMovieClick: (Movie, View?) -> Unit,
    onDeleteMovieClick: (Movie) -> Unit,
    onUpdateAddedBy: (Movie, String) -> Unit
) {
    val sections = remember(movies) { MovieDateUtils.groupMoviesByDateDesc(movies) }
    val existingDates = remember(movies) { MovieDateUtils.extractExistingDatesDesc(movies) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top App Bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back_button),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = listName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (movies.isNotEmpty()) stringResource(R.string.movies_count_plural, movies.size) else stringResource(R.string.no_movies_yet),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                    }

                    IconButton(
                        onClick = onEditModeToggle,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (isEditMode) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                    ) {
                        Icon(
                            painter = painterResource(
                                id = if (isEditMode) R.drawable.ic_done else R.drawable.ic_edit
                            ),
                            contentDescription = stringResource(R.string.edit),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onMoreClick,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_more_vert),
                            contentDescription = stringResource(R.string.menu_options),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (movies.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_empty_list_placeholder),
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.no_movies_yet),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                                fontSize = 16.sp
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        sections.forEach { section ->
                            val dateKey = section.dateKey
                            if (dateKey != null) {
                                item(key = "header_$dateKey") {
                                    Surface(
                                        onClick = {
                                            onOpenDateEditMode(
                                                DateEditMode.DateGroup(
                                                    groupDate = dateKey,
                                                    count = section.movies.size
                                                )
                                            )
                                        },
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = "🗓️ " + stringResource(R.string.added_on, dateKey),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                        }
                                    }
                                }
                            }

                            items(
                                items = section.movies,
                                key = { movie -> "${dateKey ?: "no_date"}_${movie.id}_${movie.title ?: ""}" }
                            ) { movie ->
                                val isSelected = movie.id in selectedMovieIds
                                MovieListItemCard(
                                    movie = movie,
                                    usersList = usersList,
                                    isEditMode = isEditMode,
                                    isSelected = isSelected,
                                    onCardClick = { view ->
                                        if (isEditMode) {
                                            onToggleMovieSelection(movie.id)
                                        } else {
                                            onMovieClick(movie, view)
                                        }
                                    },
                                    onEditDateClick = {
                                        onOpenDateEditMode(
                                            DateEditMode.SingleMovie(
                                                movie = movie,
                                                currentDate = movie.createdAt
                                            )
                                        )
                                    },
                                    onDeleteClick = { onDeleteMovieClick(movie) },
                                    onUpdateAddedBy = { newAddedBy -> onUpdateAddedBy(movie, newAddedBy) }
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Floating Action Bar: Multi-select Move OR Add Movies
            if (isEditMode && selectedMovieIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.selected_movies_count, selectedMovieIds.size),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Button(
                            onClick = {
                                val firstSelected = movies.firstOrNull { it.id in selectedMovieIds }
                                onOpenDateEditMode(
                                    DateEditMode.SelectedMovies(
                                        movieIds = selectedMovieIds,
                                        count = selectedMovieIds.size,
                                        initialDate = firstSelected?.createdAt
                                    )
                                )
                            },
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit_calendar),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.move_selected_to_date),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close),
                                contentDescription = stringResource(R.string.clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                Surface(
                    onClick = { onAddMovieClick(null) },
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_add),
                            contentDescription = stringResource(R.string.add_movies_button),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.add_movies_button),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    // Edit Added Date / Move to Date Bottom Sheet
    if (dateEditMode != null) {
        EditAddedDateBottomSheet(
            mode = dateEditMode,
            existingDates = existingDates,
            onDismiss = onDismissDateEditSheet,
            onConfirmDate = { newDate -> onConfirmDateEdit(dateEditMode, newDate) }
        )
    }

    // Modal Bottom Sheet Options
    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismissBottomSheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.list_options_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.edit_list_name)) },
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_edit),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onEditListClick() }
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.share_list)) },
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_share),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier.clickable { onShareListClick() }
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.delete_list), color = Color(0xFFBA1A1A)) },
                    leadingContent = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = null,
                            tint = Color(0xFFBA1A1A)
                        )
                    },
                    modifier = Modifier.clickable { onDeleteListClick() }
                )
            }
        }
    }

    // Edit List Name Dialog
    if (showEditTitleDialog) {
        var tempTitle by remember { mutableStateOf(listName) }
        AlertDialog(
            onDismissRequest = onDismissEditTitleDialog,
            title = { Text(stringResource(R.string.edit_list_name)) },
            text = {
                OutlinedTextField(
                    value = tempTitle,
                    onValueChange = { tempTitle = it },
                    label = { Text(stringResource(R.string.list_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { onSaveNewListName(tempTitle) }) {
                    Text(stringResource(R.string.update_review_button), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissEditTitleDialog) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            title = { Text(stringResource(R.string.delete_list_confirm_title)) },
            text = { Text(stringResource(R.string.delete_list_confirm_desc, listName)) },
            confirmButton = {
                TextButton(onClick = onConfirmDeleteList) {
                    Text(stringResource(R.string.delete), color = Color(0xFFBA1A1A), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteDialog) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun MovieListItemCard(
    movie: Movie,
    usersList: List<String>,
    isEditMode: Boolean,
    isSelected: Boolean,
    onCardClick: (View?) -> Unit,
    onEditDateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onUpdateAddedBy: (String) -> Unit
) {
    var expandedUserMenu by remember { mutableStateOf(false) }
    var posterViewRef by remember { mutableStateOf<View?>(null) }

    val cardColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = cardColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = cardBorderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onCardClick(posterViewRef) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Poster Image (Contains AndroidView with transitionName="moviePosterTransition")
            MoviePosterCard(
                movie = movie,
                onViewCreated = { view -> posterViewRef = view },
                onClick = { view ->
                    posterViewRef = view
                    onCardClick(view)
                },
                modifier = Modifier
                    .width(105.dp)
                    .height(155.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Movie Info Details
            val currentLanguage = LanguageManager.getLanguage(LocalContext.current)
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = movie.getDisplayTitle(currentLanguage),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = onEditDateClick,
                        modifier = Modifier
                            .size(32.dp)
                            .offset(y = (-4).dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_edit_calendar),
                            contentDescription = stringResource(R.string.edit_movie_date_desc),
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!movie.releaseDate.isNullOrEmpty()) {
                        val year = if (movie.releaseDate!!.length >= 4) movie.releaseDate!!.substring(0, 4) else movie.releaseDate
                        Text(
                            text = "($year)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    if (movie.voteAverage > 0) {
                        val currentLocale = LocalConfiguration.current.locales[0] ?: Locale.ROOT
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "⭐ ${String.format(currentLocale, "%.1f", movie.voteAverage)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val overview = movie.getDisplayOverview(currentLanguage)
                if (!overview.isNullOrEmpty()) {
                    Text(
                        text = overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Added By Selector Dropdown / Chip
                Box {
                    val commonLabel = stringResource(R.string.common_user)
                    val currentAddedBy: String = if (!movie.addedBy.isNullOrEmpty()) movie.addedBy!! else commonLabel
                    AssistChip(
                        onClick = { expandedUserMenu = true },
                        label = {
                            Text(
                                text = stringResource(R.string.added_by_user, currentAddedBy),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit),
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                        ),
                        border = AssistChipDefaults.assistChipBorder(
                            enabled = true,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                        )
                    )

                    DropdownMenu(
                        expanded = expandedUserMenu,
                        onDismissRequest = { expandedUserMenu = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        val options = remember(usersList, commonLabel) {
                            val list = ArrayList<String>()
                            for (user in usersList) {
                                if (!list.contains(user)) list.add(user)
                            }
                            if (!list.contains(commonLabel)) list.add(commonLabel)
                            list
                        }

                        options.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontWeight = if (option == currentAddedBy) FontWeight.Bold else FontWeight.Normal,
                                        color = if (option == currentAddedBy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    expandedUserMenu = false
                                    onUpdateAddedBy(option)
                                }
                            )
                        }
                    }
                }
            }

            if (isEditMode) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.padding(start = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_delete),
                        contentDescription = stringResource(R.string.delete),
                        tint = Color(0xFFBA1A1A)
                    )
                }
            }
        }
    }
}
