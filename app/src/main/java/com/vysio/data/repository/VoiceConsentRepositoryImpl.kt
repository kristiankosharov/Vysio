package com.vysio.data.repository

import android.content.SharedPreferences
import com.vysio.di.VoicePrefs
import javax.inject.Inject
import androidx.core.content.edit

/** Kept in SharedPreferences, so the notice is shown once, not before every session. */
class VoiceConsentRepositoryImpl @Inject constructor(@VoicePrefs private val prefs: SharedPreferences) : VoiceConsentRepository {
    override fun answer(): Boolean? = when (prefs.getString(KEY, null)) {
        YES -> true
        NO -> false
        else -> null
    }

    override fun save(answer: Boolean?) {
        prefs.edit { putString(KEY, answer?.let { if (it) YES else NO }) }
    }

    private companion object {
        const val KEY = "agora_consent"
        const val YES = "yes"
        const val NO = "no"
    }
}
