package com.merino.ddfilms.api

import com.merino.ddfilms.configuration.ApiKeyManager
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object TMDBClient {
    private const val BASE_URL = "https://api.themoviedb.org/3/"
    @Volatile
    private var retrofit: Retrofit? = null
    @Volatile
    private var currentApiKey: String = ""

    @JvmStatic
    @Synchronized
    fun getClient(apiKey: String): Retrofit {
        if (apiKey.isNotBlank()) {
            currentApiKey = apiKey
        }
        if (retrofit == null) {
            val client = OkHttpClient.Builder().addInterceptor { chain ->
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
            }.build()

            retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
        return retrofit!!
    }
}
