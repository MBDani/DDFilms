package com.merino.ddfilms.utils

import com.merino.ddfilms.model.Movie
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MovieDateSection(
    val dateKey: String?,
    val movies: List<Movie>
)

data class ExistingDateOption(
    val date: String,
    val movieCount: Int
)

object MovieDateUtils {

    private val CANONICAL_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)

    private val FLEXIBLE_DMY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d/M/yyyy", Locale.ROOT)

    private val LEGACY_SDF_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss z yyyy", Locale.ENGLISH)

    @JvmStatic
    fun todayFormatted(now: LocalDate = LocalDate.now()): String =
        now.format(CANONICAL_FORMATTER)

    @JvmStatic
    fun yesterdayFormatted(now: LocalDate = LocalDate.now()): String =
        now.minusDays(1).format(CANONICAL_FORMATTER)

    @JvmStatic
    fun parseLocalDateOrNull(raw: String?): LocalDate? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        runCatching { return LocalDate.parse(trimmed, CANONICAL_FORMATTER) }
        runCatching { return LocalDate.parse(trimmed, FLEXIBLE_DMY_FORMATTER) }
        runCatching { return ZonedDateTime.parse(trimmed, LEGACY_SDF_FORMATTER).toLocalDate() }

        val epochMillis = trimmed.toLongOrNull()
        if (epochMillis != null && epochMillis > 0L) {
            runCatching {
                return Instant.ofEpochMilli(epochMillis)
                    .atZone(ZoneOffset.UTC)
                    .toLocalDate()
            }
        }

        return null
    }

    @JvmStatic
    fun normalizeDateString(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val parsed = parseLocalDateOrNull(trimmed)
        return parsed?.format(CANONICAL_FORMATTER) ?: trimmed
    }

    @JvmStatic
    fun isToday(dateStr: String?, now: LocalDate = LocalDate.now()): Boolean =
        parseLocalDateOrNull(dateStr) == now

    @JvmStatic
    fun isYesterday(dateStr: String?, now: LocalDate = LocalDate.now()): Boolean =
        parseLocalDateOrNull(dateStr) == now.minusDays(1)

    /**
     * Converts a date string to UTC midnight epoch millis as required by Material 3 DatePicker.
     */
    @JvmStatic
    fun dateStringToUtcMillis(dateStr: String?, fallback: LocalDate = LocalDate.now()): Long {
        val localDate = parseLocalDateOrNull(dateStr) ?: fallback
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    /**
     * Converts UTC epoch millis returned by Material 3 DatePicker to canonical dd/MM/yyyy.
     */
    @JvmStatic
    fun utcMillisToDateString(utcMillis: Long): String {
        return Instant.ofEpochMilli(utcMillis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
            .format(CANONICAL_FORMATTER)
    }

    /**
     * Groups movies by normalized dateKey (preserving relative order within each date group).
     * Sections are sorted newest date first; unparseable non-null strings next; null last.
     * Guarantees at most one section per distinct date.
     */
    @JvmStatic
    fun groupMoviesByDateDesc(moviesInDisplayOrder: List<Movie>): List<MovieDateSection> {
        val grouped = LinkedHashMap<String?, MutableList<Movie>>()
        for (movie in moviesInDisplayOrder) {
            val key = normalizeDateString(movie.createdAt)
            grouped.getOrPut(key) { ArrayList() }.add(movie)
        }

        return grouped.entries
            .map { (dateKey, movies) -> MovieDateSection(dateKey = dateKey, movies = movies) }
            .sortedWith { a, b ->
                val dateA = parseLocalDateOrNull(a.dateKey)
                val dateB = parseLocalDateOrNull(b.dateKey)
                when {
                    dateA != null && dateB != null -> dateB.compareTo(dateA)
                    dateA != null -> -1
                    dateB != null -> 1
                    a.dateKey != null && b.dateKey == null -> -1
                    a.dateKey == null && b.dateKey != null -> 1
                    else -> 0
                }
            }
    }

    /**
     * Extracts non-null normalized dates with their movie counts, sorted newest date first.
     */
    @JvmStatic
    fun extractExistingDatesDesc(movies: List<Movie>): List<ExistingDateOption> {
        return groupMoviesByDateDesc(movies)
            .mapNotNull { section ->
                section.dateKey?.let { ExistingDateOption(date = it, movieCount = section.movies.size) }
            }
    }

    /**
     * Stably sorts movies by parsed date ascending (null first, oldest -> newest)
     * and normalizes parseable createdAt values so Firestore storage stays chronological
     * and coverPreviews (last 3 movies) reflects the most recent movies.
     */
    @JvmStatic
    fun sortMoviesForStorage(movies: List<Movie>): List<Movie> {
        val indexed = movies.mapIndexed { index, movie ->
            val normalized = normalizeDateString(movie.createdAt)
            if (normalized != null) {
                movie.createdAt = normalized
            }
            Triple(index, parseLocalDateOrNull(normalized), movie)
        }

        return indexed.sortedWith { a, b ->
            val dateA = a.second
            val dateB = b.second
            val cmp = when {
                dateA == null && dateB == null -> 0
                dateA == null -> -1
                dateB == null -> 1
                else -> dateA.compareTo(dateB)
            }
            if (cmp != 0) cmp else a.first.compareTo(b.first)
        }.map { it.third }
    }
}
