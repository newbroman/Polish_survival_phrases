package uk.newbroman.phrasemaster

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.newbroman.phrasemaster.core.*
import java.io.File

/** The app's search, sound spellings and speech marking give the same answers as the web app's (tools/parity.js). */
class ParityTest {
    private val book = Book.parse(File("src/main/assets/book.json").readText())
    private val web = JSONObject(File("src/test/resources/parity.json").readText())
    private fun JSONArray.list() = List(length()) { getString(it) }

    @Test fun soundSpellings() {
        val says = web.getJSONObject("says")
        fun check(id: String, texts: List<String>) = assertEquals(id, says.getJSONArray(id).list(), texts.map { Respell.phrase(it).text })
        for (p in book.phrases.values) check(p.id, if (p.of == FormOf.NONE) listOf(p.pl) else listOf(p.man, p.woman))
        for (d in book.dialogues) d.lines.forEachIndexed { i, l -> check("${d.id}#$i", if (l.varies) listOf(l.man, l.woman) else listOf(l.man)) }
    }
    @Test fun plainText() {
        val norms = web.getJSONObject("norms")
        for (p in book.phrases.values) assertEquals(norms.getJSONArray(p.id).list(), listOf(Words.norm(p.pl), Words.norm(p.en)))
    }
    @Test fun search() {
        val s = Search(book)
        val finds = web.getJSONArray("finds")
        for (i in 0 until finds.length()) {
            val f = finds.getJSONArray(i); val r = s.find(f.getString(0))
            assertEquals(f.getString(0) + ": how many", f.getInt(2), r.ids.size)
            if (r.ids.isNotEmpty()) assertEquals(f.getString(0) + ": close", f.getBoolean(1), r.close)
            assertEquals(f.getString(0), f.getJSONArray(3).list(), r.ids.take(12))
        }
    }
    @Test fun marking() {
        val marks = web.getJSONArray("marks")
        for (i in 0 until marks.length()) {
            val m = marks.getJSONArray(i); val r = Marking.best(m.getJSONArray(0).list(), m.getJSONArray(1).list())!!
            assertEquals(m.getString(2), r.target); assertEquals(m.getString(3), r.heard)
            assertEquals(r.target, List(r.ok.size) { m.getJSONArray(4).getBoolean(it) }, r.ok)
        }
        assertEquals(null, Marking.best(listOf("Tak"), listOf(" ", "...")))
    }
    @Test fun bookIsWhole() {
        assertTrue(book.phrases.size > 2000); assertEquals(27, book.situations.size); assertEquals(30, book.dialogues.size)
        for (s in book.situations) for (id in s.ids) assertTrue("${s.id} $id", id in book.phrases)
        for (d in book.dialogues) assertTrue(d.id, d.situation in book.situation)
    }
}
