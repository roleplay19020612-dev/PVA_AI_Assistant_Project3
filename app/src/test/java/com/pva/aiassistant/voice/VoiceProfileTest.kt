package com.pva.aiassistant.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceProfileTest {
    @Test fun defaultsToRussianAndValidatedSpeechSettings() {
        val profile = VoiceProfile().validated()
        assertEquals("ru-RU", profile.languageTag)
        assertEquals(0.96f, profile.speechRate, 0.001f)
        assertEquals(1.12f, profile.pitch, 0.001f)
        assertTrue(profile.preferFemaleVoice)
    }

    @Test fun clampsRateAndPitchToSafeRanges() {
        val profile = VoiceProfile(speechRate = 9f, pitch = 0.1f).validated()
        assertEquals(1.25f, profile.speechRate, 0.001f)
        assertEquals(0.85f, profile.pitch, 0.001f)
    }

    @Test fun rejectsMalformedLanguageTags() {
        val profile = VoiceProfile(languageTag = "ru-RU<script>").validated()
        assertEquals("ru-RU", profile.languageTag)
    }

    @Test fun preservesSupportedLanguageTags() {
        assertEquals("kk-KZ", VoiceProfile(languageTag = "kk-KZ").validated().languageTag)
        assertEquals("en", VoiceProfile(languageTag = "en").validated().languageTag)
    }
}
