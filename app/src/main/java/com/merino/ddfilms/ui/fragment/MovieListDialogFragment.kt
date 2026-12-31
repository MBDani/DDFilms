package com.merino.ddfilms.ui.fragment

import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import coil.compose.AsyncImage
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.merino.ddfilms.R
import com.merino.ddfilms.api.FirebaseManager
import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.model.MovieLists
import com.merino.ddfilms.ui.components.DateEditMode
import com.merino.ddfilms.ui.components.EditAddedDateBottomSheet
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.ui.viewModel.MovieListViewModel
import com.merino.ddfilms.utils.LanguageManager
import com.merino.ddfilms.utils.MovieDateUtils
import com.merino.ddfilms.utils.StringUtils.MOVIE_LIST
import com.merino.ddfilms.utils.Utils.showMessage

class MovieListDialogFragment() : BottomSheetDialogFragment() {

    private lateinit var viewModel: MovieListViewModel

    private val movieListsState = mutableStateOf<List<MovieLists>>(emptyList())
    private val isLoadingState = mutableStateOf(true)
    private val isAddingToListState = mutableStateOf(false)
    private val addingListIdState = mutableStateOf<String?>(null)
    private val showCreateListDialogState = mutableStateOf(false)
    private val selectedAddedDateState = mutableStateOf(MovieDateUtils.todayFormatted())
    private val showDateSheetState = mutableStateOf(false)

    constructor(movie: Movie) : this() {
        arguments = Bundle().apply {
            putParcelable(ARG_MOVIE, movie)
        }
    }

