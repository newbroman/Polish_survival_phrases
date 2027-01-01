package uk.newbroman.phrasemaster

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uk.newbroman.phrasemaster.core.*
import uk.newbroman.phrasemaster.engine.Ear
import uk.newbroman.phrasemaster.engine.KeyBox
import uk.newbroman.phrasemaster.engine.OpenAi
import uk.newbroman.phrasemaster.engine.Recorder
import uk.newbroman.phrasemaster.engine.Speaker

/** a message in the phone's language */
data class Note(@param:StringRes val id: Int, val arg: String? = null)

/** what the speech check is doing, or what it found */
sealed interface Check {
    data object Starting : Check
    data object Listening : Check
    data object Checking : Check
    data class Marked(val mark: Mark) : Check
    data class Say(val notes: List<Note>, val micSettings: Boolean = false) : Check
    val busy get() = this == Starting || this == Listening
}

sealed interface Translation {
    data object Working : Translation
    data class Done(val phrase: Phrase) : Translation
    /** no key, or OpenAI failed ([why]): a button opens Google Translate */
    data class Google(val why: Note?, val text: String, val toPolish: Boolean) : Translation
}

data class Player(val ids: List<String>, val at: Int = 0, val on: Boolean = true)
data class Quiz(val hear: Boolean, val ids: List<String>, val at: Int = 0, val right: Int = 0,
                val options: List<String> = emptyList(), val pick: String? = null, val open: Boolean = false)
data class Scene(val id: String, val at: Int, val open: Boolean = false)

