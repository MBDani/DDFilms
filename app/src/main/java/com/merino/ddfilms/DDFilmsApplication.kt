package com.merino.ddfilms

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.utils.PreferencesSanitizer

class DDFilmsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        TMDBClient.initCache(this)
        val preferences = getSharedPreferences("Preferences", Context.MODE_PRIVATE)
        PreferencesSanitizer.purgeLegacyData(preferences)
        val themeMode = preferences.getString("theme_mode", "system") ?: "system"
        applyTheme(themeMode)

        val languageMode = preferences.getString("language_mode", "system") ?: "system"
        if (languageMode != "system") {
            applyLanguage(languageMode)
        }
    }

    companion object {
        @JvmStatic
        fun applyTheme(themeMode: String) {
            when (themeMode) {
                "light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                "dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                "system" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
        }

        @JvmStatic
        fun applyLanguage(languageMode: String) {
            val targetLocale = when (languageMode) {
                "es" -> java.util.Locale("es")
                "en" -> java.util.Locale("en")
                else -> java.util.Locale.getDefault()
            }
            java.util.Locale.setDefault(targetLocale)

            val appLocale = when (languageMode) {
                "es" -> LocaleListCompat.forLanguageTags("es")
                "en" -> LocaleListCompat.forLanguageTags("en")
                else -> LocaleListCompat.getEmptyLocaleList()
            }
            AppCompatDelegate.setApplicationLocales(appLocale)
        }
    }
}
