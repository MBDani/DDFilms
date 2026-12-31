package com.merino.ddfilms.ui.fragment

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.merino.ddfilms.BuildConfig
import com.merino.ddfilms.DDFilmsApplication
import com.merino.ddfilms.R
import com.merino.ddfilms.account.AccountDeletionResult
import com.merino.ddfilms.account.DeletionStep
import com.merino.ddfilms.account.FirebaseAccountDeletionGateway
import com.merino.ddfilms.api.FirebaseManager
import com.merino.ddfilms.ui.MainActivity
import com.merino.ddfilms.ui.components.AboutBottomSheet
import com.merino.ddfilms.ui.components.DeleteAccountBottomSheet
import com.merino.ddfilms.ui.theme.CinematicTheme
import com.merino.ddfilms.utils.StringUtils.DIARY_LIST
import com.merino.ddfilms.utils.StringUtils.WATCH_LIST
import com.merino.ddfilms.utils.Utils.showMessage

class ProfileFragment : Fragment() {

    private val firebaseManager = FirebaseManager.getInstance()
    private lateinit var preferences: SharedPreferences

    private val currentProfileImageUrlState = mutableStateOf<String?>(null)
    private val profileNameState = mutableStateOf("")
    private val profileEmailState = mutableStateOf("")
    private val themeModeState = mutableStateOf("system")
    private val languageModeState = mutableStateOf("system")
    private val notificationsEnabledState = mutableStateOf(false)

    private val watchlistCountState = mutableIntStateOf(0)
    private val diaryCountState = mutableIntStateOf(0)
    private val reviewsCountState = mutableIntStateOf(0)

    private val showAboutSheetState = mutableStateOf(false)
    private val showDeleteAccountSheetState = mutableStateOf(false)
    private val isDeletingAccountState = mutableStateOf(false)
    private val deleteAccountErrorState = mutableStateOf<String?>(null)

    private val accountDeletionCoordinator = FirebaseAccountDeletionGateway.createCoordinator()

    private lateinit var requestPermissionLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        profileNameState.value = getString(R.string.loading)
        preferences = requireContext().getSharedPreferences("Preferences", Context.MODE_PRIVATE)
        themeModeState.value = preferences.getString("theme_mode", "system") ?: "system"

        val currentLocales = AppCompatDelegate.getApplicationLocales()
        val savedLang = preferences.getString("language_mode", null)
        languageModeState.value = when {
            savedLang != null -> savedLang
            !currentLocales.isEmpty -> {
                val tag = currentLocales.toLanguageTags()
                if (tag.startsWith("es")) "es" else if (tag.startsWith("en")) "en" else "system"
            }
            else -> "system"
        }

        notificationsEnabledState.value = preferences.getBoolean("notifications_enabled", false)

        requestPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            saveNotificationsEnabled(isGranted)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        loadUserData()

        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                CinematicTheme {
                    ProfileScreen(
                        profileName = profileNameState.value,
                        profileEmail = profileEmailState.value,
                        profileImageUrl = currentProfileImageUrlState.value,
                        themeMode = themeModeState.value,
                        languageMode = languageModeState.value,
                        notificationsEnabled = notificationsEnabledState.value,
                        watchlistCount = watchlistCountState.intValue,
                        diaryCount = diaryCountState.intValue,
                        reviewsCount = reviewsCountState.intValue,
                        onEditAvatarClick = {
                            val dialog = ProfilePicturePickerDialog.newInstance(currentProfileImageUrlState.value)
                            dialog.setOnProfileImageUpdatedListener { newImagePath ->
                                currentProfileImageUrlState.value = newImagePath
                            }
                            dialog.show(parentFragmentManager, "ProfilePicturePickerDialog")
                        },
                        onThemeChange = { mode ->
                            themeModeState.value = mode
                            preferences.edit().putString("theme_mode", mode).apply()
                            DDFilmsApplication.applyTheme(mode)
                        },
                        onLanguageChange = { mode ->
                            languageModeState.value = mode
                            preferences.edit().putString("language_mode", mode).apply()
                            DDFilmsApplication.applyLanguage(mode)
                            activity?.recreate()
                        },
                        onNotificationsChange = { isChecked ->
                            if (isChecked) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    if (ContextCompat.checkSelfPermission(
                                            requireContext(),
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        saveNotificationsEnabled(true)
                                    }
                                } else {
                                    saveNotificationsEnabled(true)
                                }
                            } else {
                                saveNotificationsEnabled(false)
                            }
                        },
                        onWatchlistClick = {
                            (activity as? MainActivity)?.loadFragment(WatchlistFragment(), addToBackStack = true)
                        },
                        onDiaryClick = {
                            (activity as? MainActivity)?.loadFragment(DiaryFragment(), addToBackStack = true)
                        },
                        onReviewsClick = {
                            (activity as? MainActivity)?.loadFragment(ReviewsFragment(), addToBackStack = true)
                        },
                        onLogoutClick = {
                            (activity as? MainActivity)?.showLogoutConfirmationDialog()
                        },
                        onAboutClick = {
                            showAboutSheetState.value = true
                        },
                        onDeleteAccountClick = {
                            deleteAccountErrorState.value = null
                            showDeleteAccountSheetState.value = true
                        }
                    )

