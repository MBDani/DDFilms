package com.merino.ddfilms.utils

import com.merino.ddfilms.model.PersonCastCredit
import com.merino.ddfilms.model.PersonCrewCredit
import com.merino.ddfilms.model.PersonExternalIds
import java.text.Normalizer
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.ln
import kotlin.math.max

enum class FilmographySort {
    YEAR_DESC,
    RATING_DESC,
    POPULARITY_DESC
}

data class PersonCareerStats(
    val totalMovies: Int,
    val averageRating: Double?,
    val firstYear: Int?,
    val lastYear: Int?
)

enum class SocialPlatform {
    IMDB,
    INSTAGRAM,
    TWITTER,
    FACEBOOK,
    TIKTOK,
    YOUTUBE,
    WEBSITE
}

data class PersonExternalLink(
    val platform: SocialPlatform,
    val label: String,
    val url: String
)

object PersonUtils {

    private const val MIN_VOTES_FOR_AVG = 10

    fun calculateAge(
        birthday: String?,
        deathday: String?,
        referenceDate: LocalDate = LocalDate.now()
    ): Int? {
        val birth = parseIsoDate(birthday) ?: return null
        val end = if (!deathday.isNullOrBlank()) {
            parseIsoDate(deathday) ?: return null
        } else {
            referenceDate
        }
        if (end.isBefore(birth)) return null
        return Period.between(birth, end).years
    }

    fun formatPersonDate(dateStr: String?, locale: Locale): String? {
        val date = parseIsoDate(dateStr) ?: return null
        val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return date.format(formatter)
    }

    fun extractReleaseYear(releaseDate: String?): Int? {
        if (releaseDate.isNullOrBlank() || releaseDate.length < 4) return null
        return releaseDate.substring(0, 4).toIntOrNull()
    }

    fun extractKnownForMovies(
        cast: List<PersonCastCredit>?,
        limit: Int = 10
    ): List<PersonCastCredit> {
        if (cast.isNullOrEmpty() || limit <= 0) return emptyList()
        return cast
            .filter { !it.title.isNullOrBlank() || !it.originalTitle.isNullOrBlank() }
            .groupBy { it.id }
            .values
            .map { group ->
                val best = group.minByOrNull { if (it.order >= 0) it.order else Int.MAX_VALUE } ?: group.first()
                val mergedCharacter = group.mapNotNull { it.character?.trim()?.takeIf(String::isNotEmpty) }
                    .distinct()
                    .joinToString(" / ")
                    .ifBlank { null }
                best.copy(character = mergedCharacter)
            }
            .sortedByDescending { credit ->
                val voteFactor = ln(1.0 + max(0, credit.voteCount).toDouble())
                val ratingFactor = credit.voteAverage.coerceIn(0.0, 10.0)
                val popFactor = credit.popularity.coerceAtLeast(0.0)
                val orderBonus = when {
                    credit.order in 0..2 -> 4.0
                    credit.order in 3..5 -> 2.5
                    credit.order in 6..9 -> 1.0
                    else -> 0.0
                }
                val posterBonus = if (!credit.posterPath.isNullOrBlank()) 2.0 else 0.0
                (popFactor * 0.45) + (voteFactor * ratingFactor * 0.55) + orderBonus + posterBonus
            }
            .take(limit)
    }

