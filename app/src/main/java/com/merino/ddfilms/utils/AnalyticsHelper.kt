package com.merino.ddfilms.utils

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

fun interface AnalyticsTracker {
    fun logEvent(name: String, params: Map<String, Any>)
}

object AnalyticsHelper {

    const val EVENT_SIGN_UP = "sign_up"
    const val EVENT_LOGIN = "login"
    const val EVENT_REVIEW_CREATED = "review_created"
    const val EVENT_LIST_CREATED = "list_created"
    const val EVENT_LIST_SHARED = "list_shared"
    const val EVENT_MOVIE_ADDED = "movie_added"
    const val EVENT_SEARCH_PERFORMED = "search_performed"

    const val PARAM_METHOD = "method"
    const val PARAM_RATING = "rating"
    const val PARAM_DESTINATION = "destino"
    const val PARAM_QUERY_LENGTH = "query_length"
    const val PARAM_RESULTS_COUNT = "results_count"

    const val METHOD_EMAIL = "email"
    const val DESTINATION_DIARY = "diario"
    const val DESTINATION_WATCHLIST = "watchlist"

    @Volatile
    private var trackerOverride: AnalyticsTracker? = null

    fun setTrackerForTesting(tracker: AnalyticsTracker?) {
        trackerOverride = tracker
    }

    fun logSignUp(context: Context?, method: String = METHOD_EMAIL) {
        val safeMethod = method.ifBlank { METHOD_EMAIL }
        dispatch(context, EVENT_SIGN_UP, mapOf(PARAM_METHOD to safeMethod))
    }

    fun logLogin(context: Context?, method: String = METHOD_EMAIL) {
        val safeMethod = method.ifBlank { METHOD_EMAIL }
        dispatch(context, EVENT_LOGIN, mapOf(PARAM_METHOD to safeMethod))
    }

    fun logReviewCreated(context: Context?, rating: Float) {
        val clampedRating = rating.toDouble().coerceIn(0.0, 5.0)
        dispatch(context, EVENT_REVIEW_CREATED, mapOf(PARAM_RATING to clampedRating))
    }

    fun logListCreated(context: Context?) {
        dispatch(context, EVENT_LIST_CREATED, emptyMap())
    }

    fun logListShared(context: Context?) {
        dispatch(context, EVENT_LIST_SHARED, emptyMap())
    }

    fun logMovieAdded(context: Context?, destination: String) {
        if (destination != DESTINATION_DIARY && destination != DESTINATION_WATCHLIST) {
            return
        }
        dispatch(context, EVENT_MOVIE_ADDED, mapOf(PARAM_DESTINATION to destination))
    }

    fun logMovieAddedForCollection(context: Context?, collection: String) {
        when (collection) {
            StringUtils.DIARY_LIST -> logMovieAdded(context, DESTINATION_DIARY)
            StringUtils.WATCH_LIST -> logMovieAdded(context, DESTINATION_WATCHLIST)
        }
    }

    fun logSearchPerformed(context: Context?, queryLength: Int, resultsCount: Int) {
        dispatch(
            context,
            EVENT_SEARCH_PERFORMED,
            mapOf(
                PARAM_QUERY_LENGTH to queryLength.coerceAtLeast(0),
                PARAM_RESULTS_COUNT to resultsCount.coerceAtLeast(0)
            )
        )
    }

    private fun dispatch(context: Context?, name: String, params: Map<String, Any>) {
        val customTracker = trackerOverride
        if (customTracker != null) {
            customTracker.logEvent(name, params)
            return
        }

        val appContext = context?.applicationContext ?: return
        try {
            val firebaseAnalytics = FirebaseAnalytics.getInstance(appContext)
            val bundle = Bundle().apply {
                params.forEach { (key, value) ->
                    when (value) {
                        is String -> putString(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Double -> putDouble(key, value)
                        is Float -> putDouble(key, value.toDouble())
                        is Boolean -> putBoolean(key, value)
                    }
                }
            }
            firebaseAnalytics.logEvent(name, if (params.isEmpty()) null else bundle)
        } catch (_: Exception) {
            // Avoid crashing if Firebase Analytics is unavailable in a specific environment.
        }
    }
}
