package com.merino.ddfilms

import com.merino.ddfilms.utils.AnalyticsHelper
import com.merino.ddfilms.utils.AnalyticsTracker
import com.merino.ddfilms.utils.StringUtils
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AnalyticsHelperTest {

    private data class RecordedEvent(val name: String, val params: Map<String, Any>)

    private val recordedEvents = mutableListOf<RecordedEvent>()

    @Before
    fun setUp() {
        recordedEvents.clear()
        AnalyticsHelper.setTrackerForTesting(AnalyticsTracker { name, params ->
            recordedEvents.add(RecordedEvent(name, params))
        })
    }

    @After
    fun tearDown() {
        AnalyticsHelper.setTrackerForTesting(null)
    }

    @Test
    fun logsAllRequiredEventsWithoutPersonalData() {
        AnalyticsHelper.logSignUp(null)
        AnalyticsHelper.logLogin(null)
        AnalyticsHelper.logReviewCreated(null, 4.5f)
        AnalyticsHelper.logListCreated(null)
        AnalyticsHelper.logListShared(null)
        AnalyticsHelper.logMovieAdded(null, AnalyticsHelper.DESTINATION_DIARY)
        AnalyticsHelper.logMovieAdded(null, AnalyticsHelper.DESTINATION_WATCHLIST)
        AnalyticsHelper.logSearchPerformed(null, queryLength = 12, resultsCount = 7)

        assertEquals(8, recordedEvents.size)
        assertEquals(RecordedEvent("sign_up", mapOf("method" to "email")), recordedEvents[0])
        assertEquals(RecordedEvent("login", mapOf("method" to "email")), recordedEvents[1])
        assertEquals(RecordedEvent("review_created", mapOf("rating" to 4.5)), recordedEvents[2])
        assertEquals(RecordedEvent("list_created", emptyMap()), recordedEvents[3])
        assertEquals(RecordedEvent("list_shared", emptyMap()), recordedEvents[4])
        assertEquals(RecordedEvent("movie_added", mapOf("destino" to "diario")), recordedEvents[5])
        assertEquals(RecordedEvent("movie_added", mapOf("destino" to "watchlist")), recordedEvents[6])
        assertEquals(
            RecordedEvent("search_performed", mapOf("query_length" to 12, "results_count" to 7)),
            recordedEvents[7]
        )

        val forbiddenKeys = setOf("email", "user", "userName", "name", "reviewText", "query", "text", "uid")
        recordedEvents.forEach { event ->
            event.params.keys.forEach { key ->
                assertFalse("Unexpected PII param key: $key", key in forbiddenKeys)
            }
        }
    }

    @Test
    fun mapsCollectionsAndIgnoresUnknownDestinations() {
        AnalyticsHelper.logMovieAddedForCollection(null, StringUtils.DIARY_LIST)
        AnalyticsHelper.logMovieAddedForCollection(null, StringUtils.WATCH_LIST)
        AnalyticsHelper.logMovieAddedForCollection(null, StringUtils.MOVIE_LIST)
        AnalyticsHelper.logMovieAdded(null, "invalid_destination")

        assertEquals(2, recordedEvents.size)
        assertEquals("diario", recordedEvents[0].params["destino"])
        assertEquals("watchlist", recordedEvents[1].params["destino"])
    }

    @Test
    fun clampsNumericParametersToSafeBounds() {
        AnalyticsHelper.logReviewCreated(null, 9.0f)
        AnalyticsHelper.logSearchPerformed(null, queryLength = -5, resultsCount = -2)

        assertEquals(5.0, recordedEvents[0].params["rating"])
        assertEquals(0, recordedEvents[1].params["query_length"])
        assertEquals(0, recordedEvents[1].params["results_count"])
        assertTrue(recordedEvents.all { it.params.values.none { v -> v is String && v.contains("@") } })
    }
}
