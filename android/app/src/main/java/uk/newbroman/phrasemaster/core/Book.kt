package uk.newbroman.phrasemaster.core

import org.json.JSONArray
import org.json.JSONObject

/** Who decides the form: the person speaking, the one spoken to, a group, or the one the word describes. */
enum class FormOf { NONE, SPEAKER, LISTENER, WORD, GROUP }
enum class FormLabel { NONE, TO_MAN, TO_WOMAN, MIXED, WOMEN, FOR_MAN, FOR_WOMAN, AS_MAN, AS_WOMAN }
enum class Me { ANY, MAN, WOMAN }

data class Form(val text: String, val label: FormLabel = FormLabel.NONE)

data class Phrase(
    val id: String, val pl: String, val en: String, val note: String = "",
    val man: String = "", val woman: String = "", val of: FormOf = FormOf.NONE, val also: List<String> = emptyList(),
) {
    fun forms(me: Me): List<Form> = when (of) {
        FormOf.NONE -> listOf(Form(pl))
        FormOf.LISTENER -> listOf(Form(man, FormLabel.TO_MAN), Form(woman, FormLabel.TO_WOMAN))
        FormOf.GROUP -> listOf(Form(man, FormLabel.MIXED), Form(woman, FormLabel.WOMEN))
        FormOf.WORD -> listOf(Form(man, FormLabel.FOR_MAN), Form(woman, FormLabel.FOR_WOMAN))
        FormOf.SPEAKER -> when (me) {
            Me.MAN -> listOf(Form(man))
            Me.WOMAN -> listOf(Form(woman))
            Me.ANY -> listOf(Form(man, FormLabel.AS_MAN), Form(woman, FormLabel.AS_WOMAN))
        }
    }
    /** what counts as saying it: any form, and either of two alternatives such as "Mama / Matka" */
    fun targets(me: Me): List<String> = forms(me).flatMap { if (of != FormOf.NONE) listOf(it.text) else it.text.split(" / ") }
    fun spoken(me: Me): String = forms(me).joinToString(". ") { Words.speakable(it.text) }
    fun shown(me: Me): String = forms(me).joinToString(" / ") { it.text }
    /** a single word, or alternatives of one word each */
    val single: Boolean get() = !pl.replace(" / ", "/").any { it.isWhitespace() }
}

data class Section(val title: String, val ids: List<String>, /** for searching in English too */ val english: String = title)
data class Situation(val id: String, val title: String, val colour: String, val icon: String, val group: String, val sections: List<Section>) {
    val ids: List<String> get() = sections.flatMap { it.ids }
}
data class Letter(val letter: String, val sound: String, val word: String)
data class Line(val mine: Boolean, val man: String, val woman: String, val en: String) {
    fun pl(me: Me) = if (me == Me.WOMAN) woman else man
    val varies get() = man != woman
}
data class Dialogue(val id: String, val title: String, val setting: String, val situation: String, val lines: List<Line>)

/**
 * The phrase book: assets/book.json, written by book/build.py from the same files as the web app. Its explanations are
 * in English; assets/book-<lang>.json (tools/booktext.py) puts them in the language of the menus.
 */
class Book(val phrases: Map<String, Phrase>, val situations: List<Situation>, val letters: List<Letter>, val dialogues: List<Dialogue>) {
    val situation = situations.associateBy { it.id }
    val dialogue = dialogues.associateBy { it.id }
    /** the first situation that holds a phrase */
    val homeOf: Map<String, String> = HashMap<String, String>().also { m -> situations.forEach { s -> s.ids.forEach { m.putIfAbsent(it, s.id) } } }

    companion object {
        fun parse(json: String, explained: String? = null): Book {
            val o = JSONObject(json)
            val x = explained?.let { JSONObject(it) }
            fun say(kind: String, key: String, english: String) = x?.getJSONObject(kind)?.optString(key, "").orEmpty().ifEmpty { english }
            val phrases = LinkedHashMap<String, Phrase>()
            val ps = o.getJSONObject("phrases")
            for (id in ps.keys()) {
                val p = ps.getJSONObject(id)
                val v = p.optJSONArray("v")
                val en = p.getString("e"); val meaning = say("e", id, en)
                phrases[id] = Phrase(id, p.getString("p"), meaning, p.optString("n", "").let { if (it.isEmpty()) it else say("n", id, it) },
                    v?.getString(0) ?: "", v?.getString(1) ?: "",
                    if (v == null) FormOf.NONE else FormOf.valueOf(p.getString("g").uppercase()),
                    (p.optJSONArray("a")?.strings() ?: emptyList()) + if (meaning == en) emptyList() else listOf(en))
            }
            return Book(phrases,
                o.getJSONArray("situations").objects().map { s ->
                    Situation(s.getString("id"), s.getString("t"), s.getString("c"), s.getString("i"), s.getString("g"),
                        s.getJSONArray("s").arrays().mapIndexed { n, it -> Section(say("s", s.getString("id") + "/" + n, it.getString(0)), it.getJSONArray(1).strings(), it.getString(0)) })
                },
                o.getJSONArray("letters").arrays().map { Letter(it.getString(0), say("a", it.getString(0), it.getString(1)), it.getString(2)) },
                o.getJSONArray("dialogues").objects().map { d ->
                    val id = d.getString("id")
                    Dialogue(id, say("t", id, d.getString("t")), say("w", id, d.getString("w")), d.getString("s"), d.getJSONArray("l").arrays().mapIndexed { n, it ->
                        val both = it.optJSONArray(1)
                        Line(it.getInt(0) == 1, both?.getString(0) ?: it.getString(1), both?.getString(1) ?: it.getString(1), say("l", "$id/$n", it.getString(2)))
                    })
                })
        }
    }
}

internal fun JSONArray.strings() = List(length()) { getString(it) }
internal fun JSONArray.arrays() = List(length()) { getJSONArray(it) }
internal fun JSONArray.objects() = List(length()) { getJSONObject(it) }
