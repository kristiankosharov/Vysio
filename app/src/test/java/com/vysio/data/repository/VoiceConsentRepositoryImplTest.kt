package com.vysio.data.repository

import com.vysio.testing.FakePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceConsentRepositoryImplTest {
    @Test fun notAskedYetIsNull() = assertNull(VoiceConsentRepositoryImpl(FakePrefs()).answer())

    @Test fun theAnswerIsRememberedAcrossStarts() {
        val prefs = FakePrefs()
        VoiceConsentRepositoryImpl(prefs).save(true)
        assertEquals(true, VoiceConsentRepositoryImpl(prefs).answer())
        VoiceConsentRepositoryImpl(prefs).save(false)
        assertEquals(false, VoiceConsentRepositoryImpl(prefs).answer())
        VoiceConsentRepositoryImpl(prefs).save(null)
        assertNull(VoiceConsentRepositoryImpl(prefs).answer())
    }

    @Test fun aBrokenValueAsksAgain() = assertNull(VoiceConsentRepositoryImpl(FakePrefs("agora_consent" to "maybe")).answer())
}
