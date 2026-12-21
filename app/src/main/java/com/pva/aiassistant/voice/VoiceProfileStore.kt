package com.pva.aiassistant.voice

import android.content.Context

class VoiceProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pva_voice_profile", Context.MODE_PRIVATE)
    fun load(): VoiceProfile = VoiceProfile(
        languageTag = prefs.getString("language", "ru-RU") ?: "ru-RU",
        speechRate = prefs.getFloat("rate", 0.96f),
        pitch = prefs.getFloat("pitch", 1.12f),
        preferFemaleVoice = prefs.getBoolean("female", true),
        preferredVoiceName = prefs.getString("voice_name", null)
    ).validated()

    fun save(profile: VoiceProfile) {
        val value = profile.validated()
        prefs.edit().putString("language", value.languageTag).putFloat("rate", value.speechRate)
            .putFloat("pitch", value.pitch).putBoolean("female", value.preferFemaleVoice)
            .putString("voice_name", value.preferredVoiceName).apply()
    }
}
