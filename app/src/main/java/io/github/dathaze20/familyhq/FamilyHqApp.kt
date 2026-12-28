package io.github.dathaze20.familyhq

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

/**
 * Starts Firebase from the values build.gradle.kts read out of google-services.json.
 * Without them the app still opens and explains what is missing instead of crashing.
 */
class FamilyHqApp : Application() {

    override fun onCreate() {
        super.onCreate()
        firebaseReady = startFirebase()
    }

    private fun startFirebase(): Boolean {
        if (BuildConfig.FIREBASE_PROJECT_ID.isBlank() || BuildConfig.FIREBASE_APP_ID.isBlank()) return false
        return try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApiKey(BuildConfig.FIREBASE_API_KEY)
                    .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                    .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                    .build()
                FirebaseApp.initializeApp(this, options)
            }
            // Check for jobs waiting for approval now and then, even with the app closed.
            runCatching { JobAlerts.schedule(this) }
            true
        } catch (e: Exception) {
            Log.e("FamilyHqApp", "Firebase failed to start", e)
            false
        }
    }

    companion object {
        var firebaseReady: Boolean = false
            private set
    }
}
