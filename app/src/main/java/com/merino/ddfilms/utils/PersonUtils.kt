package com.merino.ddfilms.utils

import com.google.gson.JsonParser
import com.merino.ddfilms.model.PersonAward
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

enum class CareerRole {
    ACTING,
    DIRECTING,
    WRITING,
    PRODUCING,
    CINEMATOGRAPHY,
    COMPOSING,
    EDITING,
    OTHER
}

data class PersonCareerStats(
    val totalMovies: Int,
    val actedMoviesCount: Int,
    val directedMoviesCount: Int,
    val crewMoviesCount: Int,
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

    fun extractDirectedCredits(
        crew: List<PersonCrewCredit>?,
        sortBy: FilmographySort
    ): List<PersonCrewCredit> {
        val directed = crew.orEmpty().filter { it.job.equals("Director", ignoreCase = true) }
        return deduplicateAndSortCrew(directed, sortBy)
    }

    fun extractCareerRoles(
        knownForDepartment: String?,
        cast: List<PersonCastCredit>?,
        crew: List<PersonCrewCredit>?,
        maxRoles: Int = 3
    ): List<CareerRole> {
        if (maxRoles <= 0) return emptyList()

        val actedCount = cast.orEmpty().filter { it.id > 0 }.map { it.id }.distinct().size
        val crewValid = crew.orEmpty().filter { it.id > 0 }
        val directedCount = crewValid
            .filter { it.job.equals("Director", ignoreCase = true) }
            .map { it.id }.distinct().size
        val writtenCount = crewValid
            .filter {
                it.department.equals("Writing", ignoreCase = true) ||
                    it.job.equals("Writer", ignoreCase = true) ||
                    it.job.equals("Screenplay", ignoreCase = true) ||
                    it.job.equals("Story", ignoreCase = true)
            }
            .map { it.id }.distinct().size
        val producedCount = crewValid
            .filter { it.job.equals("Producer", ignoreCase = true) }
            .map { it.id }.distinct().size

        val primaryRole = mapDepartmentToRole(knownForDepartment)

        val candidates = mutableListOf<Pair<CareerRole, Int>>()
        if (actedCount > 0) candidates.add(CareerRole.ACTING to actedCount)
        if (directedCount > 0) candidates.add(CareerRole.DIRECTING to directedCount)
        if (writtenCount >= 2 || (primaryRole == CareerRole.WRITING && writtenCount > 0)) {
            candidates.add(CareerRole.WRITING to writtenCount)
        }
        if (producedCount >= 2 || (primaryRole == CareerRole.PRODUCING && producedCount > 0)) {
            candidates.add(CareerRole.PRODUCING to producedCount)
        }

        val ordered = mutableListOf<CareerRole>()
        if (primaryRole != null && primaryRole != CareerRole.OTHER) {
            ordered.add(primaryRole)
        }
        candidates
            .sortedByDescending { it.second }
            .map { it.first }
            .forEach { role ->
                if (!ordered.contains(role)) ordered.add(role)
            }

        if (ordered.isEmpty() && primaryRole != null) {
            ordered.add(primaryRole)
        }

        return ordered.take(maxRoles)
    }

    private fun mapDepartmentToRole(department: String?): CareerRole? {
        return when (department?.trim()?.lowercase(Locale.ROOT)) {
            "acting" -> CareerRole.ACTING
            "directing" -> CareerRole.DIRECTING
            "writing" -> CareerRole.WRITING
            "production" -> CareerRole.PRODUCING
            "camera" -> CareerRole.CINEMATOGRAPHY
            "sound" -> CareerRole.COMPOSING
            "editing" -> CareerRole.EDITING
            null, "" -> null
            else -> CareerRole.OTHER
        }
    }

    fun formatCareerSpan(firstYear: Int?, lastYear: Int?): String {
        return when {
            firstYear != null && lastYear != null && firstYear != lastYear ->
                "$firstYear–${lastYear.toString().takeLast(2)}"
            firstYear != null -> firstYear.toString()
            else -> "—"
        }
    }

    fun computeCareerStats(
        cast: List<PersonCastCredit>?,
        crew: List<PersonCrewCredit>?
    ): PersonCareerStats {
        data class MovieSummary(val id: Int, val year: Int?, val voteAverage: Double, val voteCount: Int)

        val validCast = cast.orEmpty().filter { it.id > 0 }
        val validCrew = crew.orEmpty().filter { it.id > 0 }

        val actedMoviesCount = validCast.map { it.id }.distinct().size
        val directedMoviesCount = validCrew
            .filter { it.job.equals("Director", ignoreCase = true) }
            .map { it.id }.distinct().size
        val crewMoviesCount = validCrew.map { it.id }.distinct().size

        val uniqueMovies = LinkedHashMap<Int, MovieSummary>()
        validCast.forEach { credit ->
            uniqueMovies.putIfAbsent(
                credit.id,
                MovieSummary(credit.id, extractReleaseYear(credit.releaseDate), credit.voteAverage, credit.voteCount)
            )
        }
        validCrew.forEach { credit ->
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
            actedMoviesCount = actedMoviesCount,
            directedMoviesCount = directedMoviesCount,
            crewMoviesCount = crewMoviesCount,
            averageRating = avgRating,
            firstYear = years.minOrNull(),
            lastYear = years.maxOrNull()
        )
    }

    fun parseAndRankAwards(sparqlJson: String): List<PersonAward> {
        val rawQidRegex = Regex("^Q\\d+$")
        val prefixRegex = Regex("^(anexo:|list of\\s+)", RegexOption.IGNORE_CASE)
        val majorKeywords = listOf(
            "golden globe", "globo de oro", "bafta", "emmy", "goya",
            "palme d'or", "palma de oro", "golden lion", "leon de oro",
            "golden bear", "oso de oro", "cesar", "screen actors guild",
            "sindicato de actores", "critics choice", "critics' choice",
            "tony award", "irving thalberg", "irving g. thalberg",
            "kennedy center", "venice", "venecia", "cannes", "independent spirit"
        )

        // Honorary / lifetime honours are given for a whole career, never for a single film.
        val careerKeywords = listOf(
            "honorific", "honorary", "honorifico", "honorario", "de honor", "d'honneur",
            "lifetime", "trayectoria", "toda una vida", "carrera", "thalberg",
            "kennedy center", "cecil b", "hersholt", "career", "achievement",
            "orden ", "order of ", "medalla", "medal", "legion de honor", "legion d'honneur",
            "salon de la fama", "hall of fame", "paseo de la fama", "walk of fame"
        )

        val root = try {
            JsonParser.parseString(sparqlJson).asJsonObject
        } catch (_: Exception) {
            return emptyList()
        }

        val bindings = root.getAsJsonObject("results")?.getAsJsonArray("bindings") ?: return emptyList()
        val seenKeys = mutableSetOf<String>()
        val awards = mutableListOf<PersonAward>()

        for (element in bindings) {
            val obj = element.asJsonObject
            val rawAward = obj.getAsJsonObject("awardLabel")?.get("value")?.asString?.trim() ?: continue
            if (rawAward.isEmpty() || rawQidRegex.matches(rawAward)) continue

            val cleanedTitle = rawAward
                .replace(prefixRegex, "")
                .trim()
                .replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
                }
            if (cleanedTitle.isEmpty() || rawQidRegex.matches(cleanedTitle)) continue

            val year = obj.getAsJsonObject("year")?.get("value")?.asString?.toIntOrNull()
            val rawWork = obj.getAsJsonObject("workLabel")?.get("value")?.asString?.trim()
            val workTitle = rawWork?.takeIf { it.isNotEmpty() && !rawQidRegex.matches(it) }
            val workTmdbId = obj.getAsJsonObject("tmdbMovieId")?.get("value")?.asString?.toIntOrNull()

            val normalizedTitle = normalizeForSearch(cleanedTitle)
            val normalizedWork = workTitle?.let { normalizeForSearch(it) }.orEmpty()
            val dedupeKey = "$normalizedTitle|${year ?: ""}|$normalizedWork"
            if (!seenKeys.add(dedupeKey)) continue

            val isOscar = normalizedTitle.contains("oscar") || normalizedTitle.contains("academy award")
            val isMajor = isOscar || majorKeywords.any { normalizedTitle.contains(it) }
            val isCareer = careerKeywords.any { normalizedTitle.contains(it) }

            awards.add(
                PersonAward(
                    title = cleanedTitle,
                    year = year,
                    workTitle = workTitle,
                    workTmdbId = workTmdbId,
                    isOscar = isOscar,
                    isMajorAward = isMajor,
                    isCareerAward = isCareer
                )
            )
        }

        // Drop redundant generic umbrella entries (e.g. "Premios Globo de Oro" with no work)
        // when a more specific award from the same family exists in the same year.
        val filtered = awards.filter { award ->
            if (award.workTitle != null || award.isCareerAward || award.year == null) {
                true
            } else {
                val core = extractCoreAwardFamily(normalizeForSearch(award.title))
                if (core.length < 4) {
                    true
                } else {
                    val normAward = normalizeForSearch(award.title)
                    awards.none { other ->
                        other !== award &&
                            other.year == award.year &&
                            normalizeForSearch(other.title).let { otherNorm ->
                                otherNorm.length > normAward.length && otherNorm.contains(core)
                            }
                    }
                }
            }
        }

        return filtered.sortedWith(
            compareByDescending<PersonAward> { it.isOscar }
                .thenByDescending { it.isMajorAward }
                .thenByDescending { it.year ?: Int.MIN_VALUE }
                .thenBy { normalizeForSearch(it.title) }
        )
    }

    private fun extractCoreAwardFamily(normalizedTitle: String): String {
        return normalizedTitle
            .replace(Regex("^(premios|premio)\\s+"), "")
            .replace(Regex("\\s+(awards|award)$"), "")
            .trim()
    }

    fun localizeAwardWorkTitles(
        awards: List<PersonAward>,
        cast: List<PersonCastCredit>?,
        crew: List<PersonCrewCredit>?
    ): List<PersonAward> {
        if (awards.isEmpty()) return awards
        val titleByTmdbId = HashMap<Int, String>()
        val titleByNormalizedOriginal = HashMap<String, String>()

        cast.orEmpty().forEach { credit ->
            val localizedTitle = credit.title?.trim()?.takeIf(String::isNotEmpty) ?: return@forEach
            if (credit.id > 0) titleByTmdbId.putIfAbsent(credit.id, localizedTitle)
            credit.originalTitle?.trim()?.takeIf(String::isNotEmpty)?.let { orig ->
                titleByNormalizedOriginal.putIfAbsent(normalizeForSearch(orig), localizedTitle)
            }
        }
        crew.orEmpty().forEach { credit ->
            val localizedTitle = credit.title?.trim()?.takeIf(String::isNotEmpty) ?: return@forEach
            if (credit.id > 0) titleByTmdbId.putIfAbsent(credit.id, localizedTitle)
            credit.originalTitle?.trim()?.takeIf(String::isNotEmpty)?.let { orig ->
                titleByNormalizedOriginal.putIfAbsent(normalizeForSearch(orig), localizedTitle)
            }
        }

        return awards.map { award ->
            val resolved = award.workTmdbId?.let { titleByTmdbId[it] }
                ?: award.workTitle?.let { titleByNormalizedOriginal[normalizeForSearch(it)] }
            if (!resolved.isNullOrBlank() && resolved != award.workTitle) {
                award.copy(workTitle = resolved)
            } else {
                award
            }
        }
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
