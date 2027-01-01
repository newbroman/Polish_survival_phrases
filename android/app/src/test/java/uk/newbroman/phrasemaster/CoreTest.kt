package uk.newbroman.phrasemaster

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import uk.newbroman.phrasemaster.core.*
import kotlin.random.Random

class CoreTest {
    private val day = Practice.DAY

    @Test fun formsFollowTheSpeaker() {
        val p = Phrase("x", "Chciałbym / Chciałabym", "I would like", man = "Chciałbym", woman = "Chciałabym", of = FormOf.SPEAKER)
        assertEquals(listOf("Chciałabym"), p.forms(Me.WOMAN).map { it.text })
        assertEquals(listOf(FormLabel.AS_MAN, FormLabel.AS_WOMAN), p.forms(Me.ANY).map { it.label })
        assertEquals(2, p.copy(of = FormOf.LISTENER).forms(Me.WOMAN).size)
        assertEquals(listOf("Mama", "Matka"), Phrase("y", "Mama / Matka", "Mum").targets(Me.ANY))
    }
    @Test fun ladder() {
        var s: Step? = null
        val days = List(6) { s = Practice.grade(s, true, 0); s!!.due / day }
        assertEquals(listOf(1L, 3L, 7L, 14L, 30L, 30L), days)
        assertEquals(Step(0, 5), Practice.grade(s, false, 5))
    }
    @Test fun aRoundTakesDuePhrasesFirst() {
        val ids = (1..30).map { "$it" }
        val steps = (1..4).associate { "$it" to Step(1, 50) } + (5..12).associate { "$it" to Step(1, 500) }
        val r = Practice.round(ids, steps, 100, Random(1))
        assertEquals(10, r.distinct().size); assertTrue(r.containsAll(listOf("1", "2", "3", "4"))); assertTrue(r.none { it.toInt() in 5..12 })
    }
    @Test fun choicesDiffer() {
        val meaning = { id: String -> id.take(1) }
        val c = Practice.choices("a1", listOf("a1", "a2", "b1", "b2", "c1"), listOf("d1", "a3"), meaning, Random(2))
        assertEquals(4, c.size); assertTrue("a1" in c); assertEquals(setOf("a", "b", "c", "d"), c.map(meaning).toSet())
    }
    @Test fun savedRoundTrip() {
        val own = Phrase("own-tak", "Tak", "Yes", "note")
        val s = Saved(Me.WOMAN, "dark").toggled(own, true).visited("2-01").visited("own-tak").visited("2-01").graded("2-01", true, 7).graded("own-tak", false, 7)
        assertEquals(s, Saved.parse(s.json()))
        assertEquals(listOf("2-01", "own-tak"), s.recent)
        val gone = s.toggled(own, true)
        assertTrue(gone.saved.isEmpty() && gone.own.isEmpty() && gone.recent == listOf("2-01") && gone.steps.keys == setOf("2-01"))
        assertEquals(Saved(), Saved.parse("{broken")); assertEquals(Saved(), Saved.parse(null))
        assertEquals(listOf("own-tak"), s.due(100) { true })
    }
    @Test fun openAi() {
        assertTrue(Ai.looksLikeKey("sk-abcdefghij12")); assertFalse(Ai.looksLikeKey("hello")); assertFalse(Ai.looksLikeKey("sk-abc def ghijkl"))
        assertEquals(Long.MAX_VALUE, Ai.restUntil(Ai.faultFor(401), 0)); assertEquals(Long.MAX_VALUE, Ai.restUntil(Ai.faultFor(429), 0))
        assertEquals(120_000L, Ai.restUntil(Ai.faultFor(500), 0)); assertEquals(120_000L, Ai.restUntil(AiFault.UNREACHABLE, 0))
        val b = JSONObject(Ai.translateBody("He said \"hi\"", true, Me.WOMAN))
        assertEquals("gpt-6-luna", b.getString("model")); assertEquals("none", b.getString("reasoning_effort"))
        assertTrue(b.getJSONArray("messages").getJSONObject(0).getString("content").contains("woman"))
        assertEquals("Dzień dobry", Ai.translation("""{"choices":[{"message":{"content":" Dzień dobry "}}]}"""))
        assertThrows(AiException::class.java) { Ai.translation("{}") }
        assertEquals("tak", Ai.transcript("""{"text":"tak "}"""))
        assertEquals("own-dzien-dobry", Ai.ownId("Dzień dobry!"))
    }
    @Test fun situationsByName() {
        val s = Search(Book(emptyMap(), emptyList(), emptyList(), emptyList()))
        assertEquals(listOf("food"), s.situations("eating", listOf("food" to "Eating out", "home" to "Home")))
        assertEquals(listOf("food"), s.situations("Essen", listOf("food" to "Essen gehen", "food" to "Eating out")))
        assertEquals(emptyList<String>(), s.situations("the", listOf("food" to "the")))
    }
}
