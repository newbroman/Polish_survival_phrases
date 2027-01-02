package uk.newbroman.phrasemaster.core

import java.util.Locale

/** One line of "Say it like", and which parts of it are stressed. */
class Sounded(val text: String, val loud: List<IntRange>)

/**
 * "Say it like": a spelling for the reader's own language, worked out from Polish spelling rules, with the stressed part
 * in capitals. A guide, not phonetics. This file finds the sounds, the syllables and the stress; core/Spelling.kt
 * writes them for each language. In English it answers as book/src/app.js does; ParityTest compares every phrase.
 */
object Respell {
    /** a consonant or a vowel, named by its usual Polish letters; "ni" is ń before an i that is the vowel, "j" also the i of "pies" */
    class S(var c: String? = null, val v: String? = null)

    private val SOUND = listOf("szcz" to "sz+cz", "dzi" to "dź~", "dź" to "dź", "dż" to "dż", "dz" to "dz", "ch" to "h", "cz" to "cz", "sz" to "sz", "rz" to "rz",
        "ci" to "ć~", "si" to "ś~", "zi" to "ź~", "ni" to "ni~", "v" to "w", "q" to "k") + listOf("ć", "ś", "ź", "ż", "ń", "c", "j", "w", "ł", "h", "x").map { it to it }
    private const val VOWELS = "aeiouyóąę"
    private val DULL = mapOf("b" to "p", "d" to "t", "g" to "k", "w" to "f", "z" to "s", "ż" to "sz", "ź" to "ś", "dż" to "cz", "dź" to "ć", "dz" to "c")
    private val VOICELESS = setOf("p", "t", "k", "f", "s", "sz", "ś", "cz", "ć", "c", "h", "x")
    /** words not said as they are written: in English, and in Polish letters for the other languages (an apostrophe keeps s and i apart) */
    private val ODD = mapOf("wifi" to ("WEE-fee" to "łifi"), "wi-fi" to ("WEE-fee" to "łifi"), "taxi" to ("TAHK-see" to "taks'i"), "tak" to ("tahk" to "tak"), "sim" to ("seem" to "s'im"),
        "jabłko" to ("YAHP-koh" to "japko"), "rock" to ("rohk" to "rok"), "jazz" to ("jehs" to "dżez"), "reggae" to ("REH-geh" to "rege"), "playlista" to ("play-LEES-tah" to "plejlista"),
        "popcorn" to ("POHP-korn" to "popkorn"), "weekend" to ("WEE-kent" to "łikend"), "router" to ("ROO-tehr" to "ruter"), "powerbank" to ("POW-ehr-bahnk" to "pałerbank"),
        "e-mail" to ("EE-mayl" to "imejl"), "email" to ("EE-mayl" to "imejl"), "snowboard" to ("SNOH-bort" to "snołbord"), "lunch" to ("lahnch" to "lancz"), "roaming" to ("ROH-meeng" to "roming"),
        "hotspot" to ("HOHT-spoht" to "hotspot"), "podcast" to ("POHT-kahst" to "podkast"), "diesel" to ("DEE-zehl" to "dizel"), "disco" to ("DEES-koh" to "disko"), "single" to ("SEEN-gehl" to "s'ingel"),
        "singlem" to ("SEEN-glehm" to "s'inglem"), "singielką" to ("seen-GYEHL-kon" to "s'ingielką"))
    /** initials said letter by letter; others, such as PESEL and ZUS, are said as words */
    private val INITIALS = Regex("^(USB|QR|[BCDFGHJKLŁMNPRSTVWXZ]{2,5})$")
    private val NAMES = mapOf('A' to "a", 'B' to "be", 'C' to "ce", 'D' to "de", 'E' to "e", 'F' to "ef", 'G' to "gie", 'H' to "ha", 'I' to "i", 'J' to "jot",
        'K' to "ka", 'L' to "el", 'Ł' to "eł", 'M' to "em", 'N' to "en", 'O' to "o", 'P' to "pe", 'Q' to "ku", 'R' to "er", 'S' to "es", 'T' to "te",
        'U' to "u", 'V' to "fał", 'W' to "wu", 'X' to "iks", 'Y' to "igrek", 'Z' to "zet")
    private val ENGLISH_NAMES = mapOf('J' to "yoht", 'V' to "fow", 'W' to "voo", 'Y' to "EEG-rehk")
    private val NOT_AU = Regex("^(nauk|nauc|zauf|zauw)")
    private val THIRD = Regex("(yka|ika|yki|iki|ykę|ikę|yką|iką|yko|iko|liśmy|łyśmy|liście|łyście)$")
    private val WOULD = Regex("(?:ł[aoy]?|li)by(m|ś|śmy|ście)?$")
    private val LETTERS = Regex("[\\p{L}-]+")
    private val EMERGENCY = Regex("(?<![A-Za-z0-9_])112(?![A-Za-z0-9_])")
    private val FIGURE = Regex("[0-9]")

    private class Word(val syllables: List<List<S>>, val loud: Int)

