package com.merino.ddfilms.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.transition.Transition
import android.util.LruCache
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import coil.compose.AsyncImage
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.target.Target
import com.merino.ddfilms.R
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.api.TMDBService
import com.merino.ddfilms.api.WikidataAwardsClient
import com.merino.ddfilms.configuration.ApiKeyManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.PersonAward
import com.merino.ddfilms.model.PersonCastCredit
import com.merino.ddfilms.model.PersonCrewCredit
import com.merino.ddfilms.model.PersonDetails
import com.merino.ddfilms.transitions.DetailsTransition
import com.merino.ddfilms.ui.components.ShimmerBrush
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.utils.CareerRole
import com.merino.ddfilms.utils.FilmographySort
import com.merino.ddfilms.utils.LanguageManager
import com.merino.ddfilms.utils.PersonCareerStats
import com.merino.ddfilms.utils.PersonUtils
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Locale
import java.util.concurrent.Executors

private data class PreparedActorData(
    val roles: List<CareerRole>,
    val stats: PersonCareerStats,
    val knownForMovies: List<PersonCastCredit>,
    val galleryPaths: List<String>,
    val defaultSortedCast: List<PersonCastCredit>,
    val defaultSortedDirecting: List<PersonCrewCredit>,
    val defaultSortedCrew: List<PersonCrewCredit>,
    val topBackdropPath: String?
)

private data class CachedActorData(
    val details: PersonDetails,
    val prepared: PreparedActorData,
    val awards: List<PersonAward>? = null
)

private class RoundedOutlineProvider(private val radiusPx: Float) : ViewOutlineProvider() {
    override fun getOutline(view: View, outline: Outline) {
        outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
    }
}

class ActorDetailActivity : AppCompatActivity() {

    private var personId: Int = 0
    private var initialName: String = ""
    private var initialProfilePath: String? = null
    private var initialCharacter: String? = null
    private var cacheKey: String = ""

    private lateinit var nestedScrollView: NestedScrollView
    private lateinit var backdropImageView: ImageView
    private lateinit var portraitImageView: ImageView
    private lateinit var stickyTitleBar: FrameLayout
    private lateinit var stickyTitleTextView: TextView

    private val personDetailsState = mutableStateOf<PersonDetails?>(null)
    private val preparedDataState = mutableStateOf<PreparedActorData?>(null)
    private val awardsState = mutableStateOf<List<PersonAward>>(emptyList())
    private val isAwardsLoadingState = mutableStateOf(false)
    private val isLoadingState = mutableStateOf(true)
    private val errorMessageState = mutableStateOf<String?>(null)
    private val isBioFallbackEnglishState = mutableStateOf(false)
    private val lightboxInitialIndexState = mutableStateOf<Int?>(null)

    private var loadedPortraitPath: String? = null
    private var loadedBackdropUrl: String? = null
    private var transitionStarted = false
    private var transitionFinished = false
    private var isStickyBarVisible = false
    private var pendingBodyPayload: Pair<PersonDetails, PreparedActorData>? = null
    private var rawAwards: List<PersonAward>? = null
    private var awardsDetails: PersonDetails? = null
    private var awardsFallbackTried = false
    private var pendingAwards: List<PersonAward>? = null
    private var finalAwards: List<PersonAward>? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val EXTRA_PERSON_ID = "extra_person_id"
        const val EXTRA_PERSON_NAME = "extra_person_name"
        const val EXTRA_PERSON_PROFILE_PATH = "extra_person_profile_path"
        const val EXTRA_PERSON_CHARACTER = "extra_person_character"
        const val EXTRA_TRANSITION_NAME = "transition_name"

