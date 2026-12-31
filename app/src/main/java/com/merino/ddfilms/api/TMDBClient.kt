package com.merino.ddfilms.api

import android.content.Context
import com.merino.ddfilms.configuration.ApiKeyManager
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File

object TMDBClient {
    private const val BASE_URL = "https://api.themoviedb.org/3/"
    private const val HTTP_CACHE_SIZE_BYTES = 20L * 1024L * 1024L // 20 MB

    @Volatile
    private var retrofit: Retrofit? = null
    @Volatile
    private var currentApiKey: String = ""
    @Volatile
    private var cacheDir: File? = null

    @JvmStatic
    @Synchronized
    fun initCache(context: Context) {
        if (cacheDir == null) {
            cacheDir = File(context.applicationContext.cacheDir, "tmdb_http_cache")
            retrofit = null
        }
    }

    @JvmStatic
    @Synchronized
    fun getClient(apiKey: String): Retrofit {
        if (apiKey.isNotBlank()) {
            currentApiKey = apiKey
        }
        if (retrofit == null) {
            val clientBuilder = OkHttpClient.Builder().addInterceptor { chain ->
                val original = chain.request()
                val resolvedKey = ApiKeyManager.getInstance().apiKey?.takeIf { it.isNotBlank() }
                    ?: currentApiKey
                val requestBuilder = original.newBuilder()
                    .header("Content-Type", "application/json")
                    .header("accept", "application/json")
                    .method(original.method, original.body)

                if (resolvedKey.isNotBlank()) {
                    requestBuilder.header("Authorization", "Bearer $resolvedKey")
                }

                chain.proceed(requestBuilder.build())
            }

            cacheDir?.let { dir ->
                clientBuilder.cache(Cache(dir, HTTP_CACHE_SIZE_BYTES))
            }

            retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(clientBuilder.build())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!
    }
}
