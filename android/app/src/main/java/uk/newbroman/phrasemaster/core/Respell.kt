package uk.newbroman.phrasemaster.core

import java.util.Locale

/**
 * "Say it like": an English-style spelling worked out from Polish spelling rules, with the stressed part in
 * capitals. A guide, not phonetics. The same rules as book/src/app.js; ParityTest compares every phrase.
 */
object Respell {
    private val SOUND = listOf("szcz" to "sh+ch", "dzi" to "j~", "dź" to "j", "dż" to "j", "dz" to "dz", "ch" to "h", "cz" to "ch", "sz" to "sh", "rz" to "rz",
        "ci" to "ch~", "si" to "sh~", "zi" to "zh~", "ni" to "n~", "ć" to "ch", "ś" to "sh", "ź" to "zh", "ż" to "zh", "ń" to "ny",
        "c" to "ts", "j" to "y", "w" to "v", "ł" to "w", "h" to "h", "x" to "ks", "v" to "v", "q" to "k")
    private val VOWEL = mapOf('a' to "ah", 'e' to "eh", 'i' to "ee", 'o' to "oh", 'ó' to "oo", 'u' to "oo", 'y' to "ih", 'ą' to "on", 'ę' to "en")
    private val DULL = mapOf("b" to "p", "d" to "t", "g" to "k", "v" to "f", "z" to "s", "zh" to "sh", "j" to "ch", "dz" to "ts")
    private val VOICELESS = setOf("p", "t", "k", "f", "s", "sh", "ch", "ts", "h", "ks")
    private val ODD = mapOf("wifi" to "WEE-fee", "wi-fi" to "WEE-fee", "taxi" to "TAHK-see", "tak" to "tahk", "sim" to "seem", "jabłko" to "YAHP-koh", "rock" to "rohk",
        "jazz" to "jehs", "reggae" to "REH-geh", "playlista" to "play-LEES-tah", "popcorn" to "POHP-korn", "weekend" to "WEE-kent", "router" to "ROO-tehr",
        "powerbank" to "POW-ehr-bahnk", "e-mail" to "EE-mayl", "email" to "EE-mayl", "snowboard" to "SNOH-bort", "lunch" to "lahnch", "roaming" to "ROH-meeng",
        "hotspot" to "HOHT-spoht", "podcast" to "POHT-kahst", "diesel" to "DEE-zehl", "disco" to "DEES-koh", "single" to "SEEN-gehl")
    /** initials said letter by letter; others, such as PESEL and ZUS, are said as words */
    private val INITIALS = Regex("^(USB|QR|[BCDFGHJKLŁMNPRSTVWXZ]{2,5})$")
    private val NAMES = mapOf('A' to "ah", 'B' to "beh", 'C' to "tseh", 'D' to "deh", 'E' to "eh", 'F' to "ehf", 'G' to "gyeh", 'H' to "hah", 'I' to "ee", 'J' to "yoht",
        'K' to "kah", 'L' to "ehl", 'Ł' to "ehw", 'M' to "ehm", 'N' to "ehn", 'O' to "oh", 'P' to "peh", 'Q' to "koo", 'R' to "ehr", 'S' to "ehs", 'T' to "teh",
        'U' to "oo", 'V' to "fow", 'W' to "voo", 'X' to "eeks", 'Y' to "EEG-rehk", 'Z' to "zeht")
    private val NOT_AU = Regex("^(nauk|nauc|zauf|zauw)")
    private val THIRD = Regex("(yka|ika|yki|iki|ykę|ikę|yką|iką|yko|iko|liśmy|łyśmy|liście|łyście)$")
    private val WOULD = Regex("(?:ł[aoy]?|li)by(m|ś|śmy|ście)?$")
    private val LETTERS = Regex("[\\p{L}-]+")
    private val EMERGENCY = Regex("(?<![A-Za-z0-9_])112(?![A-Za-z0-9_])")
    private val FIGURE = Regex("[0-9]")

    /** a consonant sound or a vowel sound */
    private class S(var c: String? = null, val v: String? = null)

