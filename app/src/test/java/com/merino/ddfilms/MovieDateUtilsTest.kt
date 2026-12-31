package com.merino.ddfilms

import com.merino.ddfilms.model.Movie
import com.merino.ddfilms.utils.MovieDateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MovieDateUtilsTest {

    private fun movie(id: Int, createdAt: String?): Movie =
        Movie(id = id, title = "Movie $id", createdAt = createdAt)

    @Test
    fun todayAndYesterdayFormatted() {
        val ref = LocalDate.of(2026, 7, 23)
        assertEquals("23/07/2026", MovieDateUtils.todayFormatted(ref))
        assertEquals("22/07/2026", MovieDateUtils.yesterdayFormatted(ref))
        assertTrue(MovieDateUtils.isToday("23/07/2026", ref))
        assertFalse(MovieDateUtils.isToday("22/07/2026", ref))
        assertTrue(MovieDateUtils.isYesterday("22/07/2026", ref))
        assertTrue(MovieDateUtils.isYesterday("22/7/2026", ref))
    }

    @Test
    fun normalizeDateStringHandlesFormatsAndNulls() {
        assertNull(MovieDateUtils.normalizeDateString(null))
        assertNull(MovieDateUtils.normalizeDateString("   "))
        assertEquals("05/07/2026", MovieDateUtils.normalizeDateString("5/7/2026"))
        assertEquals("22/07/2026", MovieDateUtils.normalizeDateString(" 22/07/2026 "))
        assertEquals("custom-label", MovieDateUtils.normalizeDateString("custom-label"))
    }

    @Test
    fun utcMillisRoundTripHasNoTimezoneShift() {
        val dates = listOf("01/01/2026", "22/07/2026", "31/12/2026", "29/02/2024")
        for (date in dates) {
            val millis = MovieDateUtils.dateStringToUtcMillis(date)
            assertEquals(date, MovieDateUtils.utcMillisToDateString(millis))
        }
    }

    @Test
    fun groupMoviesByDateDescMergesSameDateAndSortsNewestFirst() {
        val movies = listOf(
            movie(1, "22/07/2026"),
            movie(2, "24/07/2026"),
            movie(3, null),
            movie(4, "22/7/2026"),
            movie(5, "23/07/2026"),
            movie(6, "24/07/2026")
        )

        val sections = MovieDateUtils.groupMoviesByDateDesc(movies)
        assertEquals(4, sections.size)
        assertEquals("24/07/2026", sections[0].dateKey)
        assertEquals(listOf(2, 6), sections[0].movies.map { it.id })
        assertEquals("23/07/2026", sections[1].dateKey)
        assertEquals(listOf(5), sections[1].movies.map { it.id })
        assertEquals("22/07/2026", sections[2].dateKey)
        assertEquals(listOf(1, 4), sections[2].movies.map { it.id })
        assertNull(sections[3].dateKey)
        assertEquals(listOf(3), sections[3].movies.map { it.id })
    }

    @Test
    fun movingMovieUpdatesSectionsAndRemovesEmptyOldSection() {
        val m1 = movie(1, "22/07/2026")
        val m2 = movie(2, "23/07/2026")
        val m3 = movie(3, "23/07/2026")

        // Move m1 into 23/07/2026 -> 22/07/2026 disappears
        m1.createdAt = "23/07/2026"
        val merged = MovieDateUtils.groupMoviesByDateDesc(listOf(m1, m2, m3))
        assertEquals(1, merged.size)
        assertEquals("23/07/2026", merged[0].dateKey)
        assertEquals(3, merged[0].movies.size)

        // Move m2 to a new intermediate date -> creates new section in chronological order
        m2.createdAt = "20/07/2026"
        val split = MovieDateUtils.groupMoviesByDateDesc(listOf(m1, m2, m3))
        assertEquals(listOf("23/07/2026", "20/07/2026"), split.map { it.dateKey })
        assertEquals(listOf(1, 3), split[0].movies.map { it.id })
        assertEquals(listOf(2), split[1].movies.map { it.id })
    }

    @Test
    fun extractExistingDatesDescExcludesNullsAndCountsProperly() {
        val movies = listOf(
            movie(1, "18/07/2026"),
            movie(2, "22/07/2026"),
            movie(3, "22/07/2026"),
            movie(4, null)
        )

        val options = MovieDateUtils.extractExistingDatesDesc(movies)
        assertEquals(2, options.size)
        assertEquals("22/07/2026", options[0].date)
        assertEquals(2, options[0].movieCount)
        assertEquals("18/07/2026", options[1].date)
        assertEquals(1, options[1].movieCount)
    }

    @Test
    fun sortMoviesForStorageOrdersChronologicallyAndKeepsRelativeOrder() {
        val movies = listOf(
            movie(1, "24/07/2026"),
            movie(2, "22/7/2026"),
            movie(3, null),
            movie(4, "22/07/2026"),
            movie(5, "23/07/2026")
        )

        val sorted = MovieDateUtils.sortMoviesForStorage(movies)
        assertEquals(listOf(3, 2, 4, 5, 1), sorted.map { it.id })
        assertEquals("22/07/2026", sorted[1].createdAt)
    }
}
