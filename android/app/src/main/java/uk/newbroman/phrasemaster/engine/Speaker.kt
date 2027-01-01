package uk.newbroman.phrasemaster.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** Reads aloud with the phone's own text-to-speech. A new speak() cuts the one before. Call on the main thread. */
class Speaker(context: Context) {
    enum class End { DONE, CUT, NO_VOICE, FAILED }

    private val started = CompletableDeferred<Boolean>()
    private val waiting = ConcurrentHashMap<String, CancellableContinuation<End>>()
    private var count = 0
    private val sound = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(sound).build()
    private val tts = TextToSpeech(context.applicationContext) { started.complete(it == TextToSpeech.SUCCESS) }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) {}
            override fun onDone(id: String?) = finish(id, End.DONE)
            override fun onStop(id: String?, interrupted: Boolean) = finish(id, End.CUT)
            @Deprecated("Deprecated in Java") override fun onError(id: String?) = finish(id, End.FAILED)
            override fun onError(id: String?, code: Int) = finish(id, End.FAILED)
        })
    }

    private fun finish(id: String?, how: End) {
        waiting.remove(id ?: return)?.let { if (it.isActive) it.resume(how) }
        if (waiting.isEmpty()) audio?.abandonAudioFocusRequest(focus)
    }

    /** null until the phone's voice engine has started */
    suspend fun hasPolish(): Boolean = withTimeoutOrNull(5000) { started.await() } == true && supported(POLISH)

    private fun supported(l: Locale) = runCatching { tts.isLanguageAvailable(l) >= TextToSpeech.LANG_AVAILABLE }.getOrDefault(false)

    suspend fun speak(text: String, rate: Float = 1f, polish: Boolean = true): End {
        if (text.isBlank()) return End.DONE
        if (withTimeoutOrNull(5000) { started.await() } != true) return End.FAILED
        val lang = if (polish) POLISH else Locale.UK
        if (!supported(lang)) return End.NO_VOICE
        tts.language = lang
        tts.setSpeechRate(rate)
        tts.setAudioAttributes(sound)
        val id = "p${++count}"
        // some engines never say that they finished
        return withTimeoutOrNull(4000 + (text.length * 220 / rate).toLong()) {
            suspendCancellableCoroutine { c ->
                val before = waiting.keys.toList()
                waiting[id] = c
                c.invokeOnCancellation { if (waiting.remove(id) != null) runCatching { tts.stop() } }
                audio?.requestAudioFocus(focus)
                val ok = tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id) == TextToSpeech.SUCCESS
                before.forEach { finish(it, End.CUT) }
                if (!ok) finish(id, End.FAILED)
            }
        } ?: End.DONE
    }

    val speaking get() = waiting.isNotEmpty()
    fun stop() { runCatching { tts.stop() }; waiting.keys.toList().forEach { finish(it, End.CUT) } }
    fun shutdown() { stop(); runCatching { tts.shutdown() } }

    private companion object { val POLISH: Locale = Locale.forLanguageTag("pl-PL") }
}
