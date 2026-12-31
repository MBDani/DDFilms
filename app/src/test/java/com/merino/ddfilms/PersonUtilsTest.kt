package com.merino.ddfilms

import com.merino.ddfilms.model.PersonCastCredit
import com.merino.ddfilms.model.PersonCrewCredit
import com.merino.ddfilms.model.PersonExternalIds
import com.merino.ddfilms.utils.CareerRole
import com.merino.ddfilms.utils.FilmographySort
import com.merino.ddfilms.utils.PersonUtils
import com.merino.ddfilms.utils.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PersonUtilsTest {

    @Test
    fun calculateAge_livingActor_beforeAndAfterBirthday() {
        val birthday = "1984-05-11"
        assertEquals(41, PersonUtils.calculateAge(birthday, null, LocalDate.of(2026, 5, 10)))
        assertEquals(42, PersonUtils.calculateAge(birthday, null, LocalDate.of(2026, 5, 11)))
        assertEquals(42, PersonUtils.calculateAge(birthday, null, LocalDate.of(2026, 12, 30)))
    }

    @Test
    fun calculateAge_deceasedActor_andEdgeCases() {
        assertEquals(28, PersonUtils.calculateAge("1979-04-04", "2008-01-22", LocalDate.of(2026, 12, 30)))
        assertEquals(39, PersonUtils.calculateAge("1984-02-29", null, LocalDate.of(2024, 2, 28)))
        assertEquals(40, PersonUtils.calculateAge("1984-02-29", null, LocalDate.of(2024, 2, 29)))
        assertNull(PersonUtils.calculateAge(null, null))
        assertNull(PersonUtils.calculateAge("not-a-date", null))
        assertNull(PersonUtils.calculateAge("2000-01-01", "1990-01-01"))
    }

    @Test
    fun extractKnownForMovies_deduplicatesPrioritizesAndLimits() {
        val cast = listOf(
            PersonCastCredit(id = 1, title = "Hit A", character = "Lead", order = 0, popularity = 50.0, voteAverage = 8.5, voteCount = 10000, posterPath = "/a.jpg"),
            PersonCastCredit(id = 1, title = "Hit A", character = "Cameo", order = 10, popularity = 50.0, voteAverage = 8.5, voteCount = 10000, posterPath = "/a.jpg"),
            PersonCastCredit(id = 2, title = "Minor B", character = "Extra", order = 20, popularity = 2.0, voteAverage = 5.0, voteCount = 5),
            PersonCastCredit(id = 3, title = "Hit C", character = "Co-Star", order = 1, popularity = 40.0, voteAverage = 8.2, voteCount = 5000, posterPath = "/c.jpg"),
            PersonCastCredit(id = 4, title = "", originalTitle = "", character = "Blank")
        )

        val result = PersonUtils.extractKnownForMovies(cast, limit = 2)
        assertEquals(2, result.size)
        assertEquals(1, result[0].id)
        assertEquals("Lead / Cameo", result[0].character)
        assertEquals(3, result[1].id)
    }

    @Test
    fun deduplicateAndSortCast_mergesCharactersAndSorts() {
        val cast = listOf(
            PersonCastCredit(id = 10, title = "Old Classic", releaseDate = "1999-03-31", character = "Hero", voteAverage = 8.8, voteCount = 20000, popularity = 30.0),
            PersonCastCredit(id = 20, title = "New Movie", releaseDate = "2025-07-01", character = "Role 1", voteAverage = 7.0, voteCount = 500, popularity = 80.0),
            PersonCastCredit(id = 20, title = "New Movie", releaseDate = "2025-07-01", character = "Role 2", voteAverage = 7.0, voteCount = 500, popularity = 80.0),
            PersonCastCredit(id = 30, title = "Unrated Gem", releaseDate = null, character = "Ghost", voteAverage = 10.0, voteCount = 1, popularity = 5.0)
        )

        val byYear = PersonUtils.deduplicateAndSortCast(cast, FilmographySort.YEAR_DESC)
        assertEquals(listOf(20, 10, 30), byYear.map { it.id })
        assertEquals("Role 1 / Role 2", byYear[0].character)

        val byRating = PersonUtils.deduplicateAndSortCast(cast, FilmographySort.RATING_DESC)
        assertEquals(listOf(10, 20, 30), byRating.map { it.id })

        val byPopularity = PersonUtils.deduplicateAndSortCast(cast, FilmographySort.POPULARITY_DESC)
        assertEquals(listOf(20, 10, 30), byPopularity.map { it.id })
    }

    @Test
    fun deduplicateAndSortCrew_mergesJobsAndSorts() {
        val crew = listOf(
            PersonCrewCredit(id = 100, title = "Film X", releaseDate = "2022-01-01", job = "Director", voteAverage = 7.9, voteCount = 200, popularity = 20.0),
            PersonCrewCredit(id = 100, title = "Film X", releaseDate = "2022-01-01", job = "Writer", voteAverage = 7.9, voteCount = 200, popularity = 20.0),
            PersonCrewCredit(id = 101, title = "Film Y", releaseDate = "2024-05-01", job = "Producer", voteAverage = 6.5, voteCount = 100, popularity = 40.0)
        )

        val byYear = PersonUtils.deduplicateAndSortCrew(crew, FilmographySort.YEAR_DESC)
        assertEquals(listOf(101, 100), byYear.map { it.id })
        assertEquals("Director / Writer", byYear[1].job)

        val byRating = PersonUtils.deduplicateAndSortCrew(crew, FilmographySort.RATING_DESC)
        assertEquals(listOf(100, 101), byRating.map { it.id })
    }

    @Test
    fun computeCareerStats_countsUniqueMoviesAndIgnoresLowVoteRatings() {
        val cast = listOf(
            PersonCastCredit(id = 1, releaseDate = "2005-01-01", voteAverage = 8.0, voteCount = 100),
            PersonCastCredit(id = 2, releaseDate = "2020-06-01", voteAverage = 6.0, voteCount = 50),
            PersonCastCredit(id = 3, releaseDate = "2025-01-01", voteAverage = 10.0, voteCount = 3)
        )
        val crew = listOf(
            PersonCrewCredit(id = 2, releaseDate = "2020-06-01", voteAverage = 6.0, voteCount = 50),
            PersonCrewCredit(id = 4, releaseDate = "2026-03-01", voteAverage = 7.0, voteCount = 20)
        )

        val stats = PersonUtils.computeCareerStats(cast, crew)
        assertEquals(4, stats.totalMovies)
        assertEquals(3, stats.actedMoviesCount)
        assertEquals(0, stats.directedMoviesCount)
        assertEquals(2, stats.crewMoviesCount)
        assertEquals(2005, stats.firstYear)
        assertEquals(2026, stats.lastYear)
        assertNotNull(stats.averageRating)
        assertEquals(7.0, stats.averageRating!!, 0.001)
    }

    @Test
    fun extractCareerRoles_andDirectedCredits_andCareerSpan() {
        val cast = listOf(
            PersonCastCredit(id = 1, title = "Gran Torino", releaseDate = "2008-12-12"),
            PersonCastCredit(id = 2, title = "Million Dollar Baby", releaseDate = "2004-12-15")
        )
        val crew = listOf(
            PersonCrewCredit(id = 1, title = "Gran Torino", job = "Director", releaseDate = "2008-12-12"),
            PersonCrewCredit(id = 2, title = "Million Dollar Baby", job = "Director", releaseDate = "2004-12-15"),
            PersonCrewCredit(id = 2, title = "Million Dollar Baby", job = "Producer", releaseDate = "2004-12-15"),
            PersonCrewCredit(id = 3, title = "Unforgiven", job = "Producer", releaseDate = "1992-08-03"),
            PersonCrewCredit(id = 3, title = "Unforgiven", job = "Director", releaseDate = "1992-08-03")
        )

        val roles = PersonUtils.extractCareerRoles("Acting", cast, crew, maxRoles = 3)
        assertEquals(listOf(CareerRole.ACTING, CareerRole.DIRECTING, CareerRole.PRODUCING), roles)

        val directed = PersonUtils.extractDirectedCredits(crew, FilmographySort.YEAR_DESC)
        assertEquals(listOf(1, 2, 3), directed.map { it.id })

        val stats = PersonUtils.computeCareerStats(cast, crew)
        assertEquals(3, stats.totalMovies)
        assertEquals(2, stats.actedMoviesCount)
        assertEquals(3, stats.directedMoviesCount)
        assertEquals("1992–08", PersonUtils.formatCareerSpan(stats.firstYear, stats.lastYear))
        assertEquals("2024", PersonUtils.formatCareerSpan(2024, 2024))
        assertEquals("—", PersonUtils.formatCareerSpan(null, null))
    }

    @Test
    fun parseAndRankAwards_cleansRanksAndDeduplicates() {
        val sampleJson = """
            {
              "results": {
                "bindings": [
                  {
                    "awardLabel": {"value": "Medalla Nacional de las Artes"},
                    "year": {"value": "2010"}
                  },
                  {
                    "awardLabel": {"value": "Anexo:Globo de Oro al mejor director"},
                    "year": {"value": "2005"}
                  },
                  {
                    "awardLabel": {"value": "Óscar al mejor director"},
                    "year": {"value": "2005"},
                    "workLabel": {"value": "Million Dollar Baby"},
                    "tmdbMovieId": {"value": "70"}
                  },
                  {
                    "awardLabel": {"value": "Óscar al mejor director"},
                    "year": {"value": "2005"},
                    "workLabel": {"value": "Million Dollar Baby"},
                    "tmdbMovieId": {"value": "70"}
                  },
                  {
                    "awardLabel": {"value": "Óscar a la mejor película"},
                    "year": {"value": "1993"},
                    "workLabel": {"value": "Q104137"}
                  }
                ]
              }
            }
        """.trimIndent()

        val awards = PersonUtils.parseAndRankAwards(sampleJson)
        assertEquals(4, awards.size)
        // Oscars first, sorted by year desc
        assertTrue(awards[0].isOscar)
        assertEquals(2005, awards[0].year)
        assertEquals("Million Dollar Baby", awards[0].workTitle)
        assertEquals(70, awards[0].workTmdbId)
        assertTrue(awards[1].isOscar)
        assertEquals(1993, awards[1].year)
        assertNull(awards[1].workTitle) // raw QID stripped
        // Major award next, "Anexo:" stripped
        assertTrue(awards[2].isMajorAward)
        assertEquals("Globo de Oro al mejor director", awards[2].title)
        // Other award last
        assertEquals("Medalla Nacional de las Artes", awards[3].title)
    }

    @Test
    fun localizeAwardWorkTitles_usesTmdbIdAndOriginalTitleFallback() {
        val awards = listOf(
            PersonUtils.parseAndRankAwards(
                """{"results":{"bindings":[{"awardLabel":{"value":"Óscar al mejor actor"},"year":{"value":"2016"},"workLabel":{"value":"The Revenant"},"tmdbMovieId":{"value":"281957"}}]}}"""
            ).first(),
            PersonUtils.parseAndRankAwards(
                """{"results":{"bindings":[{"awardLabel":{"value":"Óscar al mejor director"},"year":{"value":"1993"},"workLabel":{"value":"Unforgiven"}}]}}"""
            ).first(),
            PersonUtils.parseAndRankAwards(
                """{"results":{"bindings":[{"awardLabel":{"value":"Premio Honorífico"},"year":{"value":"2000"}}]}}"""
            ).first()
        )
        val cast = listOf(
            PersonCastCredit(id = 281957, title = "El renacido", originalTitle = "The Revenant")
        )
        val crew = listOf(
            PersonCrewCredit(id = 33, title = "Sin perdón", originalTitle = "Unforgiven", job = "Director")
        )

        val localized = PersonUtils.localizeAwardWorkTitles(awards, cast, crew)
        assertEquals("El renacido", localized[0].workTitle)
        assertEquals("Sin perdón", localized[1].workTitle)
        assertNull(localized[2].workTitle)
    }

    @Test
    fun buildExternalLinks_handlesFallbackTiktokAndHomepageValidation() {
        val externalIds = PersonExternalIds(
            imdbId = null,
            instagramId = "@actor_ig",
            twitterId = "actor_x",
            facebookId = "actor.fb",
            tiktokId = "actor_tt",
            youtubeId = "UC12345"
        )

        val links = PersonUtils.buildExternalLinks(
            externalIds = externalIds,
            imdbIdFallback = "nm0000158",
            homepage = "https://example.com"
        )

        assertEquals(
            listOf(
                SocialPlatform.IMDB,
                SocialPlatform.INSTAGRAM,
                SocialPlatform.TWITTER,
                SocialPlatform.FACEBOOK,
                SocialPlatform.TIKTOK,
                SocialPlatform.YOUTUBE,
                SocialPlatform.WEBSITE
            ),
            links.map { it.platform }
        )
        assertEquals("https://www.imdb.com/name/nm0000158/", links.first { it.platform == SocialPlatform.IMDB }.url)
        assertEquals("https://www.instagram.com/actor_ig/", links.first { it.platform == SocialPlatform.INSTAGRAM }.url)
        assertEquals("https://www.tiktok.com/@actor_tt", links.first { it.platform == SocialPlatform.TIKTOK }.url)
        assertEquals("https://www.youtube.com/channel/UC12345", links.first { it.platform == SocialPlatform.YOUTUBE }.url)

        val invalidHomepageLinks = PersonUtils.buildExternalLinks(
            externalIds = null,
            imdbIdFallback = null,
            homepage = "javascript:alert(1)"
        )
        assertTrue(invalidHomepageLinks.isEmpty())
    }

    @Test
    fun filterCastCredits_matchesTitleOriginalTitleCharacterAndYearAccentInsensitive() {
        val cast = listOf(
            PersonCastCredit(id = 1, title = "El Padrino", originalTitle = "The Godfather", character = "Michael Corleone", releaseDate = "1972-03-24"),
            PersonCastCredit(id = 2, title = "El Último Samurái", originalTitle = "The Last Samurai", character = "Nathan Algren", releaseDate = "2003-12-05"),
            PersonCastCredit(id = 3, title = "Origen", originalTitle = "Inception", character = "Dom Cobb", releaseDate = "2010-07-16")
        )

        assertEquals(3, PersonUtils.filterCastCredits(cast, "   ").size)
        assertEquals(listOf(1), PersonUtils.filterCastCredits(cast, "godfather").map { it.id })
        assertEquals(listOf(1), PersonUtils.filterCastCredits(cast, "CORLEONE").map { it.id })
        assertEquals(listOf(2), PersonUtils.filterCastCredits(cast, "ultimo samurai").map { it.id })
        assertEquals(listOf(3), PersonUtils.filterCastCredits(cast, "2010").map { it.id })
        assertTrue(PersonUtils.filterCastCredits(cast, "Matrix").isEmpty())
    }

    @Test
    fun filterCrewCredits_matchesTitleOriginalTitleJobDepartmentAndYear() {
        val crew = listOf(
            PersonCrewCredit(id = 10, title = "Dune: Parte Dos", originalTitle = "Dune: Part Two", job = "Guión", department = "Writing", releaseDate = "2024-03-01"),
            PersonCrewCredit(id = 20, title = "Interstellar", originalTitle = "Interstellar", job = "Director", department = "Directing", releaseDate = "2014-11-07")
        )

        assertEquals(2, PersonUtils.filterCrewCredits(crew, "").size)
        assertEquals(listOf(10), PersonUtils.filterCrewCredits(crew, "guion").map { it.id })
        assertEquals(listOf(10), PersonUtils.filterCrewCredits(crew, "part two").map { it.id })
        assertEquals(listOf(20), PersonUtils.filterCrewCredits(crew, "directing").map { it.id })
        assertEquals(listOf(20), PersonUtils.filterCrewCredits(crew, "2014").map { it.id })
        assertTrue(PersonUtils.filterCrewCredits(crew, "Avatar").isEmpty())
    }

    @Test
    fun parseAndRankAwards_marksHonoraryCareerAwardsAndDropsGenericSameYearDuplicates() {
        val tomCruiseSampleJson = """
            {
              "results": {
                "bindings": [
                  {
                    "awardLabel": {"value": "Óscar honorífico"},
                    "year": {"value": "2025"}
                  },
                  {
                    "awardLabel": {"value": "Palma de Honor"},
                    "year": {"value": "2022"}
                  },
                  {
                    "awardLabel": {"value": "Globo de Oro al mejor actor - Drama"},
                    "year": {"value": "1990"},
                    "workLabel": {"value": "Nacido el 4 de julio"},
                    "tmdbMovieId": {"value": "2604"}
                  },
                  {
                    "awardLabel": {"value": "Premios Globo de Oro"},
                    "year": {"value": "1990"}
                  }
                ]
              }
            }
        """.trimIndent()

        val awards = PersonUtils.parseAndRankAwards(tomCruiseSampleJson)
        assertEquals(3, awards.size)

        val oscarHonorary = awards.first { it.title == "Óscar honorífico" }
        assertTrue(oscarHonorary.isOscar)
        assertTrue(oscarHonorary.isCareerAward)
        assertNull(oscarHonorary.workTitle)

        val palma = awards.first { it.title == "Palma de Honor" }
        assertTrue(palma.isCareerAward)

        val goldenGlobe = awards.first { it.title == "Globo de Oro al mejor actor - Drama" }
        assertEquals(false, goldenGlobe.isCareerAward)
        assertEquals("Nacido el 4 de julio", goldenGlobe.workTitle)
    }
}