    fun word(word: String): String? {
        val w = word.lowercase(Locale.ROOT)
        ODD[w]?.let { return it }
        val s = ArrayList<S>()
        var i = 0
        while (i < w.length) {
            val ch = w[i]
            val vowel = VOWEL[ch]
            if (vowel != null) {
                if (w.startsWith("au", i) && !NOT_AU.containsMatchIn(w)) { s += S(v = "ow"); i += 2; continue }
                val next = w.getOrNull(i + 1)
                if (ch == 'i' && next != null && next in VOWEL && s.isNotEmpty() && s.last().v == null) { s += S("y"); i++; continue }
                s += S(v = when (ch) {
                    'ą' -> if (next == 'p' || next == 'b') "om" else if (next == 'l' || next == 'ł') "oh" else "on"
                    'ę' -> if (next == 'p' || next == 'b') "em" else if (next == null || next == 'l' || next == 'ł') "eh" else "en"
                    else -> vowel
                })
                i++; continue
            }
            val hit = SOUND.firstOrNull { w.startsWith(it.first, i) }
            if (hit == null) { if (ch !in 'a'..'z') return null; s += S(ch.toString()); i++; continue }
            var out = hit.second
            i += hit.first.length
            if (out.endsWith("~")) { // a soft sound written with i: the i is a vowel only when none follows
                out = out.dropLast(1)
                if (w.getOrNull(i) !in VOWEL) { s += S(out); s += S(v = "ee"); continue }
                if (out == "n") out = "ny"
            }
            val before = s.lastOrNull()?.c
            if (out == "rz") out = if (before in VOICELESS) "sh" else "zh"
            if (out == "v" && before in VOICELESS) out = "f"
            out.split('+').forEach { s += S(it) }
        }
        for (k in s.indices.reversed()) { // voiced sounds go dull at the end and before dull ones
            val n = s.getOrNull(k + 1)
            val dull = DULL[s[k].c] ?: continue
            if (n == null || n.c in VOICELESS) s[k].c = dull
        }
        // so that s + h isn't read as "sh", and ah + h is heard at all
        s.forEachIndexed { k, x ->
            val prev = s.getOrNull(k - 1)
            if (x.c == "h" && (prev?.c in setOf("s", "z", "t", "c", "k", "p") || (prev?.v != null && s.getOrNull(k + 1)?.v == null))) x.c = "kh"
        }
        val at = s.indices.filter { s[it].v != null }
        if (at.isEmpty()) return s.joinToString("") { it.c!! }
        val cuts = arrayListOf(0)
        for (k in 1 until at.size) {
            val from = at[k - 1] + 1; val to = at[k]; val n = to - from
            var cut = if (n <= 1) from else to - 1
            if (n >= 2) {
                val a = s[to - 2].c!!; val b = s[to - 1].c!!
                val glide = setOf("r", "l", "w", "y")
                if ((b in glide && a !in glide && a !in setOf("n", "m", "ny")) || (a in setOf("s", "sh") && b in setOf("t", "p", "k", "ch")) ||
                    (b == "sh" && a in setOf("p", "t", "k")) || (b == "y" && a != "y")) cut = to - 2
            }
            cuts += cut
        }
        val syl = cuts.mapIndexed { k, c -> s.subList(c, cuts.getOrElse(k + 1) { s.size }).joinToString("") { it.v ?: it.c!! } }
        var hitAt = syl.size - 2
        if (syl.size > 2 && THIRD.containsMatchIn(w)) hitAt--
        // "would" endings don't count for stress: CHCIAłabym, ZROBiłbym, CHCIElibyśmy
        val would = WOULD.find(w)
        if (would != null && syl.size > 2) hitAt = maxOf(0, syl.size - if (would.groupValues[1] in setOf("śmy", "ście")) 4 else 3)
        return syl.mapIndexed { k, x -> if (k == hitAt) x.uppercase(Locale.ROOT) else x }.joinToString("-")
    }

    /** the whole phrase, with two spaces between words; empty when it holds figures or a letter that isn't Polish */
    fun phrase(phrase: String): String {
        val text = phrase.replace(EMERGENCY, "sto dwanaście")
        if (FIGURE.containsMatchIn(text)) return ""
        val out = ArrayList<String>()
        var lead = ""
        for (m in LETTERS.findAll(Words.speakable(text))) {
            val raw = m.value
            if (INITIALS.matches(raw)) {
                out += raw.mapIndexed { i, l -> NAMES.getValue(l).let { if (i == raw.length - 1) it.uppercase(Locale.ROOT) else it } }.joinToString("-")
                continue
            }
            val bits = if (raw.lowercase(Locale.ROOT) in ODD) listOf(word(raw)) else raw.split('-').filter { it.isNotEmpty() }.map { word(it) }
            if (null in bits) return ""
            val r = bits.joinToString(" ")
            if (raw.length == 1 && raw[0] in "wzWZ") { lead = if (raw[0] in "wW") "v" else "z"; continue }
            if (lead.isNotEmpty()) {
                val dull = r.take(2).lowercase(Locale.ROOT) in VOICELESS || r.take(1).lowercase(Locale.ROOT) in VOICELESS
                out += (if (dull) DULL.getValue(lead) else lead) + " " + r
                lead = ""
            } else out += r
        }
        return out.joinToString("  ")
    }
}
