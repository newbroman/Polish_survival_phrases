package uk.newbroman.phrasemaster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.newbroman.phrasemaster.core.Ai
import uk.newbroman.phrasemaster.core.Book
import uk.newbroman.phrasemaster.core.Me
import uk.newbroman.phrasemaster.core.Practice
import uk.newbroman.phrasemaster.core.Respell
import uk.newbroman.phrasemaster.core.Search
import uk.newbroman.phrasemaster.core.Words
import java.io.File

/** The phrase book explained in the other menu languages (assets/book-<lang>.json from tools/booktext.py). */
class ExplainTest {
    private fun asset(name: String) = File("src/main/assets/$name").readText()
    private val english = Book.parse(asset("book.json"))
    private val books = listOf("bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pt-BR", "vi", "zh-Hans").associateWith { Book.parse(asset("book.json"), asset("book-$it.json")) }

    @Test fun everyMeaningNoteAndLineIsTranslated() {
        for ((lang, b) in books) {
            assertEquals(english.phrases.keys, b.phrases.keys)
            var same = 0
            for ((id, p) in b.phrases) {
                val e = english.phrases.getValue(id)
                assertEquals(e.pl, p.pl); assertTrue("$lang $id", p.en.isNotBlank() && (p.note.isNotBlank() || e.note.isEmpty()))
                if (p.note == e.note && e.note.length > 20) same++
            }
            assertEquals("$lang: notes left in English", 0, same)
            b.situations.zip(english.situations).forEach { (x, e) -> assertEquals(e.ids, x.ids); x.sections.forEach { assertTrue(it.title.isNotBlank()) } }
            b.dialogues.zip(english.dialogues).forEach { (x, e) -> assertEquals(e.lines.map { it.man }, x.lines.map { it.man }); assertNotEquals("$lang ${x.id}", e.setting, x.setting) }
        }
    }

    @Test fun searchFindsInEachLanguageAndStillInEnglishAndPolish() {
        for ((lang, word) in mapOf("bg" to "тоалетната", "cy" to "toiled", "de" to "Toilette", "es" to "aseo", "fr" to "toilettes", "it" to "bagno", "ja" to "トイレ",
            "nb" to "toalettet", "nn" to "toalettet", "pt-BR" to "banheiro", "vi" to "nha ve sinh", "zh-Hans" to "厕所")) {
            val s = Search(books.getValue(lang))
            for (q in listOf(word, "where is the toilet", "gdzie jest toaleta")) s.find(q).let { assertTrue("$lang: $q gave ${it.ids.take(5)}", "2-74" in it.ids.take(20) && !it.close) }
        }
    }

    @Test fun pronunciationIsSpelledForEachLanguage() {
        val says = mapOf("bg" to "джень  ДО-бри", "cy" to "jein  DO-bry", "de" to "dshenj  DO-bri", "es" to "dzheñ  DO-bri", "fr" to "djègn  DO-bré", "it" to "gegn  DO-bri", "ja" to "ヂェイン  ドーブルィ",
            "nb" to "dzjenj  DÅ-bri", "nn" to "dzjenj  DÅ-bri", "pt-BR" to "djenh  DÓ-brê", "vi" to "jenh  ĐO-brư", "zh-Hans" to "jiên  DO-brrï")
        val texts = english.phrases.values.flatMap { p -> p.forms(Me.ANY).map { it.text } } + english.dialogues.flatMap { d -> d.lines.flatMap { listOf(it.man, it.woman) } }
        for (lang in books.keys) {
            assertEquals(lang, says[lang], Respell.phrase("Dzień dobry", lang).text)
            for (t in texts) {
                val e = Respell.phrase(t); val r = Respell.phrase(t, lang)
                assertEquals("$lang $t", e.text.split("  ").size, r.text.split("  ").size)
                assertEquals("$lang $t", e.loud.size, r.loud.size)
                assertTrue("$lang $t ${r.text}", r.loud.all { it.last < r.text.length } && Regex("[ąćęłńśźżʃʧʤ]").find(r.text) == null)
            }
        }
        assertEquals(Respell.phrase("Dziękuję").text, Respell.phrase("Dziękuję", "pl").text)
    }

    @Test fun practiceOffersFourDifferentMeanings() {
        for ((lang, b) in books) for (id in b.situation.getValue("basics").ids.take(40)) {
            val four = Practice.choices(id, b.situation.getValue("basics").ids, emptyList(), { b.phrases.getValue(it).en })
            assertEquals("$lang $id", 4, four.map { Words.norm(b.phrases.getValue(it).en) }.toSet().size)
        }
    }

    @Test fun translationAsksForTheReadersLanguage() {
        assertTrue("German" in Ai.translateBody("Dzień dobry", false, uk.newbroman.phrasemaster.core.Me.ANY, Ai.tongue("de").name))
        assertEquals("English", Ai.tongue("en").name)
    }
}
