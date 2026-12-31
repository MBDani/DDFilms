package com.merino.ddfilms.ui.fragment

import android.content.Intent
import com.merino.ddfilms.ui.MainActivity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import com.merino.ddfilms.utils.DateFormatter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.merino.ddfilms.R
import com.merino.ddfilms.api.FirebaseManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.Review
import com.merino.ddfilms.ui.MovieDetailActivity
import com.merino.ddfilms.ui.components.CinematicRatingBar
import com.merino.ddfilms.ui.components.ReportReviewBottomSheet
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.utils.ReviewUtil
import com.merino.ddfilms.utils.Utils.showMessage

class ReviewsFragment : Fragment() {

    private lateinit var reviewUtil: ReviewUtil
    private val firebaseManager = FirebaseManager.getInstance()
    private val reviewsState = mutableStateOf<List<Review>>(emptyList())
    private val currentFilterState = mutableStateOf("recientes")
    private val dateFormatter = DateFormatter()
    private val reviewToReportState = mutableStateOf<Review?>(null)
    private val isSubmittingReportState = mutableStateOf(false)
    private val reportErrorState = mutableStateOf<String?>(null)

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        reviewUtil = ReviewUtil(requireContext())
        setupReviewUtil()

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
                CinematicTheme {
                    ReviewsScreen(
                        reviews = reviewsState.value,
                        currentFilter = currentFilterState.value,
                        currentUserId = currentUserId,
                        onFilterChange = { filter ->
                            currentFilterState.value = filter
                            applyFilter(filter)
                        },
                        onLikeClick = { review ->
                            val index = reviewUtil.reviewsList.indexOfFirst { it.id == review.id }
                            if (index != -1) {
                                reviewUtil.onLikeClicked(review, index)
                            }
                        },
                        onDislikeClick = { review ->
                            val index = reviewUtil.reviewsList.indexOfFirst { it.id == review.id }
                            if (index != -1) {
                                reviewUtil.onDislikeClicked(review, index)
                            }
                        },
                        onReportClick = { review ->
                            reportErrorState.value = null
                            reviewToReportState.value = review
                        },
                        onReviewClick = { review, view ->
                            val intent = Intent(requireContext(), MovieDetailActivity::class.java).apply {
                                val movie = Movie().apply {
                                    id = review.movieId
                                    title = review.movieTitle
                                    posterPath = review.posterPath
                                    backdropPath = review.backdropPath
                                }
                                val tName = view?.transitionName ?: if (movie.id != 0) "moviePoster_${movie.id}" else "moviePosterTransition"
                                putExtra("movie", movie)
                                putExtra("highlight_review_id", review.id)
                                putExtra("transition_name", tName)
                            }
                            if (view != null) {
                                val tName = view.transitionName ?: "moviePosterTransition"
                                val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(
                                    requireActivity(),
                                    view,
                                    tName
                                )
                                androidx.core.app.ActivityCompat.startActivity(requireContext(), intent, options.toBundle())
                            } else {
                                startActivity(intent)
                            }
                        },
                        onBackClick = {
                            if (parentFragmentManager.backStackEntryCount > 0) {
                                parentFragmentManager.popBackStack()
                            } else {
                                (activity as? MainActivity)?.loadFragment(ProfileFragment())
                            }
                        }
                    )

                    val reviewToReport = reviewToReportState.value
                    if (reviewToReport != null) {
                        ReportReviewBottomSheet(
                            isSubmitting = isSubmittingReportState.value,
                            errorMessage = reportErrorState.value,
                            onDismiss = {
                                if (!isSubmittingReportState.value) {
                                    reviewToReportState.value = null
                                    reportErrorState.value = null
                                }
                            },
                            onSubmit = { reason ->
                                submitReviewReport(reviewToReport, reason)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::reviewUtil.isInitialized) {
            reviewUtil.loadAllReviews()
        }
    }

    private fun setupReviewUtil() {
        reviewUtil.setOnReviewsLoadedListener {
            reviewsState.value = reviewUtil.reviewsList.toList()
        }
        reviewUtil.setOnReviewsUpdatedListener { updatedList ->
            reviewsState.value = updatedList
        }
        applyFilter(currentFilterState.value)

        reviewUtil.reviewAdapter.registerAdapterDataObserver(object : androidx.recyclerview.widget.RecyclerView.AdapterDataObserver() {
            override fun onChanged() {
                super.onChanged()
                reviewsState.value = reviewUtil.reviewsList.toList()
            }

            override fun onItemRangeChanged(positionStart: Int, itemCount: Int) {
                super.onItemRangeChanged(positionStart, itemCount)
                reviewsState.value = reviewUtil.reviewsList.toList()
            }

            override fun onItemRangeInserted(positionStart: Int, itemCount: Int) {
                super.onItemRangeInserted(positionStart, itemCount)
                reviewsState.value = reviewUtil.reviewsList.toList()
            }

            override fun onItemRangeRemoved(positionStart: Int, itemCount: Int) {
                super.onItemRangeRemoved(positionStart, itemCount)
                reviewsState.value = reviewUtil.reviewsList.toList()
            }
        })
    }

    private fun submitReviewReport(review: Review, reason: String?) {
        val reviewId = review.id
        val authorUid = review.userId
        if (reviewId.isNullOrBlank() || authorUid.isNullOrBlank()) {
            reportErrorState.value = getString(R.string.report_review_error)
            return
        }
        isSubmittingReportState.value = true
        reportErrorState.value = null
        firebaseManager.reportReview(reviewId, authorUid, reason) { _, error ->
            isSubmittingReportState.value = false
            if (error != null) {
                reportErrorState.value = getString(R.string.report_review_error)
            } else {
                reviewToReportState.value = null
                reportErrorState.value = null
                showMessage(context, getString(R.string.report_review_success))
            }
        }
    }

    private fun applyFilter(filter: String) {
        when (filter) {
            "recientes" -> reviewUtil.sortReviews(dateFormatter.reviewDateDescComparator())
            "antiguas" -> reviewUtil.sortReviews(dateFormatter.reviewDateAscComparator())
            "likes" -> reviewUtil.sortReviews(dateFormatter.reviewLikesDescComparator())
            "dislikes" -> reviewUtil.sortReviews(dateFormatter.reviewDislikesDescComparator())
            "mejor_valoracion" -> reviewUtil.sortReviews(dateFormatter.reviewRatingDescComparator())
            "peor_valoracion" -> reviewUtil.sortReviews(dateFormatter.reviewRatingAscComparator())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewsScreen(
    reviews: List<Review>,
    currentFilter: String,
    currentUserId: String? = null,
    onFilterChange: (String) -> Unit,
    onLikeClick: (Review) -> Unit,
    onDislikeClick: (Review) -> Unit,
    onReportClick: (Review) -> Unit = {},
    onReviewClick: (Review, View?) -> Unit,
    onBackClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.back_arrow_desc),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.community_reviews_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
            }

        ScrollableTabRow(
            selectedTabIndex = getFilterIndex(currentFilter),
            edgePadding = 16.dp,
            divider = {},
            containerColor = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            val filters = listOf(
                "recientes" to R.string.tab_recent,
                "antiguas" to R.string.tab_oldest,
                "likes" to R.string.tab_likes,
                "dislikes" to R.string.tab_dislikes,
                "mejor_valoracion" to R.string.tab_highest_rating,
                "peor_valoracion" to R.string.tab_lowest_rating
            )
            filters.forEachIndexed { index, (id, labelRes) ->
                Tab(
                    selected = currentFilter == id,
                    onClick = { onFilterChange(id) },
                    text = { Text(stringResource(labelRes), fontSize = 13.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (reviews.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.no_reviews_available), color = Color.Gray)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = reviews,
                    key = { index, review -> review.id ?: index }
                ) { index, review ->
                    ReviewsItemCard(
                        review = review,
                        currentUserId = currentUserId,
                        onLikeClick = onLikeClick,
                        onDislikeClick = onDislikeClick,
                        onReportClick = onReportClick,
                        onCardClick = { view -> onReviewClick(review, view) }
                    )
                }
            }
        }
    }
}
}

private fun getFilterIndex(filter: String): Int {
    return when (filter) {
        "recientes" -> 0
        "antiguas" -> 1
        "likes" -> 2
        "dislikes" -> 3
        "mejor_valoracion" -> 4
        "peor_valoracion" -> 5
        else -> 0
    }
}

@Composable
fun ReviewsItemCard(
    review: Review,
    currentUserId: String? = null,
    onLikeClick: (Review) -> Unit,
    onDislikeClick: (Review) -> Unit,
    onReportClick: (Review) -> Unit = {},
    onCardClick: (View?) -> Unit,
    modifier: Modifier = Modifier
) {
    var posterViewRef by remember { mutableStateOf<View?>(null) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCardClick(posterViewRef) }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // User Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = review.userProfileImageUrl ?: R.drawable.ic_default_profile,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.userName ?: stringResource(R.string.default_user_name),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val formattedDate = remember(review.reviewDate) {
                        DateFormatter().getFormattedDate(review.reviewDate)
                    }
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                CinematicRatingBar(
                    rating = review.rating ?: 0f,
                    onRatingChanged = {},
                    starSize = 12.dp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Movie Info Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(8.dp)
            ) {
                val posterUrl = if (!review.posterPath.isNullOrEmpty()) {
                    "https://image.tmdb.org/t/p/w200${review.posterPath}"
                } else null

                val tName = if (review.movieId != 0) "moviePoster_${review.movieId}" else "moviePosterTransition"

                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            this.transitionName = tName
                            clipToOutline = true
                            outlineProvider = object : android.view.ViewOutlineProvider() {
                                override fun getOutline(v: View, outline: android.graphics.Outline) {
                                    val radius = 4f * ctx.resources.displayMetrics.density
                                    outline.setRoundRect(0, 0, v.width, v.height, radius)
                                }
                            }
                            posterViewRef = this
                        }
                    },
                    update = { imageView ->
                        imageView.transitionName = tName
                        imageView.visibility = View.VISIBLE
                        imageView.alpha = 1f
                        posterViewRef = imageView
                        if (!posterUrl.isNullOrEmpty()) {
                            Glide.with(imageView.context)
                                .load(posterUrl)
                                .placeholder(R.drawable.placeholder_poster)
                                .error(R.drawable.placeholder_poster)
                                .into(imageView)
                        } else {
                            imageView.setImageResource(R.drawable.placeholder_poster)
                        }
                    },
                    modifier = Modifier
                        .width(40.dp)
                        .height(60.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = review.movieTitle ?: stringResource(R.string.default_movie_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Review Content
            Text(
                text = review.reviewText ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Likes/Dislikes & Report Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val liked = review.isLikedByCurrentUser
                val disliked = review.isDislikedByCurrentUser

                val likeActiveColor = colorResource(id = R.color.accent_green_dark)
                val dislikeActiveColor = colorResource(id = R.color.accent_red)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onLikeClick(review) }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_thumb_up),
                        contentDescription = stringResource(R.string.like_review),
                        tint = if (liked) likeActiveColor else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = (review.likeCount?.size ?: 0).toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (liked) likeActiveColor else Color.Gray
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { onDislikeClick(review) }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_thumb_down),
                        contentDescription = stringResource(R.string.dislike_review),
                        tint = if (disliked) dislikeActiveColor else Color.Gray,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = (review.dislikeCount?.size ?: 0).toString(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (disliked) dislikeActiveColor else Color.Gray
                    )
                }

                if (currentUserId != null && !review.userId.isNullOrBlank() && review.userId != currentUserId && !review.id.isNullOrBlank()) {
                    Spacer(modifier = Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onReportClick(review) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_flag),
                            contentDescription = stringResource(R.string.report_review_action),
                            tint = Color.Gray,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.report_review_action),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}
