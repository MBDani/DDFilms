package com.merino.ddfilms.notifications

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object PushNotificationClient {

    private const val TAG = "PushNotificationClient"
    private const val REMOTE_CONFIG_KEY = "NOTIFICATION_WORKER_URL"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Envía una solicitud de notificación push al Cloudflare Worker.
     * No bloquea ni hace fallar la operación principal si la red o la configuración fallan.
     */
    fun sendNotification(payload: Map<String, Any?>) {
        val currentUser = FirebaseAuth.getInstance().currentUser ?: return

        resolveWorkerUrl { workerUrl ->
            if (workerUrl.isNullOrBlank()) {
                Log.w(TAG, "NOTIFICATION_WORKER_URL no configurada en Remote Config; se omite el envío push.")
                return@resolveWorkerUrl
            }

            currentUser.getIdToken(false)
                .addOnSuccessListener { tokenResult ->
                    val idToken = tokenResult.token
                    if (idToken.isNullOrBlank()) {
                        Log.w(TAG, "No se pudo obtener el Firebase ID Token.")
                        return@addOnSuccessListener
                    }

                    val jsonBody = buildJsonBody(payload)
                    val request = Request.Builder()
                        .url(workerUrl)
                        .addHeader("Authorization", "Bearer $idToken")
                        .addHeader("Content-Type", "application/json")
                        .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                        .build()

                    httpClient.newCall(request).enqueue(object : Callback {
                        override fun onFailure(call: Call, e: IOException) {
                            Log.w(TAG, "Error de red al enviar notificación al Worker: ${e.message}")
                        }

                        override fun onResponse(call: Call, response: Response) {
                            response.use { res ->
                                if (!res.isSuccessful) {
                                    Log.w(TAG, "Worker devolvió HTTP ${res.code}: ${res.body?.string()}")
                                } else {
                                    Log.d(TAG, "Notificación enviada vía Worker: ${res.body?.string()}")
                                }
                            }
                        }
                    })
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Error al obtener Firebase ID Token: ${e.message}")
                }
        }
    }

    private fun resolveWorkerUrl(callback: (String?) -> Unit) {
        val remoteConfig = FirebaseRemoteConfig.getInstance()
        val cached = try {
            normalizeWorkerUrl(remoteConfig.getString(REMOTE_CONFIG_KEY))
        } catch (_: Exception) {
            null
        }
        if (cached != null) {
            callback(cached)
            return
        }

        remoteConfig.fetchAndActivate()
            .addOnCompleteListener {
                val url = try {
                    normalizeWorkerUrl(remoteConfig.getString(REMOTE_CONFIG_KEY))
                } catch (_: Exception) {
                    null
                }
                callback(url)
            }
    }

    internal fun normalizeWorkerUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return null
        return if (trimmed.endsWith("/notify") || trimmed.endsWith("/")) {
            trimmed
        } else {
            "$trimmed/notify"
        }
    }

    internal fun buildJsonBody(payload: Map<String, Any?>): String {
        val json = JSONObject()
        for ((key, value) in payload) {
            when (value) {
                null -> Unit
                is List<*> -> {
                    val array = JSONArray()
                    value.filterNotNull().forEach { array.put(it.toString()) }
                    json.put(key, array)
                }
                else -> json.put(key, value)
            }
        }
        return json.toString()
    }
}