    fun deduplicateAndSortCast(
        cast: List<PersonCastCredit>?,
        sortBy: FilmographySort
    ): List<PersonCastCredit> {
        if (cast.isNullOrEmpty()) return emptyList()
        val deduped = cast
            .filter { it.id > 0 && (!it.title.isNullOrBlank() || !it.originalTitle.isNullOrBlank()) }
            .groupBy { it.id }
            .values
            .map { group ->
                val primary = group.maxWithOrNull(
                    compareBy<PersonCastCredit>({ !it.posterPath.isNullOrBlank() }, { it.popularity })
                ) ?: group.first()
                val mergedCharacters = group.mapNotNull { it.character?.trim()?.takeIf(String::isNotEmpty) }
                    .distinct()
                    .joinToString(" / ")
                    .ifBlank { null }
                val minOrder = group.minOfOrNull { if (it.order >= 0) it.order else Int.MAX_VALUE } ?: Int.MAX_VALUE
                primary.copy(character = mergedCharacters, order = minOrder)
            }

        return when (sortBy) {
            FilmographySort.YEAR_DESC -> deduped.sortedWith(
                compareByDescending<PersonCastCredit> { extractReleaseYear(it.releaseDate) ?: Int.MIN_VALUE }
                    .thenByDescending { it.releaseDate ?: "" }
                    .thenByDescending { it.popularity }
            )
            FilmographySort.RATING_DESC -> deduped.sortedWith(
                compareByDescending<PersonCastCredit> { it.voteCount >= MIN_VOTES_FOR_AVG && it.voteAverage > 0.0 }
                    .thenByDescending { if (it.voteAverage > 0.0) it.voteAverage else -1.0 }
                    .thenByDescending { it.voteCount }
                    .thenByDescending { it.popularity }
            )
            FilmographySort.POPULARITY_DESC -> deduped.sortedWith(
                compareByDescending<PersonCastCredit> { it.popularity }
                    .thenByDescending { it.voteCount }
            )
        }
    }

    fun deduplicateAndSortCrew(
        crew: List<PersonCrewCredit>?,
        sortBy: FilmographySort
    ): List<PersonCrewCredit> {
        if (crew.isNullOrEmpty()) return emptyList()
        val deduped = crew
            .filter { it.id > 0 && (!it.title.isNullOrBlank() || !it.originalTitle.isNullOrBlank()) }
            .groupBy { it.id }
            .values
            .map { group ->
                val primary = group.maxWithOrNull(
                    compareBy<PersonCrewCredit>({ !it.posterPath.isNullOrBlank() }, { it.popularity })
                ) ?: group.first()
                val mergedJobs = group.mapNotNull { it.job?.trim()?.takeIf(String::isNotEmpty) }
                    .distinct()
                    .joinToString(" / ")
                    .ifBlank { null }
                primary.copy(job = mergedJobs)
            }

        return when (sortBy) {
            FilmographySort.YEAR_DESC -> deduped.sortedWith(
                compareByDescending<PersonCrewCredit> { extractReleaseYear(it.releaseDate) ?: Int.MIN_VALUE }
                    .thenByDescending { it.releaseDate ?: "" }
                    .thenByDescending { it.popularity }
            )
            FilmographySort.RATING_DESC -> deduped.sortedWith(
                compareByDescending<PersonCrewCredit> { it.voteCount >= MIN_VOTES_FOR_AVG && it.voteAverage > 0.0 }
                    .thenByDescending { if (it.voteAverage > 0.0) it.voteAverage else -1.0 }
                    .thenByDescending { it.voteCount }
                    .thenByDescending { it.popularity }
            )
            FilmographySort.POPULARITY_DESC -> deduped.sortedWith(
                compareByDescending<PersonCrewCredit> { it.popularity }
                    .thenByDescending { it.voteCount }
            )
        }
    }

    fun computeCareerStats(
        cast: List<PersonCastCredit>?,
        crew: List<PersonCrewCredit>?
    ): PersonCareerStats {
        data class MovieSummary(val id: Int, val year: Int?, val voteAverage: Double, val voteCount: Int)

        val uniqueMovies = LinkedHashMap<Int, MovieSummary>()
        cast.orEmpty().filter { it.id > 0 }.forEach { credit ->
            uniqueMovies.putIfAbsent(
                credit.id,
                MovieSummary(credit.id, extractReleaseYear(credit.releaseDate), credit.voteAverage, credit.voteCount)
            )
        }
        crew.orEmpty().filter { it.id > 0 }.forEach { credit ->
            uniqueMovies.putIfAbsent(
                credit.id,
                MovieSummary(credit.id, extractReleaseYear(credit.releaseDate), credit.voteAverage, credit.voteCount)
            )
        }

        val values = uniqueMovies.values
        val rated = values.filter { it.voteCount >= MIN_VOTES_FOR_AVG && it.voteAverage > 0.0 }
        val avgRating = if (rated.isNotEmpty()) rated.map { it.voteAverage }.average() else null
        val years = values.mapNotNull { it.year }

        return PersonCareerStats(
            totalMovies = values.size,
            averageRating = avgRating,
            firstYear = years.minOrNull(),
            lastYear = years.maxOrNull()
        )
    }

