package com.merino.ddfilms.configuration

import com.merino.ddfilms.api.FirebaseManager
import com.merino.ddfilms.utils.TaskCompletionCallback

class ApiKeyManager private constructor() {

    @Volatile
    private var _apiKey: String? = null

    val apiKey: String?
        get() {
            val current = _apiKey
            if (!current.isNullOrBlank()) {
                return current
            }
            val cached = firebaseManager.getCachedTmdbApiKey()
            if (!cached.isNullOrBlank()) {
                _apiKey = cached
                isApiKeyFetched = true
                return cached
            }
            return null
        }

    @Volatile
    private var isApiKeyFetched = false
    private var isFetching = false
    private val pendingCallbacks = mutableListOf<TaskCompletionCallback<String>>()
    private val firebaseManager = FirebaseManager()

    fun fetchApiKey(callback: TaskCompletionCallback<String>) {
        val currentKey = apiKey
        if (!currentKey.isNullOrBlank()) {
            callback.onComplete(currentKey, null)
            return
        }

        val shouldStartFetch = synchronized(this) {
            pendingCallbacks.add(callback)
            if (isFetching) {
                false
            } else {
                isFetching = true
                true
            }
        }

        if (!shouldStartFetch) return

        firebaseManager.getTmdbApiKey { result, error ->
            val callbacksToNotify: List<TaskCompletionCallback<String>>
            val validKey = result?.takeIf { it.isNotBlank() }

            synchronized(this) {
                if (error == null && validKey != null) {
                    _apiKey = validKey
                    isApiKeyFetched = true
                }
                isFetching = false
                callbacksToNotify = pendingCallbacks.toList()
                pendingCallbacks.clear()
            }

            if (error == null && validKey != null) {
                callbacksToNotify.forEach { it.onComplete(validKey, null) }
            } else {
                val finalError = error ?: Exception("TMDB_API_KEY está vacía")
                callbacksToNotify.forEach { it.onComplete(null, finalError) }
            }
        }
    }

    companion object {
        @Volatile
        private var instance: ApiKeyManager? = null

        @JvmStatic
        @Synchronized
        fun getInstance(): ApiKeyManager {
            if (instance == null) {
                instance = ApiKeyManager()
            }
            return instance!!
        }
    }
}