    private fun getMovieArg(): Movie? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arguments?.getParcelable(ARG_MOVIE, Movie::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getParcelable(ARG_MOVIE)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        viewModel = ViewModelProvider(this)[MovieListViewModel::class.java]

        viewModel.movieLists.observe(viewLifecycleOwner) { movieLists ->
            movieListsState.value = movieLists ?: emptyList()
        }

        val movie = getMovieArg()
        loadMovieLists()

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CinematicTheme {
                    AddToListBottomSheetContent(
                        movie = movie,
                        movieLists = movieListsState.value,
                        selectedAddedDate = selectedAddedDateState.value,
                        isLoading = isLoadingState.value,
                        isAddingToList = isAddingToListState.value,
                        addingListId = addingListIdState.value,
                        onCloseClick = { dismiss() },
                        onChangeDateClick = { showDateSheetState.value = true },
                        onCreateListClick = { showCreateListDialogState.value = true },
                        onListClick = { selectedList -> addMovieToSelectedList(selectedList) }
                    )

                    if (showDateSheetState.value) {
                        EditAddedDateBottomSheet(
                            mode = DateEditMode.PreselectForAdd(selectedAddedDateState.value),
                            existingDates = emptyList(),
                            onDismiss = { showDateSheetState.value = false },
                            onConfirmDate = { newDate ->
                                selectedAddedDateState.value = newDate
                                showDateSheetState.value = false
                            }
                        )
                    }

                    if (showCreateListDialogState.value) {
                        CreateListComposeDialog(
                            onDismiss = { showCreateListDialogState.value = false },
                            onCreate = { listName ->
                                showCreateListDialogState.value = false
                                createNewList(listName)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val bottomSheetDialog = dialog as? BottomSheetDialog ?: return
        val bottomSheet = bottomSheetDialog.findViewById<View>(
            com.google.android.material.R.id.design_bottom_sheet
        ) ?: return
        bottomSheet.setBackgroundColor(AndroidColor.TRANSPARENT)
        val behavior = BottomSheetBehavior.from(bottomSheet)
        behavior.state = BottomSheetBehavior.STATE_EXPANDED
        behavior.skipCollapsed = true
    }

    private fun loadMovieLists() {
        isLoadingState.value = movieListsState.value.isEmpty()
        viewModel.loadMovieLists { lists, error ->
            isLoadingState.value = false
            if (lists != null) {
                viewModel.setMovieLists(lists)
            } else if (error != null) {
                showMessage(context, error.message)
            }
        }
    }

    private fun addMovieToSelectedList(list: MovieLists) {
        if (isAddingToListState.value) return
        val movie = getMovieArg() ?: return
        val documentID = list.id ?: return
        val ctx = context ?: return

        isAddingToListState.value = true
        addingListIdState.value = documentID

        val lang = LanguageManager.getLanguage(ctx)
        if (lang.startsWith("es")) {
            if (movie.titleEs.isNullOrBlank()) movie.titleEs = movie.title
            if (movie.overviewEs.isNullOrBlank()) movie.overviewEs = movie.overview
        } else {
            if (movie.titleEn.isNullOrBlank()) movie.titleEn = movie.title
            if (movie.overviewEn.isNullOrBlank()) movie.overviewEn = movie.overview
        }
        if (movie.overview.isNullOrBlank()) {
            movie.overview = movie.overviewEs ?: movie.overviewEn
        }

        viewModel.addMovieToList(MOVIE_LIST, documentID, movie, selectedAddedDateState.value) { result, error ->
            isAddingToListState.value = false
            addingListIdState.value = null
            if (error != null) {
                showMessage(context, error.message)
            } else if (result != null) {
                showMessage(context, result)
                dismiss()
            }
        }
    }

    private fun createNewList(listName: String) {
        isLoadingState.value = true
        viewModel.createNewMovieList(listName) { result, error ->
            if (error != null) {
                isLoadingState.value = false
                showMessage(context, error.message)
            } else if (result != null) {
                showMessage(context, result)
                loadMovieLists()
            } else {
                isLoadingState.value = false
            }
        }
    }

    companion object {
        private const val ARG_MOVIE = "arg_movie"
    }
}

@Composable
private fun AddToListBottomSheetContent(
    movie: Movie?,
    movieLists: List<MovieLists>,
    selectedAddedDate: String,
    isLoading: Boolean,
    isAddingToList: Boolean,
    addingListId: String?,
    onCloseClick: () -> Unit,
    onChangeDateClick: () -> Unit,
    onCreateListClick: () -> Unit,
    onListClick: (MovieLists) -> Unit
) {
    val context = LocalContext.current
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val subtleBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight),
        shape = sheetShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, subtleBorderColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 20.dp)
        ) {
            // Drag Handle Pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.add_to_list),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, subtleBorderColor, CircleShape)
                        .clickable(onClick = onCloseClick)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Movie Context Preview Strip
            if (movie != null) {
                val lang = remember(context) { LanguageManager.getLanguage(context) }
                val displayTitle = remember(movie, lang) { movie.getDisplayTitle(lang) }
                val releaseYear = remember(movie.releaseDate) {
                    movie.releaseDate?.takeIf { it.length >= 4 }?.take(4)
                }
                val posterUrl = remember(movie.posterPath) {
                    movie.posterPath?.takeIf { it.isNotBlank() }?.let { path ->
                        if (path.startsWith("http")) path else "https://image.tmdb.org/t/p/w200$path"
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .border(1.dp, subtleBorderColor, RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = posterUrl ?: R.drawable.placeholder_poster,
                        placeholder = painterResource(id = R.drawable.placeholder_poster),
                        error = painterResource(id = R.drawable.placeholder_poster),
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(42.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, subtleBorderColor, RoundedCornerShape(8.dp))
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayTitle.ifBlank { stringResource(R.string.default_movie_title) },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!releaseYear.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = releaseYear,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Added Date Selector Strip (defaults to Today)
            val dateText = if (MovieDateUtils.isToday(selectedAddedDate)) {
                stringResource(R.string.adding_with_date_today, selectedAddedDate)
            } else {
                selectedAddedDate
            }
            Surface(
                onClick = onChangeDateClick,
                enabled = !isAddingToList,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, subtleBorderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_calendar_today),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.adding_with_date_label, dateText),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_edit_calendar),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.change_date_action),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Prominent Primary CTA: Create New List
            Button(
                onClick = onCreateListClick,
                enabled = !isAddingToList,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.create_new_list),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Section Label Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.your_lists_section),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isLoading && movieLists.isNotEmpty()) {
                    val countLabel = if (movieLists.size == 1) {
                        stringResource(R.string.lists_count_singular)
                    } else {
                        stringResource(R.string.lists_count_plural, movieLists.size)
                    }
                    Text(
                        text = countLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Content Area: Loading / Empty / Lists
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 3.dp
                        )
                    }
                }