class AppModel(app: Application, private val handle: SavedStateHandle) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("book", Context.MODE_PRIVATE)
    private val keys = KeyBox(app)
    private val speaker = Speaker(app)
    private val recorder = Recorder(app)
    private val ear = Ear(app, ::heard)

    var book by mutableStateOf<Book?>(null); private set
    var search by mutableStateOf<Search?>(null); private set
    var st by mutableStateOf(Saved.parse(prefs.getString("state", null))); private set
    private fun keep(s: Saved) { st = s; prefs.edit().putString("state", s.json()).apply() }

    /** the language the phrases are explained in: that of the menus, or English under Polish menus */
    private var code = ""
    val tongue get() = Ai.tongue(code)
    private var loading: Job? = null
    fun explainIn(lang: String) {
        if (lang == code) return
        code = lang
        loading?.cancel()
        loading = viewModelScope.launch {
            fun read(name: String) = getApplication<Application>().assets.open(name).use { it.readBytes() }.toString(Charsets.UTF_8)
            val (b, s) = withContext(Dispatchers.Default) { Book.parse(read("book.json"), if (lang == "en") null else read("book-$lang.json")).let { it to Search(it) } }
            book = b; search = s
        }
    }

    // ----- moving about -----

    /** the screens behind this one, last is shown: "home", "s/food", "p/5-08", "show/5-08", "talks", "t/…", … */
    val nav = mutableStateListOf<String>().apply { addAll(handle.get<ArrayList<String>>("nav") ?: arrayListOf("home")) }
    private fun moved() { handle["nav"] = ArrayList(nav) }
    private fun leave() { dropCheck(); note = null; keyNote = null; wiping = false }
    fun open(route: String) { leave(); nav += route; moved() }
    fun back() { leave(); if (nav.size > 1) nav.removeAt(nav.lastIndex); moved() }
    fun tab(route: String) {
        leave()
        if (route == "home") query("")
        nav.clear(); nav += "home"; if (route != "home") nav += route
        moved()
    }

    /** the phrases that Next and Previous step through */
    var list by mutableStateOf<List<String>>(emptyList()); private set
    fun openPhrase(id: String, from: List<String>) { list = from; visit(id); open("p/$id") }
    fun stepTo(id: String) { leave(); visit(id); nav[nav.lastIndex] = "p/$id"; moved() }
    private fun visit(id: String) { if (kept(id) != null) keep(st.visited(id)) }

    /** translations not saved yet */
    private val drafts = HashMap<String, Phrase>()
    private fun kept(id: String): Phrase? = book?.phrases?.get(id) ?: st.own[id]
    fun phrase(id: String): Phrase? = kept(id) ?: drafts[id]
    val savedIds get() = st.saved.filter { kept(it) != null }

    fun toggleSaved(p: Phrase) {
        drafts[p.id] = p
        keep(st.toggled(p, own = book?.phrases?.containsKey(p.id) != true))
    }
    fun me(m: Me) = keep(st.copy(me = m))
    fun theme(t: String) = keep(st.copy(theme = t))

    // ----- short messages at the foot of the screen -----

    var note by mutableStateOf<Note?>(null); private set
    private var noteJob: Job? = null
    fun say(n: Note) { note = n; noteJob?.cancel(); noteJob = viewModelScope.launch { delay(4500); note = null } }

    // ----- listening to Polish -----

    private var tapText = ""; private var tapCount = 0; private var tapAt = 0L
    private var voice: Job? = null

    private suspend fun polish(text: String, rate: Float): Boolean = when (speaker.speak(text, rate)) {
        Speaker.End.DONE -> true
        Speaker.End.CUT -> false
        Speaker.End.NO_VOICE -> { say(Note(R.string.no_voice)); false }
        Speaker.End.FAILED -> { say(Note(R.string.voice_failed)); false }
    }
    /** one tap normal, two three-quarter speed, three half: the first plays at once, the next start it again slower */
    fun listen(text: String) {
        stopPlayer(); dropCheck()
        val now = SystemClock.uptimeMillis()
        tapCount = if (tapText == text && now - tapAt < 450) minOf(tapCount + 1, 3) else 1
        tapText = text; tapAt = now
        if (tapCount > 1) say(Note(if (tapCount == 2) R.string.speed_75 else R.string.speed_50))
        speak(text, listOf(1f, 0.75f, 0.5f)[tapCount - 1])
    }
    private fun speak(text: String, rate: Float) { voice?.cancel(); voice = viewModelScope.launch { polish(text, rate) } }
    fun listen(p: Phrase) = listen(p.spoken(st.me))
    fun hush() { voice?.cancel(); speaker.stop() }
    suspend fun hasPolishVoice() = speaker.hasPolish()

    // ----- hands-free: the meaning, a gap to answer in, then the Polish twice -----

    var player by mutableStateOf<Player?>(null); private set
    private var playing: Job? = null
    fun play(ids: List<String>) { if (ids.isEmpty()) return; hush(); dropCheck(); player = Player(ids); loop() }
    fun stopPlayer() { if (player == null) return; player = null; playing?.cancel(); speaker.stop() }
    fun pausePlayer() { val p = player ?: return; player = p.copy(on = !p.on); if (p.on) { playing?.cancel(); speaker.stop() } else loop() }
    fun nextInPlayer() {
        val p = player ?: return
        if (p.at + 1 >= p.ids.size) return stopPlayer()
        player = p.copy(at = p.at + 1)
        if (p.on) loop()
    }
    private fun loop() {
        playing?.cancel()
        playing = viewModelScope.launch {
            while (true) {
                val p = player ?: return@launch
                val now = phrase(p.ids[p.at])
                if (now != null) {
                    val first = speaker.speak(Words.speakable(now.en), 1f, tongue.voice)
                    delay(if (first == Speaker.End.DONE) 1800 else 600)
                    if (!polish(now.spoken(st.me), 0.9f)) { player = null; return@launch }
                    delay(900)
                    polish(now.spoken(st.me), 0.9f)
                    delay(1200)
                }
                if (p.at + 1 >= p.ids.size) { player = null; say(Note(R.string.list_end)); return@launch }
                player = p.copy(at = p.at + 1)
            }
        }
    }

    // ----- saying it -----

    var check by mutableStateOf<Check?>(null); private set
    private var targets: List<String> = emptyList()
    private var limit: Job? = null
    private var recording = false

    /** starts listening, or stops and marks what was heard so far; the microphone is already allowed */
    fun sayIt(wanted: List<String>) {
        if (check?.busy == true) { if (recording) finishRecording() else ear.stop(); return }
        if (check == Check.Checking) return
        stopPlayer(); hush()
        targets = wanted
        check = Check.Starting
        limit = viewModelScope.launch {
            delay(250) // so that the phone doesn't hear its own voice
            if (!useAi()) return@launch ear.start()
            if (recorder.start()) { recording = true; check = Check.Listening; delay(9000); finishRecording() }
            else check = Check.Say(listOf(Note(R.string.nothing_heard)))
        }
    }
    fun micRefused() { check = Check.Say(listOf(Note(R.string.mic_off)), micSettings = true) }
    fun dropCheck() {
        limit?.cancel(); ear.drop()
        if (recording) recorder.drop()
        recording = false; check = null
    }
    private fun marked(guesses: List<String>) {
        check = Marking.best(targets, guesses)?.let { Check.Marked(it) } ?: Check.Say(listOf(Note(R.string.nothing_heard)))
    }
    private fun heard(h: Ear.Heard) {
        when (h) {
            Ear.Heard.Listening -> check = Check.Listening
            is Ear.Heard.Words -> marked(h.guesses)
            Ear.Heard.Nothing -> check = Check.Say(listOf(Note(R.string.nothing_heard)))
            Ear.Heard.Offline -> check = Check.Say(listOf(Note(R.string.listen_offline)))
            Ear.Heard.NoService -> check = Check.Say(listOf(Note(R.string.no_listener)))
        }
    }
    private fun finishRecording() {
        recording = false
        limit?.cancel()
        if (!recorder.stop()) { check = Check.Say(listOf(Note(R.string.nothing_heard))); return }
        check = Check.Checking
        limit = viewModelScope.launch {
            try { marked(listOf(OpenAi.transcribe(recorder.file, key))) }
            catch (e: AiException) { aiFailed(e.fault); check = Check.Say(listOf(aiNote(e.fault), Note(R.string.google_listens))) }
            finally { recorder.file.delete() }
        }
    }

    // ----- OpenAI, with the phone's own services when there is no key or it fails -----

    var key by mutableStateOf(keys.read()); private set
    var keyNote by mutableStateOf<Note?>(null); private set
    private var aiRest = 0L
    private fun useAi() = key.isNotEmpty() && System.currentTimeMillis() >= aiRest
    private fun aiFailed(f: AiFault) { aiRest = Ai.restUntil(f, System.currentTimeMillis()) }
    private fun aiNote(f: AiFault) = Note(when (f) {
        AiFault.UNREACHABLE -> R.string.ai_unreachable; AiFault.BAD_KEY -> R.string.ai_bad_key
        AiFault.NO_CREDIT -> R.string.ai_no_credit; AiFault.OTHER -> R.string.ai_error
    })
    /** false when it doesn't look like a key */
    fun saveKey(typed: String): Boolean {
        val k = typed.trim()
        if (!Ai.looksLikeKey(k)) { keyNote = Note(R.string.not_a_key); return false }
        keys.write(k); key = k; aiRest = 0; keyNote = null
        return true
    }
    fun removeKey() { keys.write(""); key = ""; keyNote = null }
    fun testKey() {
        keyNote = Note(R.string.testing)
        viewModelScope.launch {
            keyNote = try { OpenAi.translate("Good morning", true, Me.ANY, key); aiRest = 0; Note(R.string.key_works) } catch (e: AiException) { aiNote(e.fault) }
        }
    }

    var query by mutableStateOf(handle.get<String>("query") ?: ""); private set
    var translation by mutableStateOf<Translation?>(null); private set
    private var translating: Job? = null
    fun query(q: String) { query = q; handle["query"] = q; translating?.cancel(); translation = null }
    fun translate(toPolish: Boolean) {
        val text = query.trim()
        if (text.isEmpty()) return
        translating?.cancel()
        if (!useAi()) { translation = Translation.Google(null, text, toPolish); return }
        translation = Translation.Working
        translating = viewModelScope.launch {
            translation = try {
                val got = OpenAi.translate(text, toPolish, st.me, key, tongue.name)
                val pl = if (toPolish) got else text
                val p = Phrase(Ai.ownId(pl), pl, if (toPolish) text else got, getApplication<Application>().getString(R.string.translated_by, "OpenAI"))
                drafts[p.id] = p
                Translation.Done(p)
            } catch (e: AiException) { aiFailed(e.fault); Translation.Google(aiNote(e.fault), text, toPolish) }
        }
    }

    // ----- dialogues -----

    var scene by mutableStateOf<Scene?>(null); private set
    fun startScene(d: Dialogue) { scene = Scene(d.id, d.lines.indexOfFirst { it.mine }.let { if (it < 0) d.lines.size else it }) }
    fun openScene(d: Dialogue) { if (scene?.id != d.id) startScene(d); open("t/${d.id}") }
    fun showLine() { scene = scene?.copy(open = true) }
    fun nextLine(d: Dialogue) {
        val s = scene ?: return
        dropCheck()
        val from = s.at + 1
        var to = from
        while (to < d.lines.size && !d.lines[to].mine) to++
        scene = Scene(d.id, to)
        val said = d.lines.subList(minOf(from, d.lines.size), to).joinToString(" ") { it.pl(st.me) }
        if (said.isNotEmpty()) { stopPlayer(); speak(said, 0.9f) } else hush()
    }

    // ----- practice -----

    /** a situation's id, "due" or "saved" */
    var source by mutableStateOf("basics")
    val dueIds get() = st.due(System.currentTimeMillis()) { kept(it) != null }
    fun sourceIds(): List<String> = when (source) { "due" -> dueIds; "saved" -> savedIds; else -> book?.situation?.get(source)?.ids.orEmpty() }
    var quiz by mutableStateOf<Quiz?>(null); private set
    fun startQuiz(hear: Boolean) {
        quiz = withOptions(Quiz(hear, Practice.round(sourceIds(), st.steps, System.currentTimeMillis())))
        if (nav.last() != "quiz") open("quiz")
    }
    private fun withOptions(q: Quiz): Quiz {
        val id = q.ids.getOrNull(q.at) ?: return q
        if (!q.hear) return q
        return q.copy(options = Practice.choices(id, sourceIds(), book!!.situation.getValue("basics").ids, { phrase(it)?.en.orEmpty() }))
    }
    fun hearQuiz() { quiz?.let { q -> if (q.hear && q.pick == null) q.ids.getOrNull(q.at)?.let { phrase(it) }?.let { stopPlayer(); speak(it.spoken(st.me), 0.9f) } } }
    fun openAnswer() { dropCheck(); quiz = quiz?.copy(open = true) }
    fun pick(id: String) {
        val q = quiz ?: return
        if (q.pick != null) return
        val right = id == q.ids[q.at]
        keep(st.graded(q.ids[q.at], right, System.currentTimeMillis()))
        quiz = q.copy(pick = id, right = q.right + if (right) 1 else 0)
        say(Note(if (right) R.string.right else R.string.not_this_time))
    }
    fun knew(right: Boolean) {
        val q = quiz ?: return
        keep(st.graded(q.ids[q.at], right, System.currentTimeMillis()))
        quiz = q.copy(right = q.right + if (right) 1 else 0)
        nextQuestion()
    }
    fun nextQuestion() { dropCheck(); note = null; quiz = quiz?.let { withOptions(it.copy(at = it.at + 1, pick = null, open = false, options = emptyList())) } }

    // ----- the rest -----

    var wiping by mutableStateOf(false)
    fun wipe() {
        keep(Saved()); removeKey(); drafts.clear(); quiz = null; scene = null; list = emptyList(); source = "basics"; wiping = false
        say(Note(R.string.wiped))
    }

    /** the app is no longer in front: it neither speaks nor listens */
    fun away() { player?.let { if (it.on) pausePlayer() }; hush(); if (check?.busy == true) dropCheck() }
    override fun onCleared() { ear.drop(); recorder.drop(); speaker.shutdown() }
}