                    if (showAboutSheetState.value) {
                        AboutBottomSheet(
                            onDismiss = { showAboutSheetState.value = false },
                            onPrivacyPolicyClick = {
                                openExternalUrl(getString(R.string.privacy_policy_url))
                            },
                            onTmdbClick = {
                                openExternalUrl(getString(R.string.tmdb_website_url))
                            }
                        )
                    }

                    if (showDeleteAccountSheetState.value) {
                        DeleteAccountBottomSheet(
                            isDeleting = isDeletingAccountState.value,
                            errorMessage = deleteAccountErrorState.value,
                            onDismiss = {
                                if (!isDeletingAccountState.value) {
                                    showDeleteAccountSheetState.value = false
                                    deleteAccountErrorState.value = null
                                }
                            },
                            onConfirmDelete = { password ->
                                performAccountDeletion(password)
                            }
                        )
                    }
                }
            }
        }
    }

    private fun loadUserData() {
        val uid = firebaseManager.getCurrentUserUID() ?: return

        firebaseManager.getUserName(uid) { userName, _ ->
            if (userName != null) {
                profileNameState.value = userName
            }
        }

        firebaseManager.getUserMail(uid) { userEmail, _ ->
            if (userEmail != null) {
                profileEmailState.value = userEmail
            }
        }

        firebaseManager.getUserProfileImageUrl(uid) { url, _ ->
            if (url != null) {
                currentProfileImageUrlState.value = url
            }
        }

        firebaseManager.getMoviesFromList(uid, WATCH_LIST) { movies, _ ->
            watchlistCountState.intValue = movies?.size ?: 0
        }

        firebaseManager.getMoviesFromList(uid, DIARY_LIST) { movies, _ ->
            diaryCountState.intValue = movies?.size ?: 0
        }

        firebaseManager.getAllReviews { reviews, _ ->
            reviewsCountState.intValue = reviews?.filter { it.userId == uid }?.size ?: 0
        }
    }

    private fun saveNotificationsEnabled(enabled: Boolean) {
        preferences.edit()
            .putBoolean("notifications_enabled", enabled)
            .putBoolean("notifications_prompted", true)
            .apply()
        notificationsEnabledState.value = enabled
        if (enabled) {
            com.merino.ddfilms.notifications.NotificationHelper.syncFcmTokenToFirestore()
        }
    }

    private fun openExternalUrl(url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        } catch (_: Exception) {
            showMessage(context, getString(R.string.open_link_error))
        }
    }

    private fun performAccountDeletion(password: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            deleteAccountErrorState.value = getString(R.string.delete_account_error_reauth)
            return
        }
        isDeletingAccountState.value = true
        deleteAccountErrorState.value = null

        accountDeletionCoordinator.deleteAccount(uid, password) { result ->
            if (!isAdded) return@deleteAccount
            isDeletingAccountState.value = false
            when (result) {
                is AccountDeletionResult.Success -> {
                    showDeleteAccountSheetState.value = false
                    deleteAccountErrorState.value = null
                    showMessage(context, getString(R.string.delete_account_success))
                    FirebaseAccountDeletionGateway.signOutAndNavigateToLogin(requireContext())
                }
                is AccountDeletionResult.Error -> {
                    deleteAccountErrorState.value = mapDeletionErrorMessage(result)
                }
            }
        }
    }

    private fun mapDeletionErrorMessage(error: AccountDeletionResult.Error): String {
        return when (error.step) {
            DeletionStep.REAUTHENTICATE -> if (error.isInvalidCredentials) {
                getString(R.string.delete_account_error_invalid_password)
            } else {
                getString(R.string.delete_account_error_reauth)
            }
            DeletionStep.CLEAN_SHARED_LISTS -> getString(R.string.delete_account_error_lists)
            DeletionStep.DELETE_REVIEWS -> getString(R.string.delete_account_error_reviews)
            DeletionStep.DELETE_DIARY -> getString(R.string.delete_account_error_diary)
            DeletionStep.DELETE_WATCHLIST -> getString(R.string.delete_account_error_watchlist)
            DeletionStep.DELETE_USER_DOC -> getString(R.string.delete_account_error_profile)
            DeletionStep.DELETE_AUTH_USER -> getString(R.string.delete_account_error_auth)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profileName: String,
    profileEmail: String,
    profileImageUrl: String?,
    themeMode: String,
    languageMode: String,
    notificationsEnabled: Boolean,
    watchlistCount: Int,
    diaryCount: Int,
    reviewsCount: Int,
    onEditAvatarClick: () -> Unit,
    onThemeChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onWatchlistClick: () -> Unit,
    onDiaryClick: () -> Unit,
    onReviewsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onAboutClick: () -> Unit = {},
    onDeleteAccountClick: () -> Unit = {}
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Avatar circular
        Box(
            modifier = Modifier
                .padding(top = 16.dp, bottom = 12.dp)
                .size(110.dp)
        ) {
            AsyncImage(
                model = profileImageUrl ?: R.drawable.ic_default_profile,
                contentDescription = stringResource(R.string.choose_avatar),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )

            IconButton(
                onClick = onEditAvatarClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = CircleShape)
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_edit),
                    contentDescription = stringResource(R.string.edit),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Nombre y Email
        Text(
            text = profileName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = profileEmail,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        // Tarjetas de Estadísticas (Fidelidad Letterboxd)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            StatCard(
                title = stringResource(R.string.menu_watchlist),
                count = watchlistCount,
                iconRes = R.drawable.ic_watchlist,
                onClick = onWatchlistClick,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = stringResource(R.string.menu_diary),
                count = diaryCount,
                iconRes = R.drawable.ic_diary,
                onClick = onDiaryClick,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = stringResource(R.string.menu_reviews),
                count = reviewsCount,
                iconRes = R.drawable.ic_review,
                onClick = onReviewsClick,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Tarjeta de Ajustes
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Tema selector
                Text(
                    text = stringResource(R.string.theme_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val modes = listOf(
                        "light" to stringResource(R.string.theme_light),
                        "dark" to stringResource(R.string.theme_dark),
                        "system" to stringResource(R.string.theme_system)
                    )
                    modes.forEach { (mode, label) ->
                        val selected = themeMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onThemeChange(mode) },
                            label = { Text(label) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_done),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color.Gray.copy(alpha = 0.2f))

                // Idioma selector
                Text(
                    text = stringResource(R.string.language_section_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val languages = listOf(
                        "es" to stringResource(R.string.language_es),
                        "en" to stringResource(R.string.language_en),
                        "system" to stringResource(R.string.language_system)
                    )
                    languages.forEach { (lang, label) ->
                        val selected = languageMode == lang
                        FilterChip(
                            selected = selected,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(label) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_done),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp), color = Color.Gray.copy(alpha = 0.2f))

                // Notificaciones switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notifications_card_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = stringResource(R.string.notifications_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = onNotificationsChange
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Botón Cerrar Sesión
        Button(
            onClick = onLogoutClick,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_sign_out),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.bt_logout),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Tarjeta compacta secundaria: Acerca de y Eliminar cuenta
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onAboutClick() }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.about_section_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_forward),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDeleteAccountClick() }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_delete),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.delete_account_button),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_forward),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
}

@Composable
fun StatCard(
    title: String,
    count: Int,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