    private fun sounds(w: String): List<S>? {
        val s = ArrayList<S>()
        var i = 0
        while (i < w.length) {
            val ch = w[i]
            if (ch == '\'') { i++; continue }
            if (ch in VOWELS) {
                if (w.startsWith("au", i) && !NOT_AU.containsMatchIn(w)) { s += S(v = "au"); i += 2; continue }
                val next = w.getOrNull(i + 1)
                if (ch == 'i' && next != null && next in VOWELS && s.isNotEmpty() && s.last().v == null) { s += S("j"); i++; continue }
                s += S(v = when (ch) {
                    'ą' -> if (next == 'p' || next == 'b') "ąm" else if (next == 'l' || next == 'ł') "o" else "ą"
                    'ę' -> if (next == 'p' || next == 'b') "ęm" else if (next == null || next == 'l' || next == 'ł') "e" else "ę"
                    'ó' -> "u"
                    else -> ch.toString()
                })
                i++; continue
            }
            val hit = SOUND.firstOrNull { w.startsWith(it.first, i) }
            if (hit == null) { if (ch !in 'a'..'z') return null; s += S(ch.toString()); i++; continue }
            var out = hit.second
            i += hit.first.length
            if (out.endsWith("~")) { // a soft sound written with i: the i is a vowel only when none follows
                out = out.dropLast(1)
                if (i >= w.length || w[i] !in VOWELS) { s += S(out); s += S(v = "i"); continue }
                if (out == "ni") out = "ń"
            }
            val before = s.lastOrNull()?.c
            if (out == "rz") out = if (before in VOICELESS) "sz" else "ż"
            if (out == "w" && before in VOICELESS) out = "f"
            out.split('+').forEach { s += S(it) }
        }
        for (k in s.indices.reversed()) { // voiced sounds go dull at the end and before dull ones
            val n = s.getOrNull(k + 1)
            val dull = DULL[s[k].c] ?: continue
            if (n == null || n.c in VOICELESS) s[k].c = dull
        }
        return s
    }

    private fun cut(s: List<S>, w: String, first: Boolean): Word {
        val at = s.indices.filter { s[it].v != null }
        if (at.isEmpty()) return Word(listOf(s), -1)
        val cuts = arrayListOf(0)
        for (k in 1 until at.size) {
            val from = at[k - 1] + 1; val to = at[k]; val n = to - from
            var cut = if (n <= 1) from else to - 1
            if (n >= 2) {
                val a = s[to - 2].c!!; val b = s[to - 1].c!!
                val glide = setOf("r", "l", "ł", "j")
                if ((b in glide && a !in glide && a !in setOf("n", "m", "ń")) || (a in setOf("s", "sz", "ś") && b in setOf("t", "p", "k", "cz", "ć")) ||
                    (b in setOf("sz", "ś") && a in setOf("p", "t", "k")) || (b == "j" && a != "j")) cut = to - 2
            }
            cuts += cut
        }
        val syl = cuts.mapIndexed { k, c -> s.subList(c, cuts.getOrElse(k + 1) { s.size }) }
        var loud = if (first) 0 else syl.size - 2
        if (syl.size > 2 && THIRD.containsMatchIn(w)) loud--
        // "would" endings don't count for stress: CHCIAłabym, ZROBiłbym, CHCIElibyśmy
        val would = WOULD.find(w)
        if (would != null && syl.size > 2) loud = maxOf(0, syl.size - if (would.groupValues[1] in setOf("śmy", "ście")) 4 else 3)
        return Word(syl, loud)
    }

    /** the whole phrase, with two spaces between words; empty when it holds figures or a letter that isn't Polish */
    fun phrase(phrase: String, lang: String = "en"): Sounded {
        val none = Sounded("", emptyList())
        val text = phrase.replace(EMERGENCY, "sto dwanaście")
        if (FIGURE.containsMatchIn(text)) return none
        val spell = Spelling.of(lang)
        val out = StringBuilder(); val loud = ArrayList<IntRange>()
        fun add(t: String, stressed: Boolean) {
            val x = if (stressed) t.uppercase(Locale.ROOT) else t
            if (stressed) loud += out.length until out.length + x.length
            out.append(x)
        }
        fun gap() { if (out.isNotEmpty() && out.last() != ' ') out.append("  ") }
        fun add(w: Word) = w.syllables.forEachIndexed { k, x ->
            if (k > 0) out.append(spell.join)
            add(spell.syllable(x, w.syllables.getOrNull(k - 1)?.last(), k == w.loud), k == w.loud)
        }
        var lead = ""
        for (m in LETTERS.findAll(Words.speakable(text))) {
            val raw = m.value; val low = raw.lowercase(Locale.ROOT)
            if (INITIALS.matches(raw)) {
                gap()
                raw.forEachIndexed { i, l ->
                    val last = i == raw.length - 1
                    if (i > 0) out.append(spell.join)
                    val own = if (lang == "en") ENGLISH_NAMES[l] else null
                    if (own != null) add(own, last) else cut(sounds(NAMES.getValue(l))!!, "", false).let { w ->
                        add(w.syllables.withIndex().joinToString("") { (k, x) -> spell.syllable(x, w.syllables.getOrNull(k - 1)?.last(), last) }, last)
                    }
                }
                continue
            }
            if (low == "w" || low == "z") { lead = low; continue }
            val odd = ODD[low]
            val bits = (if (odd != null) listOf(odd.second) else low.split('-').filter { it.isNotEmpty() }).map { cut(sounds(it) ?: return none, it, low == "powerbank") }
            gap()
            if (lead.isNotEmpty()) {
                val dull = bits.first().syllables.first().first().c in VOICELESS
                out.append(spell.syllable(listOf(S(if (dull) DULL.getValue(lead) else lead)), null, false)).append(' ')
                lead = ""
            }
            if (odd != null && lang == "en") odd.first.split('-').forEachIndexed { k, x -> if (k > 0) out.append('-'); add(x.lowercase(Locale.ROOT), x[0].isUpperCase()) }
            else bits.forEachIndexed { k, w -> if (k > 0) out.append(' '); add(w) }
        }
        return Sounded(out.toString(), loud)
    }
}
