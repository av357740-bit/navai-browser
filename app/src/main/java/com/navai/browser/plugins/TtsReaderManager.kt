package com.navai.browser.plugins

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TtsReaderState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isPaused: Boolean = false,
    val languageTag: String = "en-IN",
    val speechRate: Float = 1.0f,
    val currentChunkIndex: Int = 0,
    val totalChunks: Int = 0,
    val statusNote: String = "Idle"
)

/**
 * NavAI Built-in Plugin #3: Offline-capable Native Android TextToSpeech Audio Reader.
 * Supports Hindi (hi-IN) & English (en-IN) with 0.75x - 2.0x speed and Play/Pause/Stop.
 */
class TtsReaderManager(context: Context) : TextToSpeech.OnInitListener {

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext, this)
    private val _state = MutableStateFlow(TtsReaderState())
    val state: StateFlow<TtsReaderState> = _state.asStateFlow()

    private var chunks: List<String> = emptyList()
    private var currentIndex: Int = 0

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            applyLocale("en-IN")
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = true,
                        isPaused = false,
                        currentChunkIndex = currentIndex + 1,
                        statusNote = "Reading ${currentIndex + 1}/${chunks.size.coerceAtLeast(1)}"
                    )
                }

                override fun onDone(utteranceId: String?) {
                    if (currentIndex + 1 < chunks.size && !_state.value.isPaused) {
                        currentIndex += 1
                        speakCurrentChunk()
                    } else if (!_state.value.isPaused) {
                        _state.value = _state.value.copy(
                            isSpeaking = false,
                            isPaused = false,
                            statusNote = "Finished reading"
                        )
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        statusNote = "TTS engine could not speak this chunk"
                    )
                }
            })
            _state.value = _state.value.copy(isReady = true, statusNote = "Ready (Offline TTS)")
        } else {
            _state.value = _state.value.copy(isReady = false, statusNote = "Android TTS unavailable")
        }
    }

    fun setLanguage(languageTag: String) {
        applyLocale(languageTag)
        _state.value = _state.value.copy(languageTag = languageTag)
        if (_state.value.isSpeaking) {
            speakCurrentChunk()
        }
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 2.0f)
        tts.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
        if (_state.value.isSpeaking) {
            speakCurrentChunk()
        }
    }

    fun readArticleText(rawText: String, languageTag: String = _state.value.languageTag) {
        if (!_state.value.isReady) {
            _state.value = _state.value.copy(statusNote = "TTS initializing… try again in a second")
            return
        }
        val cleaned = rawText.replace(Regex("\\s+"), " ").trim()
        if (cleaned.isEmpty()) {
            _state.value = _state.value.copy(statusNote = "No readable article text found on page")
            return
        }
        applyLocale(languageTag)
        tts.setSpeechRate(_state.value.speechRate)

        chunks = splitIntoSpeakableChunks(cleaned, maxChars = 1600)
        currentIndex = 0
        _state.value = _state.value.copy(
            languageTag = languageTag,
            totalChunks = chunks.size,
            currentChunkIndex = 1,
            isPaused = false
        )
        speakCurrentChunk()
    }

    fun pause() {
        if (!_state.value.isSpeaking) return
        tts.stop()
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = true,
            statusNote = "Paused at part ${currentIndex + 1}/${chunks.size.coerceAtLeast(1)}"
        )
    }

    fun resume() {
        if (!_state.value.isPaused || chunks.isEmpty()) return
        _state.value = _state.value.copy(isPaused = false)
        speakCurrentChunk()
    }

    fun stop() {
        tts.stop()
        chunks = emptyList()
        currentIndex = 0
        _state.value = _state.value.copy(
            isSpeaking = false,
            isPaused = false,
            currentChunkIndex = 0,
            totalChunks = 0,
            statusNote = "Stopped"
        )
    }

    fun shutdown() {
        runCatching {
            tts.stop()
            tts.shutdown()
        }
    }

    private fun speakCurrentChunk() {
        val text = chunks.getOrNull(currentIndex) ?: return
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "navai_tts_$currentIndex")
    }

    private fun applyLocale(languageTag: String) {
        val locale = if (languageTag.startsWith("hi", ignoreCase = true)) {
            Locale("hi", "IN")
        } else {
            Locale("en", "IN")
        }
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US)
        }
    }

    private fun splitIntoSpeakableChunks(text: String, maxChars: Int): List<String> {
        val sentences = text.split(Regex("(?<=[.!?।])\\s+"))
        val out = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            if (current.length + sentence.length + 1 > maxChars && current.isNotEmpty()) {
                out.add(current.toString().trim())
                current.clear()
            }
            if (sentence.length > maxChars) {
                var offset = 0
                while (offset < sentence.length) {
                    val end = (offset + maxChars).coerceAtMost(sentence.length)
                    out.add(sentence.substring(offset, end))
                    offset = end
                }
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(sentence)
            }
        }
        if (current.isNotEmpty()) {
            out.add(current.toString().trim())
        }
        return out
    }
}