    fun buildExternalLinks(
        externalIds: PersonExternalIds?,
        imdbIdFallback: String?,
        homepage: String?
    ): List<PersonExternalLink> {
        val links = mutableListOf<PersonExternalLink>()

        val imdbId = externalIds?.imdbId?.trim()?.takeIf(String::isNotEmpty)
            ?: imdbIdFallback?.trim()?.takeIf(String::isNotEmpty)
        if (imdbId != null) {
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.IMDB,
                    label = "IMDb",
                    url = "https://www.imdb.com/name/$imdbId/"
                )
            )
        }

        externalIds?.instagramId?.trim()?.trimStart('@')?.takeIf(String::isNotEmpty)?.let { handle ->
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.INSTAGRAM,
                    label = "Instagram",
                    url = "https://www.instagram.com/$handle/"
                )
            )
        }

        externalIds?.twitterId?.trim()?.trimStart('@')?.takeIf(String::isNotEmpty)?.let { handle ->
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.TWITTER,
                    label = "X",
                    url = "https://x.com/$handle"
                )
            )
        }

        externalIds?.facebookId?.trim()?.takeIf(String::isNotEmpty)?.let { handle ->
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.FACEBOOK,
                    label = "Facebook",
                    url = "https://www.facebook.com/$handle"
                )
            )
        }

        externalIds?.tiktokId?.trim()?.takeIf(String::isNotEmpty)?.let { rawHandle ->
            val normalized = if (rawHandle.startsWith("@")) rawHandle else "@$rawHandle"
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.TIKTOK,
                    label = "TikTok",
                    url = "https://www.tiktok.com/$normalized"
                )
            )
        }

        externalIds?.youtubeId?.trim()?.takeIf(String::isNotEmpty)?.let { handle ->
            val url = when {
                handle.startsWith("http://") || handle.startsWith("https://") -> handle
                handle.startsWith("@") -> "https://www.youtube.com/$handle"
                handle.startsWith("UC") -> "https://www.youtube.com/channel/$handle"
                else -> "https://www.youtube.com/@$handle"
            }
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.YOUTUBE,
                    label = "YouTube",
                    url = url
                )
            )
        }

        homepage?.trim()?.takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }?.let { url ->
            links.add(
                PersonExternalLink(
                    platform = SocialPlatform.WEBSITE,
                    label = "Website",
                    url = url
                )
            )
        }

        return links
    }

    fun filterCastCredits(
        cast: List<PersonCastCredit>,
        query: String
    ): List<PersonCastCredit> {
        val normalizedQuery = normalizeForSearch(query)
        if (normalizedQuery.isEmpty()) return cast
        return cast.filter { credit ->
            val fields = listOfNotNull(
                credit.title,
                credit.originalTitle,
                credit.character,
                extractReleaseYear(credit.releaseDate)?.toString()
            )
            fields.any { normalizeForSearch(it).contains(normalizedQuery) }
        }
    }

    fun filterCrewCredits(
        crew: List<PersonCrewCredit>,
        query: String
    ): List<PersonCrewCredit> {
        val normalizedQuery = normalizeForSearch(query)
        if (normalizedQuery.isEmpty()) return crew
        return crew.filter { credit ->
            val fields = listOfNotNull(
                credit.title,
                credit.originalTitle,
                credit.job,
                credit.department,
                extractReleaseYear(credit.releaseDate)?.toString()
            )
            fields.any { normalizeForSearch(it).contains(normalizedQuery) }
        }
    }

    private fun normalizeForSearch(text: String): String {
        val normalized = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
    }

    private fun parseIsoDate(dateStr: String?): LocalDate? {
        if (dateStr.isNullOrBlank()) return null
        return try {
            LocalDate.parse(dateStr.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: Exception) {
            null
        }
    }
}
