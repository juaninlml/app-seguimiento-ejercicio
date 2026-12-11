package com.saltacuerda.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.saltacuerda.app.domain.Lang
import com.saltacuerda.app.domain.Line
import java.util.ArrayDeque
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Voz con el motor de texto a voz del teléfono (funciona sin internet).
 * Habla frases en varios idiomas una tras otra (p. ej. japonés y luego inglés británico),
 * cambiando de idioma entre frases. Baja el volumen de la música mientras habla.
 */
class VoiceCoach(context: Context) : TextToSpeech.OnInitListener {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(attributes)
        .build()

    private val lock = Any()
    private val ids = AtomicInteger()
    private val queue = ArrayDeque<Line>()
    private var speaking = false
    private var ready = false
    /** Idioma pedido → locale disponible (o null si el teléfono no tiene esa voz). */
    private val locales = mutableMapOf<String, Locale?>()
    private val tts = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.setAudioAttributes(attributes)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = next()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = next()
            override fun onStop(utteranceId: String?, interrupted: Boolean) = Unit
        })
        synchronized(lock) {
            ready = true
            if (!speaking) speakNextLocked()
        }
    }

    /** ¿El teléfono tiene voz para este idioma? Útil para avisar en la UI. */
    fun supports(lang: String): Boolean = synchronized(lock) { ready && resolve(lang) != null }

    /** @param interrupt corta lo que se esté diciendo (útil para la cuenta regresiva). */
    fun say(lines: List<Line>, interrupt: Boolean = false) {
        synchronized(lock) {
            if (interrupt) {
                queue.clear()
                if (ready && speaking) tts.stop()
                speaking = false
            }
            queue.addAll(lines)
            if (ready && !speaking) speakNextLocked()
        }
    }

    private fun next() = synchronized(lock) {
        speaking = false
        speakNextLocked()
    }

    private fun speakNextLocked() {
        while (true) {
            val line = queue.pollFirst()
            if (line == null) {
                audioManager.abandonAudioFocusRequest(focusRequest)
                return
            }
            val locale = resolve(line.lang) ?: continue // sin voz para ese idioma: se omite la frase
            audioManager.requestAudioFocus(focusRequest)
            tts.setLanguage(locale)
            // Un poco más aguda y rápida en japonés para darle energía.
            tts.setPitch(if (line.lang == Lang.JA) 1.15f else 1.0f)
            tts.setSpeechRate(if (line.lang == Lang.JA) 1.05f else 1.0f)
            speaking = tts.speak(line.text, TextToSpeech.QUEUE_FLUSH, null, "cue-${ids.incrementAndGet()}") ==
                TextToSpeech.SUCCESS
            if (speaking) return
        }
    }

    private fun resolve(lang: String): Locale? = locales.getOrPut(lang) {
        val candidates = when (lang) {
            Lang.EN_GB -> listOf("en-GB", "en")
            Lang.ES -> listOf("es-MX", "es-US", "es")
            else -> listOf(lang, lang.substringBefore('-'))
        }
        candidates.map(Locale::forLanguageTag).firstOrNull {
            tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE
        }
    }

    fun shutdown() {
        synchronized(lock) { queue.clear() }
        tts.stop()
        tts.shutdown()
        audioManager.abandonAudioFocusRequest(focusRequest)
    }
}
