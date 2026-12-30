package com.merino.ddfilms.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.core.app.SharedElementCallback
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.merino.ddfilms.R
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.api.TMDBService
import com.merino.ddfilms.configuration.ApiKeyManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.PersonCastCredit
import com.merino.ddfilms.model.PersonCrewCredit
import com.merino.ddfilms.model.PersonDetails
import com.merino.ddfilms.transitions.DetailsTransition
import com.merino.ddfilms.ui.components.ShimmerBrush
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.utils.FilmographySort
import com.merino.ddfilms.utils.LanguageManager
import com.merino.ddfilms.utils.PersonCareerStats
import com.merino.ddfilms.utils.PersonExternalLink
import com.merino.ddfilms.utils.PersonUtils
import com.merino.ddfilms.utils.SocialPlatform
import com.merino.ddfilms.utils.Utils.showMessage
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale

class ActorDetailActivity : AppCompatActivity() {

    private var personId: Int = 0
    private var initialName: String = ""
    private var initialProfilePath: String? = null
    private var initialCharacter: String? = null

    private val personDetailsState = mutableStateOf<PersonDetails?>(null)
    private val isLoadingState = mutableStateOf(true)
    private val errorMessageState = mutableStateOf<String?>(null)
    private val isBioFallbackEnglishState = mutableStateOf(false)

    private var transitionStarted = false
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val EXTRA_PERSON_ID = "extra_person_id"
        const val EXTRA_PERSON_NAME = "extra_person_name"
        const val EXTRA_PERSON_PROFILE_PATH = "extra_person_profile_path"
        const val EXTRA_PERSON_CHARACTER = "extra_person_character"
        const val EXTRA_TRANSITION_NAME = "transition_name"

        fun createIntent(
            context: Context,
            personId: Int,
            name: String? = null,
            profilePath: String? = null,
            character: String? = null,
            transitionName: String? = null
        ): Intent {
            return Intent(context, ActorDetailActivity::class.java).apply {
                putExtra(EXTRA_PERSON_ID, personId)
                putExtra(EXTRA_PERSON_NAME, name)
                putExtra(EXTRA_PERSON_PROFILE_PATH, profilePath)
                putExtra(EXTRA_PERSON_CHARACTER, character)
                if (!transitionName.isNullOrBlank()) {
                    putExtra(EXTRA_TRANSITION_NAME, transitionName)
                }
            }
        }
    }

    private fun startPostponedTransitionSafely() {
        if (!transitionStarted) {
            transitionStarted = true
            supportStartPostponedEnterTransition()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportPostponeEnterTransition()

        mainHandler.postDelayed({
            startPostponedTransitionSafely()
        }, 250)

        window.sharedElementEnterTransition = DetailsTransition()
        window.sharedElementReturnTransition = DetailsTransition()

        setEnterSharedElementCallback(object : SharedElementCallback() {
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

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT

        personId = intent.getIntExtra(EXTRA_PERSON_ID, 0)
        initialName = intent.getStringExtra(EXTRA_PERSON_NAME).orEmpty()
        initialProfilePath = intent.getStringExtra(EXTRA_PERSON_PROFILE_PATH)
        initialCharacter = intent.getStringExtra(EXTRA_PERSON_CHARACTER)
        val targetTransitionName = intent.getStringExtra(EXTRA_TRANSITION_NAME) ?: "actorPortraitTransition"

        setContent {
            CinematicTheme {
                ActorDetailScreen(
                    initialName = initialName,
                    initialProfilePath = initialProfilePath,
                    initialCharacter = initialCharacter,
                    portraitTransitionName = targetTransitionName,
                    personDetails = personDetailsState.value,
                    isLoading = isLoadingState.value,
                    errorMessage = errorMessageState.value,
                    isBioFallbackEnglish = isBioFallbackEnglishState.value,
                    onPortraitReady = { startPostponedTransitionSafely() },
                    onBackClick = { supportFinishAfterTransition() },
                    onRetryClick = { loadPersonData() },
                    onMovieClick = { movie, sharedView, transitionName ->
                        openMovieDetail(movie, sharedView, transitionName)
                    },
                    onOpenExternalUrl = { url -> openExternalLink(url) }
                )
            }
        }

        if (personId > 0) {
            loadPersonData()
        } else {
            isLoadingState.value = false
            errorMessageState.value = getString(R.string.actor_error_loading)
        }
    }

    private fun loadPersonData() {
        isLoadingState.value = true
        errorMessageState.value = null
        isBioFallbackEnglishState.value = false

        val cachedKey = ApiKeyManager.getInstance().apiKey
        if (!cachedKey.isNullOrBlank()) {
            fetchPersonDetails(cachedKey)
        } else {
            ApiKeyManager.getInstance().fetchApiKey { fetchedKey, error ->
                if (!fetchedKey.isNullOrBlank()) {
                    fetchPersonDetails(fetchedKey)
                } else {
                    isLoadingState.value = false
                    errorMessageState.value = error?.message ?: getString(R.string.actor_error_loading)
                }
            }
        }
    }

    private fun fetchPersonDetails(apiKey: String) {
        val tmdbService = TMDBClient.getClient(apiKey).create(TMDBService::class.java)
        val tmdbLang = LanguageManager.getTmdbLanguage(this)

        tmdbService.getPersonDetails(
            personId = personId,
            apiKey = apiKey,
            language = tmdbLang,
            appendToResponse = "movie_credits,images,external_ids"
        ).enqueue(object : Callback<PersonDetails> {
            override fun onResponse(call: Call<PersonDetails>, response: Response<PersonDetails>) {
                if (response.isSuccessful && response.body() != null) {
                    val details = response.body()!!
                    personDetailsState.value = details
                    isLoadingState.value = false

                    if (tmdbLang.startsWith("es", ignoreCase = true) && details.biography.isNullOrBlank()) {
                        fetchEnglishBiographyFallback(tmdbService, apiKey, details)
                    }
                } else {
                    isLoadingState.value = false
                    errorMessageState.value = getString(R.string.actor_error_loading)
                }
            }

            override fun onFailure(call: Call<PersonDetails>, t: Throwable) {
                isLoadingState.value = false
                errorMessageState.value = t.localizedMessage ?: getString(R.string.actor_error_loading)
            }
        })
    }

    private fun fetchEnglishBiographyFallback(
        tmdbService: TMDBService,
        apiKey: String,
        currentDetails: PersonDetails
    ) {
        tmdbService.getPersonDetails(
            personId = personId,
            apiKey = apiKey,
            language = "en-US",
            appendToResponse = null
        ).enqueue(object : Callback<PersonDetails> {
            override fun onResponse(call: Call<PersonDetails>, response: Response<PersonDetails>) {
                val enBio = response.body()?.biography?.takeIf { it.isNotBlank() } ?: return
                if (currentDetails.biography.isNullOrBlank()) {
                    personDetailsState.value = currentDetails.copy(biography = enBio)
                    isBioFallbackEnglishState.value = true
                }
            }

            override fun onFailure(call: Call<PersonDetails>, t: Throwable) {
                // Keep empty Spanish biography gracefully
            }
        })
    }

    private fun openMovieDetail(movie: Movie, sharedView: View?, transitionName: String) {
        val intent = Intent(this, MovieDetailActivity::class.java).apply {
            putExtra("movie", movie)
            putExtra("transition_name", transitionName)
        }
        if (sharedView != null) {
            val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                this,
                sharedView,
                transitionName
            )
            ActivityCompat.startActivity(this, intent, options.toBundle())
        } else {
            startActivity(intent)
        }
    }

    private fun openExternalLink(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showMessage(this, getString(R.string.actor_no_link_app))
        } catch (_: Exception) {
            showMessage(this, getString(R.string.actor_no_link_app))
        }
    }
}

