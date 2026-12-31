package com.merino.ddfilms.api

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.merino.ddfilms.model.PersonAward
import com.merino.ddfilms.utils.PersonUtils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

object WikidataAwardsClient {

    private const val SPARQL_ENDPOINT = "https://query.wikidata.org/sparql"
    private const val USER_AGENT = "DDFilmsAndroidApp/1.0 (https://github.com/MBDani/DDFilms)"
    private const val PREFS_NAME = "wikidata_awards_cache"
    private const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000

    private val WIKIDATA_ID_REGEX = Regex("^Q\\d+$")
    private val IMDB_ID_REGEX = Regex("^nm\\d+$")

    private val mainHandler = Handler(Looper.getMainLooper())

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Opens the TLS connection to Wikidata in advance so the real query skips the handshake.
     */
    fun warmUp() {
        val request = Request.Builder()
            .url("https://query.wikidata.org/")
            .header("User-Agent", USER_AGENT)
            .head()
            .build()
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {}
            override fun onResponse(call: Call, response: Response) {
                response.close()
            }
        })
    }

    /**
     * Fastest path: looks the person up through the TMDB person id (Wikidata property P4985),
     * so it can start in parallel with the TMDB request instead of waiting for it.
     */
    fun fetchAwardsByTmdbPersonId(
        context: Context,
        tmdbPersonId: Int,
        languageCode: String,
        onResult: (List<PersonAward>) -> Unit
    ) {
        if (tmdbPersonId <= 0) {
            mainHandler.post { onResult(emptyList()) }
            return
        }
        execute(
            context = context,
            cacheId = "tmdb_$tmdbPersonId",
            subjectPattern = "?person wdt:P4985 \"$tmdbPersonId\" . ?person p:P166 ?stmt .",
            languageCode = languageCode,
            onResult = onResult
        )
    }

    /**
     * Fallback path using the Wikidata Q-id or IMDb id returned by TMDB external_ids.
     */
    fun fetchAwards(
        context: Context,
        wikidataId: String?,
        imdbId: String?,
        languageCode: String,
        onResult: (List<PersonAward>) -> Unit
    ) {
        val cleanWikidataId = wikidataId?.trim()?.takeIf { WIKIDATA_ID_REGEX.matches(it) }
        val cleanImdbId = imdbId?.trim()?.takeIf { IMDB_ID_REGEX.matches(it) }

        val (cacheId, subjectPattern) = when {
            cleanWikidataId != null -> "wd_$cleanWikidataId" to "wd:$cleanWikidataId p:P166 ?stmt ."
            cleanImdbId != null -> "imdb_$cleanImdbId" to "?person wdt:P345 \"$cleanImdbId\" . ?person p:P166 ?stmt ."
            else -> {
                mainHandler.post { onResult(emptyList()) }
                return
            }
        }
        execute(context, cacheId, subjectPattern, languageCode, onResult)
    }

    private fun execute(
        context: Context,
        cacheId: String,
        subjectPattern: String,
        languageCode: String,
        onResult: (List<PersonAward>) -> Unit
    ) {
        val languages = if (languageCode.startsWith("es", ignoreCase = true)) "es,en,mul" else "en,mul"
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cacheKey = "${cacheId}_${languages.substringBefore(',')}"

        // Disk cache: awards almost never change, so reuse them for a week.
        val cachedJson = prefs.getString("json_$cacheKey", null)
        val cachedAt = prefs.getLong("time_$cacheKey", 0L)
        if (cachedJson != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) {
            Thread {
                val awards = try {
                    PersonUtils.parseAndRankAwards(cachedJson)
                } catch (_: Exception) {
                    emptyList()
                }
                mainHandler.post { onResult(awards) }
            }.start()
            return
        }

        val query = """
            SELECT ?awardLabel ?year ?workLabel ?tmdbMovieId WHERE {
              $subjectPattern
              FILTER NOT EXISTS { ?stmt wikibase:rank wikibase:DeprecatedRank }
              ?stmt ps:P166 ?award .
              OPTIONAL { ?stmt pq:P585 ?date . BIND(YEAR(?date) AS ?year) }
              OPTIONAL {
                ?stmt pq:P1686 ?work .
                OPTIONAL { ?work wdt:P4947 ?tmdbMovieId . }
              }
              SERVICE wikibase:label { bd:serviceParam wikibase:language "$languages" . }
            }
            ORDER BY DESC(?year)
            LIMIT 80
        """.trimIndent()

        val url = SPARQL_ENDPOINT.toHttpUrl().newBuilder()
            .addQueryParameter("format", "json")
            .addQueryParameter("query", query)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/sparql-results+json")
            .get()
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                mainHandler.post { onResult(emptyList()) }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    var awards: List<PersonAward> = emptyList()
                    if (res.isSuccessful) {
                        try {
                            val body = res.body?.string().orEmpty()
                            if (body.isNotBlank()) {
                                awards = PersonUtils.parseAndRankAwards(body)
                                prefs.edit()
                                    .putString("json_$cacheKey", body)
                                    .putLong("time_$cacheKey", System.currentTimeMillis())
                                    .apply()
                            }
                        } catch (_: Exception) {
                            awards = emptyList()
                        }
                    }
                    mainHandler.post { onResult(awards) }
                }
            }
        })
    }
}
