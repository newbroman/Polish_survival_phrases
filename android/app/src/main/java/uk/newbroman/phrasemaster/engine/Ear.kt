package uk.newbroman.phrasemaster.engine

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/**
 * Listens once, in Polish, inside the app: Android's SpeechRecognizer, never the speech window of another app.
 * From what the sister apps taught on Martin's phones: every start is watched, and a recogniser that doesn't
 * answer or can't do Polish gives way to the next one on the phone; a service may hear words and then end with
 * nothing, so the last partial words count. Main thread only.
 */
class Ear(private val context: Context, private val tell: (Heard) -> Unit) {
    sealed interface Heard {
        data object Listening : Heard
        /** everything the phone thinks it may have heard, best first */
        class Words(val guesses: List<String>) : Heard
        data object Nothing : Heard
        data object Offline : Heard
        data object NoService : Heard
    }

    private val main = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null
    private var session = 0
    private var partial = ""
    private var timer: Runnable? = null

    private fun after(ms: Long, what: () -> Unit) { timer?.let(main::removeCallbacks); timer = Runnable(what).also { main.postDelayed(it, ms) } }

    private fun recognisers(): List<Pair<String, () -> SpeechRecognizer>> {
        val out = ArrayList<Pair<String, () -> SpeechRecognizer>>()
        if (SpeechRecognizer.isRecognitionAvailable(context)) out += "default" to { SpeechRecognizer.createSpeechRecognizer(context) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(context))
            out += "on-device" to { SpeechRecognizer.createOnDeviceSpeechRecognizer(context) }
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0).forEach {
                val name = ComponentName(it.serviceInfo.packageName, it.serviceInfo.name)
                out += name.flattenToShortString() to { SpeechRecognizer.createSpeechRecognizer(context, name) }
            }
        }
        return out
    }

    fun start() { drop(); partial = ""; begin(recognisers(), 0) }

    private fun begin(all: List<Pair<String, () -> SpeechRecognizer>>, at: Int) {
        val (name, make) = all.getOrNull(at) ?: return tell(Heard.NoService)
        val mine = ++session
        var ready = false
        fun next(why: String) { Log.i(TAG, "$name: $why"); free(); begin(all, at + 1) }
        fun end(h: Heard) { Log.i(TAG, "$name: ${h.javaClass.simpleName}"); free(); tell(h) }
        fun endWithPartial(otherwise: Heard) = end(if (partial.isNotBlank()) Heard.Words(listOf(partial)) else otherwise)
        fun texts(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filterNotNull().filter { it.isNotBlank() }
        val r = runCatching(make).getOrElse { return next("could not be made") }
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            private fun live() = session == mine
            private fun answered() {
                if (ready) return
                ready = true
                tell(Heard.Listening)
                after(LONGEST_MS) { if (live()) stop() }
            }
            override fun onReadyForSpeech(params: Bundle?) { if (live()) answered() }
            override fun onBeginningOfSpeech() { if (live()) answered() }
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { if (live()) after(ANSWER_MS) { if (live()) endWithPartial(Heard.Nothing) } }
            override fun onPartialResults(b: Bundle?) { if (live()) { answered(); texts(b).firstOrNull()?.let { partial = it } } }
            override fun onResults(b: Bundle?) {
                if (!live()) return
                val t = texts(b)
                if (t.isNotEmpty()) end(Heard.Words(t)) else endWithPartial(Heard.Nothing)
            }
            override fun onError(error: Int) {
                if (!live()) return
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> endWithPartial(Heard.Nothing)
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        if (!ready && at + 1 < all.size) next("network") else endWithPartial(Heard.Offline)
                    else -> if (!ready || error in NOT_POLISH) next("error $error") else endWithPartial(Heard.Nothing)
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        after(START_MS) { if (session == mine && !ready) next("no answer") }
        runCatching {
            r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pl-PL")
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pl-PL")
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName))
        }.onFailure { next("would not start") }
    }

    /** the person has finished: what was heard so far is answered */
    fun stop() {
        val r = rec ?: return
        val mine = session
        runCatching { r.stopListening() }
        after(ANSWER_MS) { if (session == mine) { val p = partial; free(); tell(if (p.isNotBlank()) Heard.Words(listOf(p)) else Heard.Nothing) } }
    }

    private fun free() {
        timer?.let(main::removeCallbacks); timer = null
        session++
        rec?.let { runCatching { it.cancel() }; runCatching { it.destroy() } }
        rec = null
    }
    /** stops and says nothing more */
    fun drop() = free()

    private companion object {
        const val TAG = "PhraseEar"
        const val START_MS = 4000L
        const val ANSWER_MS = 4000L
        const val LONGEST_MS = 12_000L
        /** ERROR_LANGUAGE_NOT_SUPPORTED and ERROR_LANGUAGE_UNAVAILABLE, named only from Android 12 */
        val NOT_POLISH = setOf(12, 13)
    }
}
