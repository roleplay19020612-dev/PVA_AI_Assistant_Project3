package com.pva.aiassistant.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

class VoiceController(
    context: Context,
    private val onText: (String) -> Unit,
    private val onState: (String) -> Unit,
    profile: VoiceProfile = VoiceProfile()
) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var voiceProfile = profile.validated()
    private var ready = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private fun reportState(message: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) onState(message)
        else mainHandler.post { onState(message) }
    }

    init {
        if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { reportState("Слушаю…") }
                    override fun onBeginningOfSpeech() { reportState("Говорите…") }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { reportState("Обрабатываю речь…") }
                    override fun onError(error: Int) { reportState("Распознавание недоступно (код $error)") }
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!text.isNullOrBlank()) onText(text)
                        reportState("Готов")
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) { reportState("Озвучиваю ответ…") }
                    override fun onDone(utteranceId: String?) { reportState("Озвучивание завершено") }
                    override fun onError(utteranceId: String?) { reportState("Не удалось озвучить ответ") }
                })
                applyProfile()
                reportState("Голосовой помощник готов")
            } else reportState("Синтез речи недоступен")
        }
    }

    fun updateProfile(profile: VoiceProfile) { voiceProfile = profile.validated(); if (ready) applyProfile() }

    private fun applyProfile() {
        val engine = tts ?: return
        val locale = Locale.forLanguageTag(voiceProfile.languageTag)
        val languageResult = engine.setLanguage(locale)
        engine.setSpeechRate(voiceProfile.speechRate)
        engine.setPitch(voiceProfile.pitch)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val voices = engine.voices.orEmpty().filter { it.locale.language == locale.language }
            val chosen = voiceProfile.preferredVoiceName?.let { name -> voices.firstOrNull { it.name == name } }
                ?: if (voiceProfile.preferFemaleVoice) voices.firstOrNull { looksFeminine(it) } else null
            if (chosen != null) engine.voice = chosen
            if (voiceProfile.preferFemaleVoice && chosen == null) reportState("Русский голос включён; женский вариант зависит от установленных голосов устройства")
        }
        if (languageResult == TextToSpeech.LANG_MISSING_DATA || languageResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            reportState("Русский голосовой пакет не установлен или не поддерживается")
        }
    }

    private fun looksFeminine(voice: Voice): Boolean {
        val name = voice.name.lowercase(Locale.ROOT)
        return listOf("female", "woman", "feminine", "жен").any { name.contains(it) }
    }

    fun listen() {
        val r = recognizer ?: run { reportState("Распознавание речи не поддерживается"); return }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, voiceProfile.languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        runCatching { r.startListening(intent) }.onFailure { reportState("Не удалось начать прослушивание") }
    }

    fun speak(text: String) {
        val engine = tts ?: return
        if (!ready) { reportState("Синтез речи ещё загружается"); return }
        val clean = text
            .replace(Regex("(?s)```.*?```"), " блок кода ")
            .replace(Regex("https?://\\S+"), " ссылка ")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "${'
            .replace(Regex("[#*_`>~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return
        val chunks = mutableListOf<String>()
        var remaining = clean
        while (remaining.length > 3500) {
            var cut = remaining.lastIndexOfAny(charArrayOf('.', '!', '?', ';', ':', ' '), 3500)
            if (cut < 1800) cut = 3500
            chunks += remaining.substring(0, cut).trim()
            remaining = remaining.substring(cut).trim()
        }
        if (remaining.isNotEmpty()) chunks += remaining
        chunks.forEachIndexed { index, chunk ->
            val result = engine.speak(chunk, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "pva_reply_$index")
            if (result == TextToSpeech.ERROR) reportState("Ошибка запуска синтеза речи")
        }
    }
    fun stopSpeaking() { tts?.stop(); reportState("Озвучивание остановлено") }
    fun stopListening() { recognizer?.stopListening() }
    fun close() { recognizer?.destroy(); tts?.stop(); tts?.shutdown(); recognizer = null; tts = null; ready = false }
}
}1")
            .replace(Regex("[#*_`>~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isEmpty()) return
        val chunks = mutableListOf<String>()
        var remaining = clean
        while (remaining.length > 3500) {
            var cut = remaining.lastIndexOfAny(charArrayOf('.', '!', '?', ';', ':', ' '), 3500)
            if (cut < 1800) cut = 3500
            chunks += remaining.substring(0, cut).trim()
            remaining = remaining.substring(cut).trim()
        }
        if (remaining.isNotEmpty()) chunks += remaining
        chunks.forEachIndexed { index, chunk ->
            val result = engine.speak(chunk, if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "pva_reply_$index")
            if (result == TextToSpeech.ERROR) reportState("Ошибка запуска синтеза речи")
        }
    }
    fun stopSpeaking() { tts?.stop(); reportState("Озвучивание остановлено") }
    fun stopListening() { recognizer?.stopListening() }
    fun close() { recognizer?.destroy(); tts?.stop(); tts?.shutdown(); recognizer = null; tts = null; ready = false }
}
