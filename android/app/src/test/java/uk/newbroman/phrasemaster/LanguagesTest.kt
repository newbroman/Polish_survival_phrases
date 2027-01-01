package uk.newbroman.phrasemaster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.json.JSONObject

/**
 * The 14 languages (English plus 13). Every values-<lang> must carry every piece of wording with the same
 * placeholders as English; either none or all 13 exist; and the translation table (tools/i18n/strings.json) must
 * hold exactly the English of res/values, so no string is forgotten. The values-<lang> files come from
 * tools/i18n.py build.
 */
class LanguagesTest {
    private val res = File("src/main/res")
    private val table = File("../tools/i18n/strings.json")
    private val placeholder = Regex("%\\d+\\$[sd]|%\\d+\\$\\.\\d+f")
    private val langDirs = listOf("bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pl", "pt-rBR", "vi", "b+zh+Hans").map { "values-$it" }

    /** key -> text; arrays as name[i], plurals as name#quantity; untranslatable strings left out */
    private fun strings(dir: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(dir, "strings.xml"))
        val out = LinkedHashMap<String, String>()
        val nodes = doc.documentElement.childNodes
        fun text(e: Element) = e.textContent.trim().replace("\\'", "'").replace("\\\"", "\"").replace("\\n", "\n").removePrefix("\\")
        for (i in 0 until nodes.length) {
            val e = nodes.item(i) as? Element ?: continue
            if (e.getAttribute("translatable") == "false") continue
            val name = e.getAttribute("name")
            val items = e.getElementsByTagName("item")
            when (e.tagName) {
                "string" -> out[name] = text(e)
                "string-array" -> for (j in 0 until items.length) out["$name[$j]"] = text(items.item(j) as Element)
                "plurals" -> for (j in 0 until items.length) { val it = items.item(j) as Element; out[name + "#" + it.getAttribute("quantity")] = text(it) }
            }
        }
        return out
    }

    private fun holders(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()
    private fun base(key: String) = key.substringBefore('#')

    @Test fun everyLanguagePresentIsComplete() {
        val english = strings(File(res, "values"))
        val present = res.listFiles { f -> f.isDirectory && f.name.startsWith("values-") && File(f, "strings.xml").exists() }!!.map { it.name }
        assertTrue("unexpected language folders: ${present - langDirs.toSet()}", langDirs.containsAll(present))
        assertTrue("only some languages are generated: $present", present.isEmpty() || present.size == langDirs.size)
        for (name in present) {
            val theirs = strings(File(res, name))
            val keys = { m: Map<String, String> -> m.keys.filter { '#' !in it }.toSet() + m.keys.filter { '#' in it }.map { base(it) }.toSet() }
            assertEquals("$name: wording missing or extra", keys(english), keys(theirs))
            for (p in english.keys.filter { '#' in it }.map { base(it) }.toSet()) assertTrue("$name: $p needs an 'other' form", theirs.containsKey("$p#other"))
            for ((key, text) in theirs) {
                val master = english[key] ?: english[base(key) + "#other"]!!
                assertEquals("$name $key: placeholders differ", holders(master), holders(text))
                assertTrue("$name $key is empty", text.isNotBlank())
            }
        }
    }

    @Test fun tableHoldsTheEnglish() {
        val english = strings(File(res, "values"))
        val t = JSONObject(table.readText())
        val rows = t.getJSONObject("strings")
        val tableEn = rows.keys().asSequence().associateWith { rows.getJSONObject(it).getString("en") }.filterValues { it.isNotEmpty() }
        assertEquals("run: python3 tools/i18n.py sync", english, tableEn)
        val langs = (0 until t.getJSONArray("langs").length()).map { t.getJSONArray("langs").getString(it) }
        assertEquals(listOf("bg", "cy", "de", "es", "fr", "it", "ja", "nb", "nn", "pl", "pt-BR", "vi", "zh-Hans"), langs)
        for (k in rows.keys()) {
            val v = rows.getJSONObject(k)
            for (l in langs) {
                val tr = v.optString(l, "")
                if (tr.isBlank()) continue
                val en = v.getString("en").ifEmpty { rows.getJSONObject(base(k) + "#other").getString("en") }
                assertEquals("table $l $k: placeholders differ", holders(en), holders(tr))
            }
        }
    }

    /** all 13 languages are generated and complete (none may be left out of a build) */
    @Test fun allThirteenArePresent() {
        for (d in langDirs) assertTrue("$d missing: run python3 tools/i18n.py build", File(res, "$d/strings.xml").exists())
    }
}
