package com.merino.ddfilms.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.merino.ddfilms.R
import com.merino.ddfilms.api.TMDBClient
import com.merino.ddfilms.api.TMDBService
import com.merino.ddfilms.configuration.ApiKeyManager
import com.merino.ddfilms.ui.auth.LoginActivity
import com.merino.ddfilms.utils.PreferencesSanitizer
import com.merino.ddfilms.utils.TaskCompletionCallback
import com.merino.ddfilms.utils.Utils.showMessage

class LauncherActivity : AppCompatActivity() {

    private lateinit var mAuth: FirebaseAuth
    private var numReintentos = 0
    private var tmdbService: TMDBService? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        mAuth = FirebaseAuth.getInstance()
        val preferences = getSharedPreferences("Preferences", MODE_PRIVATE)
        PreferencesSanitizer.purgeLegacyData(preferences)

        getTMDBApiKey { _, _ ->
            navigateBasedOnSession()
        }
    }

    private fun getTMDBApiKey(callback: TaskCompletionCallback<Boolean>) {
        ApiKeyManager.getInstance().fetchApiKey { result, error ->
            if (error != null) {
                showMessage(this, getString(R.string.error_getting_api_key, error.message))
                numReintentos++
                if (numReintentos < 3) {
                    getTMDBApiKey(callback)
                } else {
                    callback.onComplete(false, error)
                }
            } else {
                tmdbService = TMDBClient.getClient(result!!).create(TMDBService::class.java)
                callback.onComplete(true, null)
            }
        }
    }

    private fun navigateBasedOnSession() {
        if (mAuth.currentUser != null) {
            navigateToMainActivity()
        } else {
            navigateToLoginActivity()
        }
    }

    private fun navigateToMainActivity() {
        val i = Intent(applicationContext, MainActivity::class.java)
        startActivity(i)
        finish()
    }

    private fun navigateToLoginActivity() {
        val i = Intent(applicationContext, LoginActivity::class.java)
        startActivity(i)
        finish()
    }
}