                movieLists.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .border(1.dp, subtleBorderColor, RoundedCornerShape(14.dp))
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_empty_list_placeholder),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.empty_lists_message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(
                            items = movieLists,
                            key = { it.id ?: it.name ?: System.identityHashCode(it) }
                        ) { list ->
                            val isThisAdding = isAddingToList && addingListId == list.id
                            AddToListCard(
                                list = list,
                                enabled = !isAddingToList,
                                isAdding = isThisAdding,
                                onClick = { onListClick(list) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddToListCard(
    list: MovieLists,
    enabled: Boolean,
    isAdding: Boolean,
    onClick: () -> Unit
) {
    val cardBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val covers = list.coverPreviews ?: emptyList()
    val movieCount = list.moviesCount
    val userIDs = list.userID ?: emptyList()
    val denormalizedAvatars = list.memberAvatarsPreview ?: emptyList()

    val movieCountText = when (movieCount) {
        0 -> stringResource(R.string.no_movies_yet)
        1 -> stringResource(R.string.movies_count_singular)
        else -> stringResource(R.string.movies_count_plural, movieCount)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
        ),
        border = BorderStroke(1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled || isAdding) 1f else 0.55f)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Overlapping Circular Cover Thumbnails (up to 3)
            val previewCovers = covers.take(3)
            val coverSize = 40.dp
            val coverStep = 24.dp
            val coverStackWidth = if (previewCovers.size <= 1) {
                coverSize
            } else {
                coverSize + coverStep * (previewCovers.size - 1)
            }

            Box(
                modifier = Modifier
                    .width(coverStackWidth)
                    .height(coverSize),
                contentAlignment = Alignment.CenterStart
            ) {
                if (previewCovers.isEmpty()) {
                    AsyncImage(
                        model = R.drawable.ic_empty_list_placeholder,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(coverSize)
                            .clip(CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                } else {
                    previewCovers.forEachIndexed { index, path ->
                        val fullPath = if (path.startsWith("http") || path.startsWith("file")) {
                            path
                        } else {
                            "https://image.tmdb.org/t/p/w200$path"
                        }
                        AsyncImage(
                            model = fullPath,
                            placeholder = painterResource(id = R.drawable.placeholder_poster),
                            error = painterResource(id = R.drawable.placeholder_poster),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .padding(start = coverStep * index)
                                .size(coverSize)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Title + Subtitle (Movie count • Member avatars)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = list.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.unnamed_list),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = movieCountText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (userIDs.isNotEmpty()) {
                        Text(
                            text = " • ",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy((-6).dp)
                        ) {
                            userIDs.take(3).forEachIndexed { i, uid ->
                                var avatarUrl by remember(uid) {
                                    mutableStateOf(denormalizedAvatars.getOrNull(i))
                                }

                                LaunchedEffect(uid) {
                                    FirebaseManager.getInstance().getUserProfileImageUrl(uid) { liveUrl, _ ->
                                        if (liveUrl != null) {
                                            avatarUrl = liveUrl
                                        }
                                    }
                                }

                                val resolvedUrl: Any = remember(avatarUrl) {
                                    val path = avatarUrl
                                    when {
                                        path.isNullOrEmpty() -> R.drawable.ic_default_profile
                                        path.startsWith("http") || path.startsWith("file") -> path
                                        path.startsWith("avatars/") -> "file:///android_asset/$path"
                                        else -> "file:///android_asset/avatars/${if (path.endsWith(".png")) path else "$path.png"}"
                                    }
                                }

                                AsyncImage(
                                    model = resolvedUrl,
                                    placeholder = painterResource(id = R.drawable.ic_default_profile),
                                    error = painterResource(id = R.drawable.ic_default_profile),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                            }

                            if (userIDs.size > 3) {
                                Text(
                                    text = "+${userIDs.size - 3}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 9.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Trailing Circular Add (+) Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, cardBorderColor, CircleShape)
            ) {
                if (isAdding) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_add),
                        contentDescription = stringResource(R.string.add_to_list),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateListComposeDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var listName by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    val submit = {
        val trimmed = listName.trim()
        if (trimmed.isEmpty()) {
            showError = true
        } else {
            onCreate(trimmed)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = stringResource(R.string.create_new_list),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            OutlinedTextField(
                value = listName,
                onValueChange = {
                    listName = it
                    if (showError && it.isNotBlank()) showError = false
                },
                label = { Text(stringResource(R.string.list_name_hint)) },
                isError = showError,
                supportingText = if (showError) {
                    { Text(stringResource(R.string.list_name_cannot_be_empty)) }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    cursorColor = MaterialTheme.colorScheme.primary
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth()
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.create),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}