private val GoldAccent = Color(0xFFF5C518)
private val GoldAccentLightTheme = Color(0xFF9C6F00)
private const val INITIAL_FILMOGRAPHY_LIMIT = 10

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ActorDetailScreen(
    initialName: String,
    initialProfilePath: String?,
    initialCharacter: String?,
    portraitTransitionName: String,
    personDetails: PersonDetails?,
    isLoading: Boolean,
    errorMessage: String?,
    isBioFallbackEnglish: Boolean,
    onPortraitReady: () -> Unit,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onMovieClick: (Movie, View?, String) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val goldTextColor = if (isDark) GoldAccent else GoldAccentLightTheme
    val cardBorderColor = if (isDark) {
        Color.White.copy(alpha = 0.09f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    }
    val cardContainerColor = if (isDark) {
        Color(0xFF1D1C22)
    } else {
        MaterialTheme.colorScheme.surface
    }

    val listState = rememberLazyListState()
    val handleBackNavigation: () -> Unit = {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            coroutineScope.launch {
                listState.scrollToItem(0)
                onBackClick()
            }
        } else {
            onBackClick()
        }
    }

    BackHandler(onBack = handleBackNavigation)

    val showStickyTopBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 380
        }
    }

    val displayName = personDetails?.name?.takeIf { it.isNotBlank() } ?: initialName
    val primaryProfilePath = personDetails?.profilePath ?: initialProfilePath
    val langCode = LanguageManager.getLanguage(context)
    val displayLocale = remember(langCode) {
        if (langCode == "es") Locale.forLanguageTag("es-ES") else Locale.US
    }

    val knownForMovies = remember(personDetails?.movieCredits?.cast) {
        PersonUtils.extractKnownForMovies(personDetails?.movieCredits?.cast, limit = 10)
    }

    val castCredits = personDetails?.movieCredits?.cast
    val crewCredits = personDetails?.movieCredits?.crew

    val stats = remember(castCredits, crewCredits) {
        PersonUtils.computeCareerStats(castCredits, crewCredits)
    }

    val externalLinks = remember(personDetails?.externalIds, personDetails?.imdbId, personDetails?.homepage) {
        PersonUtils.buildExternalLinks(
            externalIds = personDetails?.externalIds,
            imdbIdFallback = personDetails?.imdbId,
            homepage = personDetails?.homepage
        )
    }

    val galleryPaths = remember(personDetails?.images?.profiles, primaryProfilePath) {
        val paths = personDetails?.images?.profiles
            .orEmpty()
            .mapNotNull { it.filePath?.takeIf(String::isNotBlank) }
            .distinct()
        if (paths.isEmpty() && !primaryProfilePath.isNullOrBlank()) {
            listOf(primaryProfilePath)
        } else {
            paths
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Cast, 1 = Crew
    var selectedSort by rememberSaveable { mutableStateOf(FilmographySort.YEAR_DESC) }
    var filmographySearchQuery by rememberSaveable { mutableStateOf("") }
    var showAllFilmography by rememberSaveable { mutableStateOf(false) }
    var bioExpanded by rememberSaveable { mutableStateOf(false) }
    var lightboxInitialIndex by remember { mutableStateOf<Int?>(null) }

    val sortedCast = remember(castCredits, selectedSort) {
        PersonUtils.deduplicateAndSortCast(castCredits, selectedSort)
    }
    val sortedCrew = remember(crewCredits, selectedSort) {
        PersonUtils.deduplicateAndSortCrew(crewCredits, selectedSort)
    }
    val filteredCast = remember(sortedCast, filmographySearchQuery) {
        PersonUtils.filterCastCredits(sortedCast, filmographySearchQuery)
    }
    val filteredCrew = remember(sortedCrew, filmographySearchQuery) {
        PersonUtils.filterCrewCredits(sortedCrew, filmographySearchQuery)
    }

    val backdropUrl = remember(knownForMovies, primaryProfilePath) {
        val movieBackdrop = knownForMovies.firstOrNull { !it.backdropPath.isNullOrBlank() }?.backdropPath
        when {
            !movieBackdrop.isNullOrBlank() -> "https://image.tmdb.org/t/p/w780$movieBackdrop"
            !primaryProfilePath.isNullOrBlank() -> "https://image.tmdb.org/t/p/w780$primaryProfilePath"
            else -> null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 32.dp),
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // 1. Atmospheric Backdrop + Overlapping Hero Portrait & Bio Header
            item {
                ActorHeroHeader(
                    displayName = displayName,
                    backdropUrl = backdropUrl,
                    profilePath = primaryProfilePath,
                    portraitTransitionName = portraitTransitionName,
                    initialCharacter = initialCharacter,
                    personDetails = personDetails,
                    displayLocale = displayLocale,
                    goldTextColor = goldTextColor,
                    isDark = isDark,
                    onPortraitReady = onPortraitReady,
                    onPortraitClick = {
                        if (galleryPaths.isNotEmpty()) {
                            val idx = if (!primaryProfilePath.isNullOrBlank()) {
                                galleryPaths.indexOf(primaryProfilePath).coerceAtLeast(0)
                            } else 0
                            lightboxInitialIndex = idx
                        }
                    }
                )
            }

            // Error state banner with retry
            if (errorMessage != null && personDetails == null) {
                item {
                    ErrorStateCard(
                        message = errorMessage,
                        onRetryClick = onRetryClick,
                        cardContainerColor = cardContainerColor,
                        cardBorderColor = cardBorderColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                    )
                }
            }

            // 2. Career Stats Strip (4 tonal glass cards)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                if (isLoading && personDetails == null) {
                    StatsSkeletonRow(modifier = Modifier.padding(horizontal = 16.dp))
                } else {
                    CareerStatsRow(
                        stats = stats,
                        popularity = personDetails?.popularity ?: 0.0,
                        cardContainerColor = cardContainerColor,
                        cardBorderColor = cardBorderColor,
                        goldTextColor = goldTextColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // 3. External Links Row (IMDb · Awards & Oscars + Socials + Website)
            if (externalLinks.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    ExternalLinksRow(
                        links = externalLinks,
                        isDark = isDark,
                        cardContainerColor = cardContainerColor,
                        cardBorderColor = cardBorderColor,
                        goldTextColor = goldTextColor,
                        onOpenUrl = onOpenExternalUrl
                    )
                }
            }

            // 4. Biography Glass Card + Also Known As
            item {
                Spacer(modifier = Modifier.height(18.dp))
                if (isLoading && personDetails == null) {
                    BiographySkeletonCard(modifier = Modifier.padding(horizontal = 16.dp))
                } else if (personDetails != null) {
                    BiographyCard(
                        biography = personDetails.biography,
                        alsoKnownAs = personDetails.alsoKnownAs,
                        isEnglishFallback = isBioFallbackEnglish,
                        expanded = bioExpanded,
                        onToggleExpand = { bioExpanded = !bioExpanded },
                        cardContainerColor = cardContainerColor,
                        cardBorderColor = cardBorderColor,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // 5. Known For Carousel
            if (knownForMovies.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    ActorSectionHeader(
                        title = stringResource(R.string.actor_known_for_title),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(knownForMovies, key = { "known_${it.id}" }) { credit ->
                            KnownForMovieCard(
                                credit = credit,
                                onClick = { sharedView, tName ->
                                    onMovieClick(credit.toMovie(), sharedView, tName)
                                }
                            )
                        }
                    }
                }
            }

            // 6. Photo Gallery Strip (only when there are multiple photos)
            if (galleryPaths.size > 1) {
                item {
                    Spacer(modifier = Modifier.height(24.dp))
                    ActorSectionHeader(
                        title = stringResource(R.string.actor_photo_gallery_title),
                        trailingLabel = stringResource(R.string.actor_tap_to_inspect),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        itemsIndexed(galleryPaths, key = { idx, path -> "photo_${idx}_$path" }) { index, filePath ->
                            Box(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(142.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, cardBorderColor, RoundedCornerShape(12.dp))
                                    .clickable { lightboxInitialIndex = index }
                            ) {
                                AsyncImage(
                                    model = "https://image.tmdb.org/t/p/w342$filePath",
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(R.drawable.ic_default_profile),
                                    error = painterResource(R.drawable.ic_default_profile),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            // 7. Full Filmography Header, Tabs & Sort Controls
            if (personDetails != null) {
                item {
                    Spacer(modifier = Modifier.height(26.dp))
                    ActorSectionHeader(
                        title = stringResource(R.string.actor_full_filmography_title),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FilmographyControls(
                        searchQuery = filmographySearchQuery,
                        selectedTab = selectedTab,
                        castCount = filteredCast.size,
                        crewCount = filteredCrew.size,
                        selectedSort = selectedSort,
                        cardContainerColor = cardContainerColor,
                        cardBorderColor = cardBorderColor,
                        onSearchQueryChange = { query ->
                            filmographySearchQuery = query
                            showAllFilmography = false
                        },
                        onSelectTab = {
                            selectedTab = it
                            showAllFilmography = false
                        },
                        onSelectSort = { selectedSort = it },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                val isSearching = filmographySearchQuery.isNotBlank()
                val isCastTab = selectedTab == 0
                val totalCount = if (isCastTab) filteredCast.size else filteredCrew.size

                if (totalCount == 0) {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = cardContainerColor),
                            border = BorderStroke(1.dp, cardBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = if (isSearching) Alignment.CenterHorizontally else Alignment.Start
                            ) {
                                Text(
                                    text = if (isSearching) {
                                        stringResource(R.string.actor_filmography_search_empty, filmographySearchQuery.trim())
                                    } else {
                                        stringResource(R.string.actor_no_filmography)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = if (isSearching) TextAlign.Center else TextAlign.Start
                                )
                                if (isSearching) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = { filmographySearchQuery = "" },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                                    ) {
                                        Text(
                                            text = stringResource(R.string.actor_filmography_clear_search),
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (isCastTab) {
                    val displayedCast = if (showAllFilmography || isSearching) {
                        filteredCast
                    } else {
                        filteredCast.take(INITIAL_FILMOGRAPHY_LIMIT)
                    }
                    items(displayedCast, key = { "cast_${it.id}" }) { credit ->
                        FilmographyRowCard(
                            title = credit.title ?: credit.originalTitle.orEmpty(),
                            releaseDate = credit.releaseDate,
                            subtitle = credit.character ?: stringResource(R.string.actor_role_unknown),
                            posterPath = credit.posterPath,
                            transitionName = "actorFilmographyPoster_cast_${credit.id}",
                            voteAverage = credit.voteAverage,
                            voteCount = credit.voteCount,
                            cardContainerColor = cardContainerColor,
                            cardBorderColor = cardBorderColor,
                            goldTextColor = goldTextColor,
                            isDark = isDark,
                            onClick = { sharedView, tName ->
                                onMovieClick(credit.toMovie(), sharedView, tName)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                } else {
                    val displayedCrew = if (showAllFilmography || isSearching) {
                        filteredCrew
                    } else {
                        filteredCrew.take(INITIAL_FILMOGRAPHY_LIMIT)
                    }
                    items(displayedCrew, key = { "crew_${it.id}" }) { credit ->
                        FilmographyRowCard(
                            title = credit.title ?: credit.originalTitle.orEmpty(),
                            releaseDate = credit.releaseDate,
                            subtitle = credit.job ?: credit.department.orEmpty(),
                            posterPath = credit.posterPath,
                            transitionName = "actorFilmographyPoster_crew_${credit.id}",
                            voteAverage = credit.voteAverage,
                            voteCount = credit.voteCount,
                            cardContainerColor = cardContainerColor,
                            cardBorderColor = cardBorderColor,
                            goldTextColor = goldTextColor,
                            isDark = isDark,
                            onClick = { sharedView, tName ->
                                onMovieClick(credit.toMovie(), sharedView, tName)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                }

                if (!isSearching && totalCount > INITIAL_FILMOGRAPHY_LIMIT) {
                    item {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { showAllFilmography = !showAllFilmography },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, cardBorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = cardContainerColor,
                                contentColor = MaterialTheme.colorScheme.onBackground
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(46.dp)
                        ) {
                            Text(
                                text = if (showAllFilmography) {
                                    stringResource(R.string.actor_show_less)
                                } else {
                                    stringResource(R.string.actor_show_all, totalCount)
                                },
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Sticky Top Scrim & Title when scrolled past hero
        AnimatedVisibility(
            visible = showStickyTopBar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 70.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Floating Circular Glassmorphic Back Button
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 16.dp, top = 10.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0x8C0F0E13))
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                .clickable(onClick = handleBackNavigation),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.back_arrow_desc),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Full-Screen Photo Lightbox Dialog
        val activeIndex = lightboxInitialIndex
        if (activeIndex != null && galleryPaths.isNotEmpty()) {
            PhotoGalleryLightboxDialog(
                photos = galleryPaths,
                initialIndex = activeIndex,
                personName = displayName,
                onDismiss = { lightboxInitialIndex = null }
            )
        }
    }
}

@Composable
private fun ActorHeroHeader(
    displayName: String,
    backdropUrl: String?,
    profilePath: String?,
    portraitTransitionName: String,
    initialCharacter: String?,
    personDetails: PersonDetails?,
    displayLocale: Locale,
    goldTextColor: Color,
    isDark: Boolean,
    onPortraitReady: () -> Unit,
    onPortraitClick: () -> Unit
) {
    val bgColor = MaterialTheme.colorScheme.background
    val heroHeight = 260.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Atmospheric Backdrop Image
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
            ) {
                if (!backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = backdropUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                        bgColor
                                    )
                                )
                            )
                    )
                }

                // Multi-stop vertical gradient fade into background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to Color.Black.copy(alpha = 0.45f),
                                    0.45f to bgColor.copy(alpha = 0.55f),
                                    0.85f to bgColor.copy(alpha = 0.92f),
                                    1.0f to bgColor
                                )
                            )
                        )
                )
            }

            // Overlapping Portrait & Actor Info Row
            Row(
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 132.dp)
            ) {
                // Portrait Card with subtle crimson border glow
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(178.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onPortraitClick)
                ) {
                    val portraitUrl = if (!profilePath.isNullOrBlank()) {
                        "https://image.tmdb.org/t/p/w500$profilePath"
                    } else null
                    val thumbUrl = if (!profilePath.isNullOrBlank()) {
                        "https://image.tmdb.org/t/p/w342$profilePath"
                    } else null
                    AndroidView(
                        factory = { ctx ->
                            val density = ctx.resources.displayMetrics.density
                            ImageView(ctx).apply {
                                scaleType = ImageView.ScaleType.CENTER_CROP
                                transitionName = portraitTransitionName
                                isClickable = false
                                isFocusable = false
                                clipToOutline = true
                                outlineProvider = object : ViewOutlineProvider() {
                                    override fun getOutline(v: View, outline: Outline) {
                                        outline.setRoundRect(0, 0, v.width, v.height, 16f * density)
                                    }
                                }
                            }
                        },
                        update = { imageView ->
                            imageView.transitionName = portraitTransitionName
                            imageView.visibility = View.VISIBLE
                            imageView.alpha = 1f
                            if (!portraitUrl.isNullOrEmpty()) {
                                if (imageView.tag != portraitUrl || imageView.drawable == null) {
                                    imageView.tag = portraitUrl
                                    val requestManager = Glide.with(imageView.context)
                                    val request = requestManager
                                        .load(portraitUrl)
                                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                                        .placeholder(R.drawable.ic_default_profile)
                                        .error(R.drawable.ic_default_profile)
                                        .listener(object : RequestListener<Drawable> {
                                            override fun onLoadFailed(
                                                e: GlideException?,
                                                model: Any?,
                                                target: Target<Drawable>,
                                                isFirstResource: Boolean
                                            ): Boolean {
                                                imageView.post { onPortraitReady() }
                                                return false
                                            }

                                            override fun onResourceReady(
                                                resource: Drawable,
                                                model: Any,
                                                target: Target<Drawable>,
                                                dataSource: DataSource,
                                                isFirstResource: Boolean
                                            ): Boolean {
                                                imageView.post { onPortraitReady() }
                                                return false
                                            }
                                        })
                                    if (!thumbUrl.isNullOrEmpty()) {
                                        request.thumbnail(requestManager.load(thumbUrl)).into(imageView)
                                    } else {
                                        request.into(imageView)
                                    }
                                }
                            } else {
                                imageView.tag = null
                                imageView.setImageResource(R.drawable.ic_default_profile)
                                imageView.post { onPortraitReady() }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 4.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            lineHeight = 28.sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (!initialCharacter.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = initialCharacter,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Department + Popularity Pills
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        val departmentLabel = localizedDepartment(personDetails?.knownForDepartment)
                        if (!departmentLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isDark) Color.White.copy(alpha = 0.12f)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        if (isDark) Color.White.copy(alpha = 0.14f)
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = departmentLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        val popularity = personDetails?.popularity ?: 0.0
                        if (popularity > 0.0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(GoldAccent.copy(alpha = if (isDark) 0.16f else 0.18f))
                                    .border(1.dp, GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_star_filled),
                                    contentDescription = null,
                                    tint = goldTextColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(
                                        R.string.actor_popularity_badge,
                                        String.format(displayLocale, "%.1f", popularity)
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = goldTextColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Birth / Death + Age
                    val formattedBirth = remember(personDetails?.birthday, displayLocale) {
                        PersonUtils.formatPersonDate(personDetails?.birthday, displayLocale)
                    }
                    val formattedDeath = remember(personDetails?.deathday, displayLocale) {
                        PersonUtils.formatPersonDate(personDetails?.deathday, displayLocale)
                    }
                    val age = remember(personDetails?.birthday, personDetails?.deathday) {
                        PersonUtils.calculateAge(personDetails?.birthday, personDetails?.deathday)
                    }

                    if (!formattedBirth.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            val ageSuffix = if (age != null) {
                                " (${stringResource(R.string.actor_age_years, age)})"
                            } else ""
                            Text(
                                text = formattedBirth + ageSuffix,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!formattedDeath.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${stringResource(R.string.actor_died)}: $formattedDeath",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Place of Birth
                    val birthplace = personDetails?.placeOfBirth?.takeIf { it.isNotBlank() }
                    if (birthplace != null) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = birthplace,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CareerStatsRow(
    stats: PersonCareerStats,
    popularity: Double,
    cardContainerColor: Color,
    cardBorderColor: Color,
    goldTextColor: Color,
    modifier: Modifier = Modifier
) {
    val spanText = when {
        stats.firstYear != null && stats.lastYear != null && stats.firstYear != stats.lastYear ->
            "${stats.firstYear.toString().takeLast(2)}–${stats.lastYear.toString().takeLast(2)}"
        stats.firstYear != null -> stats.firstYear.toString()
        else -> "—"
    }

    val avgText = stats.averageRating?.let {
        String.format(Locale.US, "%.1f", it)
    } ?: "—"

    val popText = if (popularity > 0.0) {
        String.format(Locale.US, "%.1f", popularity)
    } else "—"

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        StatGlassCard(
            value = stats.totalMovies.toString(),
            label = stringResource(R.string.actor_stat_movies),
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            modifier = Modifier.weight(1f)
        )
        StatGlassCard(
            value = avgText,
            label = stringResource(R.string.actor_stat_avg_rating),
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            showGoldStar = stats.averageRating != null,
            goldTextColor = goldTextColor,
            modifier = Modifier.weight(1f)
        )
        StatGlassCard(
            value = spanText,
            label = stringResource(R.string.actor_stat_career),
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            modifier = Modifier.weight(1f)
        )
        StatGlassCard(
            value = popText,
            label = stringResource(R.string.actor_stat_popularity),
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatGlassCard(
    value: String,
    label: String,
    cardContainerColor: Color,
    cardBorderColor: Color,
    modifier: Modifier = Modifier,
    showGoldStar: Boolean = false,
    goldTextColor: Color = GoldAccent
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showGoldStar) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star_filled),
                        contentDescription = null,
                        tint = goldTextColor,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                Text(
                    text = value,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExternalLinksRow(
    links: List<PersonExternalLink>,
    isDark: Boolean,
    cardContainerColor: Color,
    cardBorderColor: Color,
    goldTextColor: Color,
    onOpenUrl: (String) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        links.forEach { link ->
            val isImdb = link.platform == SocialPlatform.IMDB
            val displayLabel = when (link.platform) {
                SocialPlatform.IMDB -> stringResource(R.string.actor_imdb_awards_label)
                SocialPlatform.WEBSITE -> stringResource(R.string.actor_website_label)
                else -> link.label
            }
            val bgColor = if (isImdb) {
                GoldAccent.copy(alpha = if (isDark) 0.16f else 0.18f)
            } else {
                cardContainerColor
            }
            val borderColor = if (isImdb) {
                GoldAccent.copy(alpha = 0.65f)
            } else {
                cardBorderColor
            }
            val textColor = if (isImdb) goldTextColor else MaterialTheme.colorScheme.onSurface

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(bgColor)
                    .border(1.dp, borderColor, RoundedCornerShape(50))
                    .clickable { onOpenUrl(link.url) }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                if (isImdb) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star_filled),
                        contentDescription = null,
                        tint = goldTextColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = displayLabel,
                    fontSize = 12.sp,
                    fontWeight = if (isImdb) FontWeight.Bold else FontWeight.SemiBold,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BiographyCard(
    biography: String?,
    alsoKnownAs: List<String>?,
    isEnglishFallback: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    cardContainerColor: Color,
    cardBorderColor: Color,
    modifier: Modifier = Modifier
) {
    val cleanBio = biography?.trim()?.takeIf(String::isNotEmpty)
    val aliases = alsoKnownAs.orEmpty().map { it.trim() }.filter(String::isNotEmpty).distinct().take(6)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            ActorSectionHeader(title = stringResource(R.string.actor_biography_title))

            if (isEnglishFallback) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.actor_bio_english_fallback),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (cleanBio != null) {
                var isOverflowing by remember(cleanBio) { mutableStateOf(false) }

                Text(
                    text = cleanBio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                    lineHeight = 21.sp,
                    maxLines = if (expanded) Int.MAX_VALUE else 5,
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = { result ->
                        if (!expanded) {
                            isOverflowing = result.hasVisualOverflow
                        }
                    }
                )

                if (isOverflowing || expanded) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onToggleExpand)
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                    ) {
                        Text(
                            text = if (expanded) {
                                stringResource(R.string.actor_read_less)
                            } else {
                                stringResource(R.string.actor_read_more)
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.actor_no_biography),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (aliases.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.actor_also_known_as),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    aliases.forEach { alias ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                                .border(1.dp, cardBorderColor, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = alias,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KnownForMovieCard(
    credit: PersonCastCredit,
    onClick: (View?, String) -> Unit
) {
    val year = remember(credit.releaseDate) { PersonUtils.extractReleaseYear(credit.releaseDate) }
    val posterUrl = if (!credit.posterPath.isNullOrBlank()) {
        "https://image.tmdb.org/t/p/w342${credit.posterPath}"
    } else null
    val transitionName = "actorKnownForPoster_${credit.id}"
    var posterViewRef by remember { mutableStateOf<View?>(null) }

    Column(
        modifier = Modifier
            .width(122.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick(posterViewRef, transitionName) }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AndroidView(
                factory = { ctx ->
                    val density = ctx.resources.displayMetrics.density
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        this.transitionName = transitionName
                        isClickable = false
                        isFocusable = false
                        clipToOutline = true
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, outline: Outline) {
                                outline.setRoundRect(0, 0, v.width, v.height, 12f * density)
                            }
                        }
                        posterViewRef = this
                    }
                },
                update = { imageView ->
                    imageView.transitionName = transitionName
                    imageView.visibility = View.VISIBLE
                    imageView.alpha = 1f
                    posterViewRef = imageView
                    if (!posterUrl.isNullOrEmpty()) {
                        if (imageView.tag != posterUrl || imageView.drawable == null) {
                            imageView.tag = posterUrl
                            Glide.with(imageView.context)
                                .load(posterUrl)
                                .diskCacheStrategy(DiskCacheStrategy.ALL)
                                .placeholder(R.drawable.placeholder_poster)
                                .error(R.drawable.placeholder_poster)
                                .into(imageView)
                        }
                    } else {
                        imageView.tag = null
                        imageView.setImageResource(R.drawable.placeholder_poster)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (credit.voteAverage > 0.0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(0.75.dp, GoldAccent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star_filled),
                        contentDescription = null,
                        tint = GoldAccent,
                        modifier = Modifier.size(10.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f", credit.voteAverage),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = GoldAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = credit.title ?: credit.originalTitle.orEmpty(),
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!credit.character.isNullOrBlank()) {
            Text(
                text = credit.character.orEmpty(),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (year != null) {
            Text(
                text = year.toString(),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
            )
        }
    }
}

@Composable
private fun FilmographyControls(
    searchQuery: String,
    selectedTab: Int,
    castCount: Int,
    crewCount: Int,
    selectedSort: FilmographySort,
    cardContainerColor: Color,
    cardBorderColor: Color,
    onSearchQueryChange: (String) -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectSort: (FilmographySort) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.actor_filmography_search_hint),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.actor_filmography_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = cardContainerColor,
                unfocusedContainerColor = cardContainerColor,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = cardBorderColor,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary
            ),
            textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Cast / Crew Segmented Toggle
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(cardContainerColor)
                .border(1.dp, cardBorderColor, RoundedCornerShape(50))
                .padding(3.dp)
        ) {
            SegmentTabButton(
                label = stringResource(R.string.actor_tab_cast, castCount),
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) }
            )
            SegmentTabButton(
                label = stringResource(R.string.actor_tab_crew, crewCount),
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Sort Chips Row
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            SortChip(
                label = stringResource(R.string.actor_sort_recent),
                selected = selectedSort == FilmographySort.YEAR_DESC,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                onClick = { onSelectSort(FilmographySort.YEAR_DESC) }
            )
            SortChip(
                label = stringResource(R.string.actor_sort_rating),
                selected = selectedSort == FilmographySort.RATING_DESC,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                onClick = { onSelectSort(FilmographySort.RATING_DESC) }
            )
            SortChip(
                label = stringResource(R.string.actor_sort_popular),
                selected = selectedSort == FilmographySort.POPULARITY_DESC,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                onClick = { onSelectSort(FilmographySort.POPULARITY_DESC) }
            )
        }
    }
}

@Composable
private fun SegmentTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun SortChip(
    label: String,
    selected: Boolean,
    cardContainerColor: Color,
    cardBorderColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else cardContainerColor)
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else cardBorderColor,
                shape = RoundedCornerShape(50)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FilmographyRowCard(
    title: String,
    releaseDate: String?,
    subtitle: String,
    posterPath: String?,
    transitionName: String,
    voteAverage: Double,
    voteCount: Int,
    cardContainerColor: Color,
    cardBorderColor: Color,
    goldTextColor: Color,
    isDark: Boolean,
    onClick: (View?, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val year = remember(releaseDate) { PersonUtils.extractReleaseYear(releaseDate) }
    val posterUrl = if (!posterPath.isNullOrBlank()) {
        "https://image.tmdb.org/t/p/w342$posterPath"
    } else null
    var posterViewRef by remember { mutableStateOf<View?>(null) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick(posterViewRef, transitionName) }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            AndroidView(
                factory = { ctx ->
                    val density = ctx.resources.displayMetrics.density
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        this.transitionName = transitionName
                        isClickable = false
                        isFocusable = false
                        clipToOutline = true
                        outlineProvider = object : ViewOutlineProvider() {
                            override fun getOutline(v: View, outline: Outline) {
                                outline.setRoundRect(0, 0, v.width, v.height, 8f * density)
                            }
                        }
                        posterViewRef = this
                    }
                },
                update = { imageView ->
                    imageView.transitionName = transitionName
                    imageView.visibility = View.VISIBLE
                    imageView.alpha = 1f
                    posterViewRef = imageView
                    if (!posterUrl.isNullOrEmpty()) {
                        if (imageView.tag != posterUrl || imageView.drawable == null) {
                            imageView.tag = posterUrl
                            Glide.with(imageView.context)
                                .load(posterUrl)
                                .diskCacheStrategy(DiskCacheStrategy.ALL)
                                .placeholder(R.drawable.placeholder_poster)
                                .error(R.drawable.placeholder_poster)
                                .into(imageView)
                        }
                    } else {
                        imageView.tag = null
                        imageView.setImageResource(R.drawable.placeholder_poster)
                    }
                },
                modifier = Modifier
                    .width(46.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (year != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = year.toString(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (voteAverage > 0.0 && voteCount > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(GoldAccent.copy(alpha = if (isDark) 0.14f else 0.16f))
                        .border(1.dp, GoldAccent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_star_filled),
                        contentDescription = null,
                        tint = goldTextColor,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f", voteAverage),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = goldTextColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ActorSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingLabel: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (!trailingLabel.isNullOrBlank()) {
            Text(
                text = trailingLabel,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatsSkeletonRow(modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        repeat(4) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ShimmerBrush())
            )
        }
    }
}

@Composable
private fun BiographySkeletonCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ShimmerBrush())
    )
}

@Composable
private fun ErrorStateCard(
    message: String,
    onRetryClick: () -> Unit,
    cardContainerColor: Color,
    cardBorderColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onRetryClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.actor_retry),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGalleryLightboxDialog(
    photos: List<String>,
    initialIndex: Int,
    personName: String,
    onDismiss: () -> Unit
) {
    val safeInitial = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { photos.size })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 72.dp)
                ) {
                    AsyncImage(
                        model = "https://image.tmdb.org/t/p/w780${photos[page]}",
                        contentDescription = personName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.actor_photo_counter, pagerState.currentPage + 1, photos.size),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.close),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun localizedDepartment(department: String?): String? {
    val clean = department?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return when (clean.lowercase(Locale.ROOT)) {
        "acting" -> stringResource(R.string.actor_dept_acting)
        "directing" -> stringResource(R.string.actor_dept_directing)
        "production" -> stringResource(R.string.actor_dept_production)
        "writing" -> stringResource(R.string.actor_dept_writing)
        "camera" -> stringResource(R.string.actor_dept_camera)
        "sound" -> stringResource(R.string.actor_dept_sound)
        "editing" -> stringResource(R.string.actor_dept_editing)
        "art" -> stringResource(R.string.actor_dept_art)
        "visual effects" -> stringResource(R.string.actor_dept_vfx)
        else -> clean
    }
}
