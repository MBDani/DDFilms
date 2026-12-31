package com.merino.ddfilms.utils

import android.content.SharedPreferences

object PreferencesSanitizer {

    val ALLOWED_PREFERENCE_KEYS: Set<String> = setOf(
        "theme_mode",
        "language_mode",
        "notifications_enabled",
        "notifications_prompted"
    )

    fun sanitizeKeys(existingKeys: Set<String>): Set<String> {
        return existingKeys - ALLOWED_PREFERENCE_KEYS
    }

    fun purgeLegacyData(preferences: SharedPreferences) {
        val keysToRemove = sanitizeKeys(preferences.all.keys)
        if (keysToRemove.isNotEmpty()) {
            val editor = preferences.edit()
            keysToRemove.forEach { editor.remove(it) }
            editor.apply()
        }
    }
}
