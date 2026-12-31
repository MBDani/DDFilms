package com.merino.ddfilms.ui.fragment

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.app.ActivityOptionsCompat
import androidx.fragment.app.Fragment
import android.widget.ImageView
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import coil.compose.AsyncImage
import com.merino.ddfilms.R
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.api.TMDBService
import com.merino.ddfilms.configuration.ApiKeyManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.SearchResponse
import com.merino.ddfilms.ui.MovieDetailActivity
import com.merino.ddfilms.ui.components.MoviePosterCard
import com.merino.ddfilms.ui.components.ShimmerBrush
import com.merino.ddfilms.ui.theme.CinematicTheme
import androidx.compose.ui.platform.LocalContext
import com.merino.ddfilms.utils.LanguageManager
import com.merino.ddfilms.utils.Utils.showMessage
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PopularFragment : Fragment() {

    private lateinit var tmdbService: TMDBService
    private val popularMoviesState = mutableStateOf<List<Movie>>(emptyList())
    private val isLoadingState = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tmdbService = TMDBClient.getClient(ApiKeyManager.getInstance().apiKey ?: "").create(TMDBService::class.java)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        loadData()
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CinematicTheme {
                    PopularScreen(
                        popularMovies = popularMoviesState.value,
                        isLoading = isLoadingState.value,
                        onMovieClick = { movie, view, transitionName ->
                            val tName = view?.transitionName ?: transitionName
                            val intent = Intent(requireContext(), MovieDetailActivity::class.java).apply {
                                putExtra("movie", movie)
                                putExtra("transition_name", tName)
                            }
                            if (view != null) {
                                val options = ActivityOptionsCompat.makeSceneTransitionAnimation(
                                    requireActivity(),
                                    view,
                                    tName
                                )
                                ActivityCompat.startActivity(requireContext(), intent, options.toBundle())
                            } else {
                                startActivity(intent)
                            }
                        }
                    )
                }
            }
        }
    }

    private fun loadData() {
        isLoadingState.value = true
        ApiKeyManager.getInstance().fetchApiKey { apiKey, error ->
            if (!isAdded) return@fetchApiKey
            if (error != null || apiKey.isNullOrBlank()) {
                isLoadingState.value = false
                showMessage(context, getString(R.string.error_getting_api_key, error?.message ?: ""))
                return@fetchApiKey
            }
            val service = TMDBClient.getClient(apiKey).create(TMDBService::class.java)
            tmdbService = service
            service.getPopularMovies(apiKey, LanguageManager.getTmdbLanguage(requireContext())).enqueue(object : Callback<SearchResponse> {
                override fun onResponse(call: Call<SearchResponse>, response: Response<SearchResponse>) {
                    if (!isAdded) return
                    isLoadingState.value = false
                    if (response.isSuccessful && response.body() != null) {
                        popularMoviesState.value = response.body()!!.results ?: emptyList()
                    } else {
                        showMessage(context, getString(R.string.error_loading_popular))
                    }
                }

                override fun onFailure(call: Call<SearchResponse>, t: Throwable) {
                    if (!isAdded) return
                    isLoadingState.value = false
                    showMessage(context, getString(R.string.error_connection, t.message))
                }
            })
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PopularScreen(
    popularMovies: List<Movie>,
    isLoading: Boolean,
    onMovieClick: (Movie, View?, String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (isLoading) {
            PopularShimmerScreen()
        } else if (popularMovies.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.no_popular_movies),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        } else {
            val carouselMovies = popularMovies.take(5)
            val rail1Movies = popularMovies.drop(5).take(7)
            val rail2Movies = popularMovies.drop(12)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
            ) {
            // Hero Pager
            item {
                val pagerState = rememberPagerState(pageCount = { carouselMovies.size })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) { page ->
                    val movie = carouselMovies[page]
                    var backdropViewRef by remember { mutableStateOf<View?>(null) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { onMovieClick(movie, backdropViewRef, "movieBackdropTransition") }
                    ) {
                        val backdropUrl = if (!movie.backdropPath.isNullOrEmpty()) {
                            "https://image.tmdb.org/t/p/w780${movie.backdropPath}"
                        } else if (!movie.posterPath.isNullOrEmpty()) {
                            "https://image.tmdb.org/t/p/w500${movie.posterPath}"
                        } else null

                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    scaleType = ImageView.ScaleType.CENTER_CROP
                                    transitionName = "movieBackdropTransition"
                                    backdropViewRef = this
                                }
                            },
                            update = { imageView ->
                                backdropViewRef = imageView
                                if (!backdropUrl.isNullOrEmpty()) {
                                    Glide.with(imageView.context)
                                        .load(backdropUrl)
                                        .placeholder(R.drawable.placeholder_poster)
                                        .error(R.drawable.placeholder_poster)
                                        .into(imageView)
                                } else {
                                    imageView.setImageResource(R.drawable.placeholder_poster)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Backdrop dynamic gradient
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                                            MaterialTheme.colorScheme.background
                                        )
                                    )
                                )
                        )

                        // Title/Overview Overlay
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            val currentLanguage = LanguageManager.getLanguage(LocalContext.current)
                            Text(
                                text = movie.getDisplayTitle(currentLanguage),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    fontSize = 24.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = movie.getDisplayOverview(currentLanguage) ?: "",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Rail 1: Tendencias
            if (rail1Movies.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.trending_this_week),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 18.sp
                        ),
                        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(rail1Movies, key = { it.id }) { movie ->
                            MoviePosterCard(
                                movie = movie,
                                onClick = { view ->
                                    val tName = view?.transitionName ?: if (movie.id != 0) "moviePoster_${movie.id}" else "moviePosterTransition"
                                    onMovieClick(movie, view, tName)
                                },
                                modifier = Modifier.width(120.dp)
                            )
                        }
                    }
                }
            }

            // Rail 2: Favoritas del Público
            if (rail2Movies.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.audience_favorites),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 18.sp
                        ),
                        modifier = Modifier.padding(start = 16.dp, top = 28.dp, bottom = 12.dp)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(rail2Movies, key = { it.id }) { movie ->
                            MoviePosterCard(
                                movie = movie,
                                onClick = { view ->
                                    val tName = view?.transitionName ?: if (movie.id != 0) "moviePoster_${movie.id}" else "moviePosterTransition"
                                    onMovieClick(movie, view, tName)
                                },
                                modifier = Modifier.width(120.dp)
                            )
                        }
                    }
                }
            }

            // Extra space at bottom
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
}

@Composable
fun PopularShimmerScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ShimmerBrush())
        )
        Spacer(modifier = Modifier.height(24.dp))
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ShimmerBrush())
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(110.dp)
                        .height(165.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ShimmerBrush())
                )
            }
        }
    }
}