        private val actorCache = LruCache<String, CachedActorData>(20)
        private val prepExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "actor-detail-prep").apply { isDaemon = true }
        }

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

    private fun applyPendingBodyIfReady() {
        if (!transitionFinished) return
        pendingBodyPayload?.let { payload ->
            pendingBodyPayload = null
            applyActorPayload(payload.first, payload.second)
        }
        pendingAwards?.let { awards ->
            pendingAwards = null
            deliverAwards(awards)
        }
    }

    /** Starts the Wikidata lookup by TMDB person id, in parallel with the TMDB request. */
    private fun startAwardsFetchEarly() {
        isAwardsLoadingState.value = true
        WikidataAwardsClient.fetchAwardsByTmdbPersonId(
            context = this,
            tmdbPersonId = personId,
            languageCode = LanguageManager.getTmdbLanguage(this)
        ) { raw ->
            if (isDestroyed || isFinishing) return@fetchAwardsByTmdbPersonId
            rawAwards = raw
            publishAwards()
        }
    }

    private fun publishAwards() {
        val raw = rawAwards ?: return
        val details = awardsDetails
        val tmdbLang = LanguageManager.getTmdbLanguage(this)

        if (raw.isEmpty()) {
            if (details == null) return // wait for TMDB to offer a fallback id
            if (!awardsFallbackTried) {
                awardsFallbackTried = true
                val wikidataId = details.externalIds?.wikidataId
                val imdbId = details.externalIds?.imdbId ?: details.imdbId
                if (!wikidataId.isNullOrBlank() || !imdbId.isNullOrBlank()) {
                    WikidataAwardsClient.fetchAwards(this, wikidataId, imdbId, tmdbLang) { fallback ->
                        if (isDestroyed || isFinishing) return@fetchAwards
                        rawAwards = fallback
                        publishAwards()
                    }
                    return
                }
            }
            deliverAwards(emptyList())
            return
        }

        if (details == null) {
            // Show the awards right away; titles get localized as soon as TMDB answers.
            deliverAwards(raw)
            return
        }

        prepExecutor.execute {
            val localized = PersonUtils.localizeAwardWorkTitles(
                awards = raw,
                cast = details.movieCredits?.cast,
                crew = details.movieCredits?.crew
            )
            mainHandler.post {
                if (isDestroyed || isFinishing) return@post
                deliverAwards(localized)
            }
        }
    }

    private fun deliverAwards(awards: List<PersonAward>) {
        finalAwards = awards
        if (!transitionFinished) {
            pendingAwards = awards
            return
        }
        awardsState.value = awards
        isAwardsLoadingState.value = false
        actorCache.get(cacheKey)?.let { actorCache.put(cacheKey, it.copy(awards = awards)) }
    }

    private fun applyActorPayload(details: PersonDetails, prepared: PreparedActorData) {
        personDetailsState.value = details
        preparedDataState.value = prepared
        isLoadingState.value = false
        val resolvedName = details.name?.takeIf { it.isNotBlank() } ?: initialName
        if (::stickyTitleTextView.isInitialized) {
            stickyTitleTextView.text = resolvedName
        }
        if (!details.profilePath.isNullOrBlank() && details.profilePath != loadedPortraitPath) {
            loadPortraitImage(details.profilePath, notifyTransitionReady = false)
        }
        if (!prepared.topBackdropPath.isNullOrBlank()) {
            loadBackdropImage("https://image.tmdb.org/t/p/w780${prepared.topBackdropPath}", crossFade = true)
        }
    }

    private fun ensurePortraitVisible() {
        if (::portraitImageView.isInitialized) {
            portraitImageView.visibility = View.VISIBLE
            portraitImageView.alpha = 1f
            portraitImageView.invalidate()
        }
    }

    private fun navigateBackWithTransition() {
        if (::nestedScrollView.isInitialized && nestedScrollView.scrollY > 0) {
            nestedScrollView.scrollTo(0, 0)
        }
        ensurePortraitVisible()
        supportFinishAfterTransition()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportPostponeEnterTransition()

        mainHandler.postDelayed({
            startPostponedTransitionSafely()
        }, 220)

        mainHandler.postDelayed({
            transitionFinished = true
            applyPendingBodyIfReady()
        }, 360)

        val enterTransition = DetailsTransition().apply {
            addListener(object : Transition.TransitionListener {
                override fun onTransitionStart(transition: Transition?) {}
                override fun onTransitionEnd(transition: Transition?) {
                    ensurePortraitVisible()
                    transitionFinished = true
                    applyPendingBodyIfReady()
                }
                override fun onTransitionCancel(transition: Transition?) {
                    ensurePortraitVisible()
                    transitionFinished = true
                    applyPendingBodyIfReady()
                }
                override fun onTransitionPause(transition: Transition?) {}
                override fun onTransitionResume(transition: Transition?) {}
            })
        }
        window.sharedElementEnterTransition = enterTransition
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
                    view.invalidate()
                }
                ensurePortraitVisible()
                transitionFinished = true
                applyPendingBodyIfReady()
            }
        })

        setExitSharedElementCallback(object : SharedElementCallback() {
            override fun onMapSharedElements(
                names: MutableList<String>?,
                sharedElements: MutableMap<String, View>?
            ) {
                sharedElements?.values?.forEach { view ->
                    view.visibility = View.VISIBLE
                    view.alpha = 1f
                    view.invalidate()
                    (view.parent as? View)?.invalidate()
                }
            }

            override fun onSharedElementEnd(
                sharedElementNames: MutableList<String>?,
                sharedElements: MutableList<View>?,
                sharedElementSnapshots: MutableList<View>?
            ) {
                sharedElements?.forEach { view ->
                    view.visibility = View.VISIBLE
                    view.alpha = 1f
                    view.invalidate()
                    (view.parent as? View)?.invalidate()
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
        val tmdbLang = LanguageManager.getTmdbLanguage(this)
        cacheKey = "$personId|$tmdbLang"

        val density = resources.displayMetrics.density
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val bgColor = if (isDark) AndroidColor.parseColor("#0F0E13") else AndroidColor.parseColor("#F5F6FA")
        val textPrimaryColor = if (isDark) AndroidColor.parseColor("#E6E1E5") else AndroidColor.parseColor("#111215")
        val portraitPlaceholderBg = if (isDark) AndroidColor.parseColor("#242230") else AndroidColor.parseColor("#ECEEF4")
        val crimsonStroke = if (isDark) AndroidColor.argb(140, 229, 9, 20) else AndroidColor.argb(140, 211, 47, 47)

        val rootFrameLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(bgColor)
        }

        val stickyThresholdPx = (180 * density).toInt()
        nestedScrollView = NestedScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bgColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnScrollChangeListener { _, _, scrollY, _, _ ->
                val shouldShow = scrollY > stickyThresholdPx
                if (shouldShow != isStickyBarVisible) {
                    isStickyBarVisible = shouldShow
                    stickyTitleBar.animate().alpha(if (shouldShow) 1f else 0f).setDuration(160).start()
                }
            }
        }

        val mainContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        // 1. Native Backdrop Header
        val headerFrameLayout = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (260 * density).toInt()
            )
        }

        backdropImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val bgR = AndroidColor.red(bgColor)
        val bgG = AndroidColor.green(bgColor)
        val bgB = AndroidColor.blue(bgColor)
        val gradientView = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    AndroidColor.argb(115, 0, 0, 0),
                    AndroidColor.argb(140, bgR, bgG, bgB),
                    AndroidColor.argb(235, bgR, bgG, bgB),
                    AndroidColor.argb(255, bgR, bgG, bgB)
                )
            )
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        headerFrameLayout.addView(backdropImageView)
        headerFrameLayout.addView(gradientView)

        // 2. Native Overlapping Portrait + Compose Hero Info Row
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.BOTTOM
            isBaselineAligned = false
            val marginH = (16 * density).toInt()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                leftMargin = marginH
                rightMargin = marginH
                topMargin = (-128 * density).toInt()
            }
        }

        val portraitW = (126 * density).toInt()
        val portraitH = (178 * density).toInt()
        val portraitRadius = 16f * density
        val portraitOutlineProvider = RoundedOutlineProvider(portraitRadius)

        val portraitContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(portraitW, portraitH)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = portraitRadius
                setColor(portraitPlaceholderBg)
                setStroke((1.5f * density).toInt(), crimsonStroke)
            }
            foreground = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = portraitRadius
                setColor(AndroidColor.TRANSPARENT)
                setStroke((1.5f * density).toInt(), crimsonStroke)
            }
            elevation = 10f * density
            setOnClickListener {
                val gallery = preparedDataState.value?.galleryPaths
                    ?: buildGalleryPaths(personDetailsState.value, initialProfilePath)
                if (gallery.isNotEmpty()) {
                    val primaryPath = personDetailsState.value?.profilePath ?: initialProfilePath
                    val idx = if (!primaryPath.isNullOrBlank()) {
                        gallery.indexOf(primaryPath).coerceAtLeast(0)
                    } else 0
                    lightboxInitialIndexState.value = idx
                }
            }
        }

        portraitImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            this.transitionName = targetTransitionName
            clipToOutline = true
            outlineProvider = portraitOutlineProvider
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        portraitContainer.addView(portraitImageView)

        val heroInfoComposeView = ComposeView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                leftMargin = (14 * density).toInt()
                bottomMargin = (4 * density).toInt()
            }
            setContent {
                CinematicTheme {
                    ActorHeroInfo(
                        displayName = personDetailsState.value?.name?.takeIf { it.isNotBlank() } ?: initialName,
                        initialCharacter = initialCharacter,
                        personDetails = personDetailsState.value,
                        roles = preparedDataState.value?.roles.orEmpty()
                    )
                }
            }
        }

        heroRow.addView(portraitContainer)
        heroRow.addView(heroInfoComposeView)

        // 3. Compose Body Content (inside NestedScrollView)
        val bodyComposeView = ComposeView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setContent {
                CinematicTheme {
                    ActorDetailBody(
                        initialName = initialName,
                        personDetails = personDetailsState.value,
                        preparedData = preparedDataState.value,
                        awardsProvider = { awardsState.value },
                        isAwardsLoadingProvider = { isAwardsLoadingState.value },
                        isLoading = isLoadingState.value,
                        errorMessage = errorMessageState.value,
                        isBioFallbackEnglish = isBioFallbackEnglishState.value,
                        lightboxInitialIndex = lightboxInitialIndexState.value,
                        onOpenLightbox = { idx -> lightboxInitialIndexState.value = idx },
                        onDismissLightbox = { lightboxInitialIndexState.value = null },
                        onRetryClick = { loadPersonData(forceRefresh = true) },
                        onMovieClick = { movie, sharedView, transitionName ->
                            openMovieDetail(movie, sharedView, transitionName)
                        }
                    )
                }
            }
        }

        mainContainer.addView(headerFrameLayout)
        mainContainer.addView(heroRow)
        mainContainer.addView(bodyComposeView)
        nestedScrollView.addView(mainContainer)

        // 4. Lightweight Native Sticky Top Bar + Floating Glassmorphic Back Button
        stickyTitleBar = FrameLayout(this).apply {
            setBackgroundColor(AndroidColor.argb(240, bgR, bgG, bgB))
            alpha = 0f
            elevation = 8f * density
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        stickyTitleTextView = TextView(this).apply {
            text = initialName
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(textPrimaryColor)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL
            ).apply {
                leftMargin = (70 * density).toInt()
                rightMargin = (16 * density).toInt()
                topMargin = (18 * density).toInt()
                bottomMargin = (18 * density).toInt()
            }
        }
        stickyTitleBar.addView(stickyTitleTextView)

        val backBtnSize = (42 * density).toInt()
        val backBtnPadding = (10 * density).toInt()
        val backButton = ImageButton(this).apply {
            setImageResource(R.drawable.ic_arrow_back)
            setColorFilter(AndroidColor.WHITE)
            contentDescription = getString(R.string.back_arrow_desc)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(AndroidColor.argb(140, 15, 14, 19))
                setStroke((1f * density).toInt(), AndroidColor.argb(62, 255, 255, 255))
            }
            setPadding(backBtnPadding, backBtnPadding, backBtnPadding, backBtnPadding)
            elevation = 12f * density
            setOnClickListener { navigateBackWithTransition() }
            layoutParams = FrameLayout.LayoutParams(backBtnSize, backBtnSize, Gravity.TOP or Gravity.START).apply {
                leftMargin = (16 * density).toInt()
                topMargin = (10 * density).toInt()
            }
        }

        ViewCompat.setOnApplyWindowInsetsListener(rootFrameLayout) { _, windowInsets ->
            val topInset = windowInsets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            stickyTitleBar.setPadding(0, topInset, 0, 0)
            val lp = backButton.layoutParams as FrameLayout.LayoutParams
            lp.topMargin = topInset + (10 * density).toInt()
            backButton.layoutParams = lp
            windowInsets
        }

        rootFrameLayout.addView(nestedScrollView)
        rootFrameLayout.addView(stickyTitleBar)
        rootFrameLayout.addView(backButton)

        setContentView(rootFrameLayout)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                navigateBackWithTransition()
            }
        })

        // Load portrait immediately for the shared-element enter transition
        loadPortraitImage(initialProfilePath, notifyTransitionReady = true)
        if (!initialProfilePath.isNullOrBlank()) {
            loadBackdropImage("https://image.tmdb.org/t/p/w780$initialProfilePath", crossFade = false)
        }

        if (personId > 0) {
            if (actorCache.get(cacheKey)?.awards == null) {
                startAwardsFetchEarly()
            }
            loadPersonData(forceRefresh = false)
        } else {
            isLoadingState.value = false
            errorMessageState.value = getString(R.string.actor_error_loading)
        }
    }

    private fun loadPortraitImage(profilePath: String?, notifyTransitionReady: Boolean) {
        if (!::portraitImageView.isInitialized) return
        if (!profilePath.isNullOrBlank()) {
            if (loadedPortraitPath == profilePath && portraitImageView.drawable != null) {
                if (notifyTransitionReady) startPostponedTransitionSafely()
                return
            }
            loadedPortraitPath = profilePath
            val portraitUrl = "https://image.tmdb.org/t/p/w500$profilePath"
            val thumbUrl = "https://image.tmdb.org/t/p/w342$profilePath"
            val requestManager = Glide.with(this)
            requestManager
                .load(portraitUrl)
                .thumbnail(requestManager.load(thumbUrl))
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
                        ensurePortraitVisible()
                        if (notifyTransitionReady) startPostponedTransitionSafely()
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        ensurePortraitVisible()
                        if (notifyTransitionReady) startPostponedTransitionSafely()
                        return false
                    }
                })
                .into(portraitImageView)
        } else {
            loadedPortraitPath = null
            portraitImageView.setImageResource(R.drawable.ic_default_profile)
            ensurePortraitVisible()
            if (notifyTransitionReady) startPostponedTransitionSafely()
        }
    }

    private fun loadBackdropImage(url: String?, crossFade: Boolean) {
        if (!::backdropImageView.isInitialized || url.isNullOrBlank() || loadedBackdropUrl == url) return
        loadedBackdropUrl = url
        val request = Glide.with(this)
            .load(url)
            .format(DecodeFormat.PREFER_RGB_565)
            .diskCacheStrategy(DiskCacheStrategy.ALL)
        if (crossFade) {
            request.transition(DrawableTransitionOptions.withCrossFade(250))
        }
        request.into(backdropImageView)
    }

    private fun loadPersonData(forceRefresh: Boolean) {
        if (forceRefresh) {
            rawAwards = null
            awardsFallbackTried = false
            pendingAwards = null
            finalAwards = null
            if (personId > 0) {
                startAwardsFetchEarly()
            }
        } else {
            val cached = actorCache.get(cacheKey)
            if (cached != null) {
                transitionFinished = true
                awardsDetails = cached.details
                applyActorPayload(cached.details, cached.prepared)
                if (cached.awards != null) {
                    awardsState.value = cached.awards
                    isAwardsLoadingState.value = false
                } else {
                    publishAwards()
                }
                return
            }
        }

        isLoadingState.value = true
        errorMessageState.value = null
        isBioFallbackEnglishState.value = false

        val cachedKey = ApiKeyManager.getInstance().apiKey
        if (!cachedKey.isNullOrBlank()) {
            fetchPersonDetails(cachedKey)
        } else {
            ApiKeyManager.getInstance().fetchApiKey { fetchedKey, error ->
                if (isDestroyed || isFinishing) return@fetchApiKey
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
                if (isDestroyed || isFinishing) return
                if (response.isSuccessful && response.body() != null) {
                    val details = response.body()!!
                    val fallbackProfile = initialProfilePath

                    prepExecutor.execute {
                        val prepared = prepareActorData(details, fallbackProfile)
                        actorCache.put(cacheKey, CachedActorData(details = details, prepared = prepared, awards = finalAwards))

                        mainHandler.post {
                            if (isDestroyed || isFinishing) return@post
                            if (transitionFinished) {
                                applyActorPayload(details, prepared)
                            } else {
                                pendingBodyPayload = details to prepared
                            }
                            awardsDetails = details
                            publishAwards()
                            if (tmdbLang.startsWith("es", ignoreCase = true) && details.biography.isNullOrBlank()) {
                                fetchEnglishBiographyFallback(tmdbService, apiKey, details, prepared)
                            }
                        }
                    }
                } else {
                    isLoadingState.value = false
                    errorMessageState.value = getString(R.string.actor_error_loading)
                }
            }

            override fun onFailure(call: Call<PersonDetails>, t: Throwable) {
                if (isDestroyed || isFinishing) return
                isLoadingState.value = false
                errorMessageState.value = t.localizedMessage ?: getString(R.string.actor_error_loading)
            }
        })
    }

    private fun prepareActorData(details: PersonDetails, fallbackProfile: String?): PreparedActorData {
        val cast = details.movieCredits?.cast
        val crew = details.movieCredits?.crew
        val roles = PersonUtils.extractCareerRoles(
            knownForDepartment = details.knownForDepartment,
            cast = cast,
            crew = crew,
            maxRoles = 3
        )
        val stats = PersonUtils.computeCareerStats(cast, crew)
        val knownForMovies = PersonUtils.extractKnownForMovies(cast, limit = 10)
        val galleryPaths = buildGalleryPaths(details, fallbackProfile)
        val defaultCast = PersonUtils.deduplicateAndSortCast(cast, FilmographySort.YEAR_DESC)
        val defaultDir = PersonUtils.extractDirectedCredits(crew, FilmographySort.YEAR_DESC)
        val defaultCrew = PersonUtils.deduplicateAndSortCrew(crew, FilmographySort.YEAR_DESC)
        val topBackdrop = knownForMovies.firstOrNull { !it.backdropPath.isNullOrBlank() }?.backdropPath

        return PreparedActorData(
            roles = roles,
            stats = stats,
            knownForMovies = knownForMovies,
            galleryPaths = galleryPaths,
            defaultSortedCast = defaultCast,
            defaultSortedDirecting = defaultDir,
            defaultSortedCrew = defaultCrew,
            topBackdropPath = topBackdrop
        )
    }

    private fun fetchEnglishBiographyFallback(
        tmdbService: TMDBService,
        apiKey: String,
        currentDetails: PersonDetails,
        prepared: PreparedActorData
    ) {
        tmdbService.getPersonDetails(
            personId = personId,
            apiKey = apiKey,
            language = "en-US",
            appendToResponse = null
        ).enqueue(object : Callback<PersonDetails> {
            override fun onResponse(call: Call<PersonDetails>, response: Response<PersonDetails>) {
                if (isDestroyed || isFinishing) return
                val enBio = response.body()?.biography?.takeIf { it.isNotBlank() } ?: return
                if (currentDetails.biography.isNullOrBlank()) {
                    val updatedDetails = currentDetails.copy(biography = enBio)
                    personDetailsState.value = updatedDetails
                    isBioFallbackEnglishState.value = true
                    val existing = actorCache.get(cacheKey)
                    actorCache.put(
                        cacheKey,
                        CachedActorData(
                            details = updatedDetails,
                            prepared = existing?.prepared ?: prepared,
                            awards = existing?.awards
                        )
                    )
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
}

private val GoldAccent = Color(0xFFF5C518)
private val GoldAccentLightTheme = Color(0xFF9C6F00)
private const val INITIAL_FILMOGRAPHY_LIMIT = 10
private const val FILMOGRAPHY_PAGE_STEP = 20
private const val INITIAL_AWARDS_LIMIT = 3

private enum class FilmographyTab {
    CAST,
    DIRECTING,
    CREW
}

private fun buildGalleryPaths(details: PersonDetails?, initialProfilePath: String?): List<String> {
    val primary = details?.profilePath ?: initialProfilePath
    val paths = details?.images?.profiles
        .orEmpty()
        .mapNotNull { it.filePath?.takeIf(String::isNotBlank) }
        .distinct()
    return if (paths.isEmpty() && !primary.isNullOrBlank()) listOf(primary) else paths
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActorHeroInfo(
    displayName: String,
    initialCharacter: String?,
    personDetails: PersonDetails?,
    roles: List<CareerRole>
) {
    val context = LocalContext.current
    val langCode = LanguageManager.getLanguage(context)
    val displayLocale = remember(langCode) {
        if (langCode == "es") Locale.forLanguageTag("es-ES") else Locale.US
    }
    val isFemale = personDetails?.gender == 1

    Column(modifier = Modifier.fillMaxWidth()) {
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

        if (roles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                roles.forEach { role ->
                    val roleLabel = localizedCareerRole(role, isFemale, personDetails?.knownForDepartment)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                                RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = roleLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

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

@Composable
private fun ActorDetailBody(
    initialName: String,
    personDetails: PersonDetails?,
    preparedData: PreparedActorData?,
    awardsProvider: () -> List<PersonAward>,
    isAwardsLoadingProvider: () -> Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    isBioFallbackEnglish: Boolean,
    lightboxInitialIndex: Int?,
    onOpenLightbox: (Int) -> Unit,
    onDismissLightbox: () -> Unit,
    onRetryClick: () -> Unit,
    onMovieClick: (Movie, View?, String) -> Unit
) {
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

    val displayName = personDetails?.name?.takeIf { it.isNotBlank() } ?: initialName
    val isFemale = personDetails?.gender == 1
    val knownForMovies = preparedData?.knownForMovies.orEmpty()
    val galleryPaths = preparedData?.galleryPaths.orEmpty()

    var selectedTab by rememberSaveable { mutableStateOf(FilmographyTab.CAST) }
    var selectedSort by rememberSaveable { mutableStateOf(FilmographySort.YEAR_DESC) }
    var filmographySearchQuery by rememberSaveable { mutableStateOf("") }
    var visibleLimit by rememberSaveable { mutableIntStateOf(INITIAL_FILMOGRAPHY_LIMIT) }
    var bioExpanded by rememberSaveable { mutableStateOf(false) }
    var awardsExpanded by rememberSaveable { mutableStateOf(false) }

    val castCredits = personDetails?.movieCredits?.cast
    val crewCredits = personDetails?.movieCredits?.crew

    val sortedCast = remember(preparedData, castCredits, selectedSort) {
        if (selectedSort == FilmographySort.YEAR_DESC && preparedData != null) {
            preparedData.defaultSortedCast
        } else {
            PersonUtils.deduplicateAndSortCast(castCredits, selectedSort)
        }
    }
    val sortedDirecting = remember(preparedData, crewCredits, selectedSort) {
        if (selectedSort == FilmographySort.YEAR_DESC && preparedData != null) {
            preparedData.defaultSortedDirecting
        } else {
            PersonUtils.extractDirectedCredits(crewCredits, selectedSort)
        }
    }
    val sortedCrew = remember(preparedData, crewCredits, selectedSort) {
        if (selectedSort == FilmographySort.YEAR_DESC && preparedData != null) {
            preparedData.defaultSortedCrew
        } else {
            PersonUtils.deduplicateAndSortCrew(crewCredits, selectedSort)
        }
    }

    val filteredCast = remember(sortedCast, filmographySearchQuery) {
        PersonUtils.filterCastCredits(sortedCast, filmographySearchQuery)
    }
    val filteredDirecting = remember(sortedDirecting, filmographySearchQuery) {
        PersonUtils.filterCrewCredits(sortedDirecting, filmographySearchQuery)
    }
    val filteredCrew = remember(sortedCrew, filmographySearchQuery) {
        PersonUtils.filterCrewCredits(sortedCrew, filmographySearchQuery)
    }

    val hasDirectingTab = sortedDirecting.isNotEmpty()
    val effectiveTab = if (selectedTab == FilmographyTab.DIRECTING && !hasDirectingTab) {
        FilmographyTab.CAST
    } else {
        selectedTab
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 32.dp)
    ) {
        if (errorMessage != null && personDetails == null) {
            ErrorStateCard(
                message = errorMessage,
                onRetryClick = onRetryClick,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
            )
        }

        // 1. Differentiated Career Stats Strip (scoped read of awards count)
        Spacer(modifier = Modifier.height(16.dp))
        CareerStatsSection(
            stats = preparedData?.stats,
            isLoading = isLoading && preparedData == null,
            isFemale = isFemale,
            awardsCountProvider = { awardsProvider().size },
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            goldTextColor = goldTextColor,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // 2. Biography Card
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

        // 3. Awards & Honors Section (below Biography for zero layout shift above the fold)
        AwardsSection(
            awardsProvider = awardsProvider,
            isAwardsLoadingProvider = isAwardsLoadingProvider,
            expanded = awardsExpanded,
            onToggleExpand = { awardsExpanded = !awardsExpanded },
            isDark = isDark,
            goldTextColor = goldTextColor,
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        // 4. Known For Carousel
        if (knownForMovies.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            ActorSectionHeader(
                title = stringResource(R.string.actor_known_for_title),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            val density = LocalDensity.current
            val knownForRadius = with(density) { 12.dp.toPx() }
            val knownForOutline = remember(knownForRadius) { RoundedOutlineProvider(knownForRadius) }
            val knownForW = with(density) { 122.dp.roundToPx() }
            val knownForH = with(density) { 183.dp.roundToPx() }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(knownForMovies, key = { "known_${it.id}" }) { credit ->
                    KnownForMovieCard(
                        credit = credit,
                        outlineProvider = knownForOutline,
                        targetWidthPx = knownForW,
                        targetHeightPx = knownForH,
                        onClick = { sharedView, tName ->
                            onMovieClick(credit.toMovie(), sharedView, tName)
                        }
                    )
                }
            }
        }

        // 5. Photo Gallery Strip
        if (galleryPaths.size > 1) {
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
                            .clickable { onOpenLightbox(index) }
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

        // 6. Full Filmography Section (Incremental pagination for smooth frames)
        if (personDetails != null) {
            val density = LocalDensity.current
            val rowPosterRadius = with(density) { 8.dp.toPx() }
            val rowPosterOutline = remember(rowPosterRadius) { RoundedOutlineProvider(rowPosterRadius) }
            val rowPosterW = with(density) { 46.dp.roundToPx() }
            val rowPosterH = with(density) { 68.dp.roundToPx() }

            Spacer(modifier = Modifier.height(26.dp))
            ActorSectionHeader(
                title = stringResource(R.string.actor_full_filmography_title),
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            FilmographyControls(
                searchQuery = filmographySearchQuery,
                selectedTab = effectiveTab,
                castCount = filteredCast.size,
                directingCount = filteredDirecting.size,
                crewCount = filteredCrew.size,
                showDirectingTab = hasDirectingTab,
                selectedSort = selectedSort,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                onSearchQueryChange = { query ->
                    filmographySearchQuery = query
                    visibleLimit = INITIAL_FILMOGRAPHY_LIMIT
                },
                onSelectTab = {
                    selectedTab = it
                    visibleLimit = INITIAL_FILMOGRAPHY_LIMIT
                },
                onSelectSort = { selectedSort = it },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            val isSearching = filmographySearchQuery.isNotBlank()
            val totalCount = when (effectiveTab) {
                FilmographyTab.CAST -> filteredCast.size
                FilmographyTab.DIRECTING -> filteredDirecting.size
                FilmographyTab.CREW -> filteredCrew.size
            }

            if (totalCount == 0) {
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
            } else {
                val effectiveLimit = if (isSearching) totalCount else visibleLimit
                when (effectiveTab) {
                    FilmographyTab.CAST -> {
                        filteredCast.take(effectiveLimit).forEach { credit ->
                            FilmographyRowCard(
                                title = credit.title ?: credit.originalTitle.orEmpty(),
                                releaseDate = credit.releaseDate,
                                subtitle = credit.character ?: stringResource(R.string.actor_role_unknown),
                                posterPath = credit.posterPath,
                                transitionName = "actorFilmographyPoster_cast_${credit.id}",
                                outlineProvider = rowPosterOutline,
                                targetWidthPx = rowPosterW,
                                targetHeightPx = rowPosterH,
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
                    FilmographyTab.DIRECTING -> {
                        filteredDirecting.take(effectiveLimit).forEach { credit ->
                            FilmographyRowCard(
                                title = credit.title ?: credit.originalTitle.orEmpty(),
                                releaseDate = credit.releaseDate,
                                subtitle = credit.job ?: stringResource(R.string.actor_dept_directing),
                                posterPath = credit.posterPath,
                                transitionName = "actorFilmographyPoster_dir_${credit.id}",
                                outlineProvider = rowPosterOutline,
                                targetWidthPx = rowPosterW,
                                targetHeightPx = rowPosterH,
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
                    FilmographyTab.CREW -> {
                        filteredCrew.take(effectiveLimit).forEach { credit ->
                            FilmographyRowCard(
                                title = credit.title ?: credit.originalTitle.orEmpty(),
                                releaseDate = credit.releaseDate,
                                subtitle = credit.job ?: credit.department.orEmpty(),
                                posterPath = credit.posterPath,
                                transitionName = "actorFilmographyPoster_crew_${credit.id}",
                                outlineProvider = rowPosterOutline,
                                targetWidthPx = rowPosterW,
                                targetHeightPx = rowPosterH,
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
                }
            }

            if (!isSearching && totalCount > INITIAL_FILMOGRAPHY_LIMIT) {
                val hasMore = visibleLimit < totalCount
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        visibleLimit = if (hasMore) {
                            (visibleLimit + FILMOGRAPHY_PAGE_STEP).coerceAtMost(totalCount)
                        } else {
                            INITIAL_FILMOGRAPHY_LIMIT
                        }
                    },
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
                        text = if (hasMore) {
                            stringResource(R.string.actor_show_more, visibleLimit, totalCount)
                        } else {
                            stringResource(R.string.actor_show_less)
                        },
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }

    if (lightboxInitialIndex != null && galleryPaths.isNotEmpty()) {
        PhotoGalleryLightboxDialog(
            photos = galleryPaths,
            initialIndex = lightboxInitialIndex,
            personName = displayName,
            onDismiss = onDismissLightbox
        )
    }
}

@Composable
private fun CareerStatsSection(
    stats: PersonCareerStats?,
    isLoading: Boolean,
    isFemale: Boolean,
    awardsCountProvider: () -> Int,
    cardContainerColor: Color,
    cardBorderColor: Color,
    goldTextColor: Color,
    modifier: Modifier = Modifier
) {
    if (isLoading || stats == null) {
        StatsSkeletonRow(modifier = modifier)
    } else {
        CareerStatsRow(
            stats = stats,
            isFemale = isFemale,
            awardsCount = awardsCountProvider(),
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            goldTextColor = goldTextColor,
            modifier = modifier
        )
    }
}

@Composable
private fun AwardsSection(
    awardsProvider: () -> List<PersonAward>,
    isAwardsLoadingProvider: () -> Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    isDark: Boolean,
    goldTextColor: Color,
    cardContainerColor: Color,
    cardBorderColor: Color,
    modifier: Modifier = Modifier
) {
    val awards = awardsProvider()
    val isLoading = isAwardsLoadingProvider()
    if (isLoading && awards.isEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        AwardsSkeletonCard(modifier = modifier)
    } else if (awards.isNotEmpty()) {
        Spacer(modifier = Modifier.height(18.dp))
        AwardsCard(
            awards = awards,
            expanded = expanded,
            onToggleExpand = onToggleExpand,
            isDark = isDark,
            goldTextColor = goldTextColor,
            cardContainerColor = cardContainerColor,
            cardBorderColor = cardBorderColor,
            modifier = modifier
        )
    }
}

private data class StatCardData(
    val value: String,
    val label: String,
    val showGoldStar: Boolean = false
)

@Composable
private fun CareerStatsRow(
    stats: PersonCareerStats,
    isFemale: Boolean,
    awardsCount: Int,
    cardContainerColor: Color,
    cardBorderColor: Color,
    goldTextColor: Color,
    modifier: Modifier = Modifier
) {
    val spanText = PersonUtils.formatCareerSpan(stats.firstYear, stats.lastYear)
    val avgText = stats.averageRating?.let { String.format(Locale.US, "%.1f", it) } ?: "—"

    val items = mutableListOf<StatCardData>()
    if (stats.actedMoviesCount > 0) {
        items.add(
            StatCardData(
                value = stats.actedMoviesCount.toString(),
                label = stringResource(if (isFemale) R.string.actor_stat_acted_f else R.string.actor_stat_acted)
            )
        )
    }
    if (stats.directedMoviesCount > 0) {
        items.add(
            StatCardData(
                value = stats.directedMoviesCount.toString(),
                label = stringResource(R.string.actor_stat_directed)
            )
        )
    } else if (stats.crewMoviesCount > 0) {
        items.add(
            StatCardData(
                value = stats.crewMoviesCount.toString(),
                label = stringResource(R.string.actor_stat_crew)
            )
        )
    }

    items.add(
        StatCardData(
            value = avgText,
            label = stringResource(R.string.actor_stat_avg_rating),
            showGoldStar = stats.averageRating != null
        )
    )
    items.add(
        StatCardData(
            value = spanText,
            label = stringResource(R.string.actor_stat_career)
        )
    )

    if (items.size < 4 && awardsCount > 0) {
        items.add(
            StatCardData(
                value = awardsCount.toString(),
                label = stringResource(R.string.actor_stat_awards),
                showGoldStar = true
            )
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items.take(4).forEach { card ->
            StatGlassCard(
                value = card.value,
                label = card.label,
                cardContainerColor = cardContainerColor,
                cardBorderColor = cardBorderColor,
                showGoldStar = card.showGoldStar,
                goldTextColor = goldTextColor,
                modifier = Modifier.weight(1f)
            )
        }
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
                    fontSize = 14.sp,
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
private fun AwardsCard(
    awards: List<PersonAward>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    isDark: Boolean,
    goldTextColor: Color,
    cardContainerColor: Color,
    cardBorderColor: Color,
    modifier: Modifier = Modifier
) {
    val oscarsCount = remember(awards) { awards.count { it.isOscar } }
    val displayedAwards = if (expanded) awards else awards.take(INITIAL_AWARDS_LIMIT)
    val canExpand = awards.size > INITIAL_AWARDS_LIMIT

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(
            width = 1.dp,
            color = if (oscarsCount > 0) GoldAccent.copy(alpha = 0.35f) else cardBorderColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (oscarsCount > 0) GoldAccent else MaterialTheme.colorScheme.primary)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.actor_awards_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (oscarsCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(GoldAccent.copy(alpha = if (isDark) 0.18f else 0.22f))
                            .border(1.dp, GoldAccent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star_filled),
                            contentDescription = null,
                            tint = goldTextColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (oscarsCount == 1) {
                                stringResource(R.string.actor_awards_oscar_singular)
                            } else {
                                stringResource(R.string.actor_awards_oscar_plural, oscarsCount)
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = goldTextColor
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .border(1.dp, cardBorderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (awards.size == 1) {
                            stringResource(R.string.actor_awards_total_singular)
                        } else {
                            stringResource(R.string.actor_awards_total_plural, awards.size)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayedAwards.forEach { award ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (award.isOscar) {
                                    GoldAccent.copy(alpha = if (isDark) 0.10f else 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.35f else 0.55f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (award.isOscar) GoldAccent.copy(alpha = 0.4f) else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_star_filled),
                            contentDescription = null,
                            tint = when {
                                award.isOscar -> goldTextColor
                                award.isMajorAward -> goldTextColor.copy(alpha = 0.75f)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            },
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = award.title,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = if (award.isOscar || award.isMajorAward) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!award.workTitle.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = award.workTitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (award.isCareerAward) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.actor_award_career_note),
                                    fontSize = 11.sp,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (award.year != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = award.year.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (award.isOscar) goldTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.5f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (canExpand) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleExpand)
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Text(
                        text = if (expanded) {
                            stringResource(R.string.actor_awards_show_less)
                        } else {
                            stringResource(R.string.actor_awards_show_all, awards.size)
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (oscarsCount > 0) goldTextColor else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = if (oscarsCount > 0) goldTextColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AwardsSkeletonCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ShimmerBrush())
    )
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
    outlineProvider: ViewOutlineProvider,
    targetWidthPx: Int,
    targetHeightPx: Int,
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
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        this.transitionName = transitionName
                        isClickable = false
                        isFocusable = false
                        clipToOutline = true
                        this.outlineProvider = outlineProvider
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
                                .format(DecodeFormat.PREFER_RGB_565)
                                .override(targetWidthPx, targetHeightPx)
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
    selectedTab: FilmographyTab,
    castCount: Int,
    directingCount: Int,
    crewCount: Int,
    showDirectingTab: Boolean,
    selectedSort: FilmographySort,
    cardContainerColor: Color,
    cardBorderColor: Color,
    onSearchQueryChange: (String) -> Unit,
    onSelectTab: (FilmographyTab) -> Unit,
    onSelectSort: (FilmographySort) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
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

        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .clip(RoundedCornerShape(50))
                .background(cardContainerColor)
                .border(1.dp, cardBorderColor, RoundedCornerShape(50))
                .padding(3.dp)
        ) {
            SegmentTabButton(
                label = stringResource(R.string.actor_tab_cast, castCount),
                selected = selectedTab == FilmographyTab.CAST,
                onClick = { onSelectTab(FilmographyTab.CAST) }
            )
            if (showDirectingTab) {
                SegmentTabButton(
                    label = stringResource(R.string.actor_tab_directing, directingCount),
                    selected = selectedTab == FilmographyTab.DIRECTING,
                    onClick = { onSelectTab(FilmographyTab.DIRECTING) }
                )
            }
            SegmentTabButton(
                label = stringResource(R.string.actor_tab_crew, crewCount),
                selected = selectedTab == FilmographyTab.CREW,
                onClick = { onSelectTab(FilmographyTab.CREW) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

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
            .padding(horizontal = 14.dp, vertical = 7.dp),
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
    outlineProvider: ViewOutlineProvider,
    targetWidthPx: Int,
    targetHeightPx: Int,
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
                    ImageView(ctx).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        this.transitionName = transitionName
                        isClickable = false
                        isFocusable = false
                        clipToOutline = true
                        this.outlineProvider = outlineProvider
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
                                .format(DecodeFormat.PREFER_RGB_565)
                                .override(targetWidthPx, targetHeightPx)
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
private fun localizedCareerRole(
    role: CareerRole,
    isFemale: Boolean,
    rawDepartment: String?
): String {
    return when (role) {
        CareerRole.ACTING -> stringResource(if (isFemale) R.string.actor_role_actress else R.string.actor_role_actor)
        CareerRole.DIRECTING -> stringResource(if (isFemale) R.string.actor_role_director_f else R.string.actor_role_director_m)
        CareerRole.WRITING -> stringResource(R.string.actor_role_writer)
        CareerRole.PRODUCING -> stringResource(if (isFemale) R.string.actor_role_producer_f else R.string.actor_role_producer_m)
        CareerRole.CINEMATOGRAPHY -> stringResource(R.string.actor_dept_camera)
        CareerRole.COMPOSING -> stringResource(R.string.actor_dept_sound)
        CareerRole.EDITING -> stringResource(R.string.actor_dept_editing)
        CareerRole.OTHER -> rawDepartment?.trim()?.takeIf(String::isNotEmpty) ?: stringResource(R.string.actor_dept_acting)
    }
}
