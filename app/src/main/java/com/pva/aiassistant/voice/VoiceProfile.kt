package com.pva.aiassistant.voice

/** Voice presentation preferences. Pitch is only a presentation hint; it cannot guarantee voice gender. */
data class VoiceProfile(
    val languageTag: String = "ru-RU",
    val speechRate: Float = 0.96f,
    val pitch: Float = 1.12f,
    val preferFemaleVoice: Boolean = true,
    val preferredVoiceName: String? = null
) {
    fun validated(): VoiceProfile = copy(
        languageTag = languageTag.takeIf { it.matches(Regex("^[a-zA-Z]{2,3}(-[a-zA-Z]{2,8})?$")) } ?: "ru-RU",
        speechRate = speechRate.coerceIn(0.75f, 1.25f),
        pitch = pitch.coerceIn(0.85f, 1.35f)
    )
}
