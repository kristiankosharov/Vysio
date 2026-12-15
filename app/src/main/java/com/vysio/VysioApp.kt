package com.vysio

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.initialize
import dagger.hilt.android.HiltAndroidApp

/** Registered in AndroidManifest.xml. Runs once, before any screen or AI call. */
@HiltAndroidApp
class VysioApp : Application() {

    override fun onCreate() {
        super.onCreate()
        Firebase.initialize(context = this)
        // App Check proves requests come from this app: a debug token on dev builds, Play Integrity in release.
        Firebase.appCheck.installAppCheckProviderFactory(
            if (BuildConfig.DEBUG) DebugAppCheckProviderFactory.getInstance()
            else PlayIntegrityAppCheckProviderFactory.getInstance(),
        )
    }
}
