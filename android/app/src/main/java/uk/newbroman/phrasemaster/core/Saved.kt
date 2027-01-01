package uk.newbroman.phrasemaster.core

import org.json.JSONArray
import org.json.JSONObject

/** Everything the app remembers on the phone, apart from the OpenAI key (engine/KeyBox). */
data class Saved(
    val me: Me = Me.ANY,
    /** "", "light" or "dark" */
    val theme: String = "",
    val saved: List<String> = emptyList(),
    val recent: List<String> = emptyList(),
    /** translations the person saved */
    val own: Map<String, Phrase> = emptyMap(),
    val steps: Map<String, Step> = emptyMap(),
) {
    fun visited(id: String) = copy(recent = (listOf(id) + recent.filter { it != id }).take(12))
    fun graded(id: String, right: Boolean, now: Long) = copy(steps = steps + (id to Practice.grade(steps[id], right, now)))
    fun due(now: Long, known: (String) -> Boolean) = steps.filter { it.value.due <= now && known(it.key) }.keys.toList()

    /** saves or unsaves; an own translation that is unsaved leaves the lists too */
    fun toggled(p: Phrase, own: Boolean): Saved =
        if (p.id !in saved) copy(saved = listOf(p.id) + saved, own = if (own) this.own + (p.id to p) else this.own)
        else if (p.id in this.own) copy(saved = saved - p.id, own = this.own - p.id, recent = recent - p.id, steps = steps - p.id)
        else copy(saved = saved - p.id)

    fun json(): String = JSONObject()
        .put("me", me.name).put("theme", theme).put("saved", JSONArray(saved)).put("recent", JSONArray(recent))
        .put("own", JSONObject().also { o -> own.values.forEach { p -> o.put(p.id, JSONObject().put("p", p.pl).put("e", p.en).put("n", p.note)) } })
        .put("steps", JSONObject().also { o -> steps.forEach { (id, s) -> o.put(id, JSONArray(listOf(s.box, s.due))) } })
        .toString()

    companion object {
        fun parse(text: String?): Saved = runCatching {
            val o = JSONObject(text ?: return Saved())
            val own = o.getJSONObject("own"); val steps = o.getJSONObject("steps")
            Saved(Me.valueOf(o.getString("me")), o.getString("theme"), o.getJSONArray("saved").strings(), o.getJSONArray("recent").strings(),
                own.keys().asSequence().associateWith { id -> own.getJSONObject(id).let { Phrase(id, it.getString("p"), it.getString("e"), it.optString("n", "")) } },
                steps.keys().asSequence().associateWith { id -> steps.getJSONArray(id).let { Step(it.getInt(0), it.getLong(1)) } })
        }.getOrDefault(Saved())
    }
}
