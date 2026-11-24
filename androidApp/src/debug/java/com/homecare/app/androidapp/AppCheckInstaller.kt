package com.homecare.app.androidapp

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.initialize

/**
 * Debug builds: App Check debug provider.
 *
 * On first launch, logcat prints:
 *   D DebugAppCheckProvider: Enter this debug secret into the allow list in the Firebase Console for your project: <token>
 * Register it in Firebase console > Security > App Check > Apps > ⋮ > Manage debug tokens.
 */
object AppCheckInstaller {
    fun install(context: Context) {
        Firebase.initialize(context = context)
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance(),
        )
    }
}
