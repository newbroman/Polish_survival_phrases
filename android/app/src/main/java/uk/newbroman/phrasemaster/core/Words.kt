package uk.newbroman.phrasemaster.core

import java.text.Normalizer
import java.util.Locale

/** Text helpers, the same rules as book/src/app.js (ParityTest compares them). */
object Words {
    private val WIFI = Regex("wi[- ]?fi")
    private val MARKS = Regex("[\\u0300-\\u036f'’]")
    private val OTHER = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val BRACKETS = Regex("\\s*\\([^)]*\\)")
    private val SLASH = Regex("\\s*/\\s*")
    private val DOTS = Regex("\\.{3}|…")

    /** lower case, no accents, letters and figures only (any alphabet) */
    fun norm(s: String): String = Normalizer.normalize(s.lowercase(Locale.ROOT).replace(WIFI, "wifi").replace('ł', 'l').replace('đ', 'd').replace('ø', 'o').replace("ß", "ss").replace("æ", "ae").replace("œ", "oe"), Normalizer.Form.NFD)
        .replace(MARKS, "").replace(OTHER, " ").trim()

    /** Japanese and Chinese are written without spaces: there any part of a text counts as a word */
    fun unspaced(s: String) = s.any { it in '\u3040'..'\u9fff' }

    fun words(s: String): List<String> = norm(s).split(' ').filter { it.isNotEmpty() }

    /** what a voice should read: no remarks in brackets, a pause for a slash, no dots */
    fun speakable(s: String): String = s.replace(BRACKETS, "").replace(SLASH, ", ").replace(DOTS, "")

    /** is the edit distance between [a] and [b] at most [max]? */
    fun near(a: String, b: String, max: Int): Boolean {
        if (kotlin.math.abs(a.length - b.length) > max) return false
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length)
                next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] != b[j - 1]) 1 else 0)
            row = next
        }
        return row[b.length] <= max
    }
}
