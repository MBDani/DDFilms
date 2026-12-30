package com.merino.ddfilms.api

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

    private val WIKIDATA_ID_REGEX = Regex("^Q\\d+$")
    private val IMDB_ID_REGEX = Regex("^nm\\d+$")

    private val mainHandler = Handler(Looper.getMainLooper())

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun fetchAwards(
        wikidataId: String?,
        imdbId: String?,
        languageCode: String,
        onResult: (List<PersonAward>) -> Unit
    ) {
        val cleanWikidataId = wikidataId?.trim()?.takeIf { WIKIDATA_ID_REGEX.matches(it) }
        val cleanImdbId = imdbId?.trim()?.takeIf { IMDB_ID_REGEX.matches(it) }

        val subjectPattern = when {
            cleanWikidataId != null -> "wd:$cleanWikidataId p:P166 ?stmt ."
            cleanImdbId != null -> "?person wdt:P345 \"$cleanImdbId\" . ?person p:P166 ?stmt ."
            else -> {
                mainHandler.post { onResult(emptyList()) }
                return
            }
        }

        val languages = if (languageCode.startsWith("es", ignoreCase = true)) {
            "es,en,mul"
        } else {
            "en,mul"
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
                    val awards = if (res.isSuccessful) {
                        try {
                            val body = res.body?.string().orEmpty()
                            if (body.isNotBlank()) PersonUtils.parseAndRankAwards(body) else emptyList()
                        } catch (_: Exception) {
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }
                    mainHandler.post { onResult(awards) }
                }
            }
        })
    }
}
