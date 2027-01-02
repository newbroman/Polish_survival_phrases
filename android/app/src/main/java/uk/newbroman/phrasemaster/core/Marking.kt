package uk.newbroman.phrasemaster.core

/** How much of a phrase the phone understood: one yes or no per word of the target. */
class Mark(val target: String, val heard: String, val ok: List<Boolean>) {
    val n = ok.count { it }
    val all get() = n == ok.size
    val share get() = n.toDouble() / ok.size.coerceAtLeast(1)
    val most get() = n.toDouble() / ok.size >= 0.6
    /** the target's words as written, when they line up one to one with the marks */
    val shown: List<String>? get() = Words.speakable(target).split(SPLIT).filter { Words.words(it).isNotEmpty() }.takeIf { it.size == ok.size }
    private companion object { val SPLIT = Regex("[\\s-]+") }
}

/** Marks speech kindly: small mishearings pass, and a time heard as figures ("8:00") counts for number words. */
object Marking {
    private val NUMBERISH = Regex("^(zer|pierwsz|drug|wpol$|poludni|polnoc|jed|dw|trz|czter|czwart|pie[tc]|sze?s|szost|siod|siedem|osiem|osm|dziewi|dziesi|sto|set|poltor|pol$|godzin|minut)")
    private val SMALL = setOf("za", "po", "w", "o", "na", "i")
    private val HEARD_112 = Regex("sto dwana[sś]cie", RegexOption.IGNORE_CASE)
    private val FIGURE = Regex("[0-9]")

    fun mark(target: String, said: String): Mark {
        val heard = said.replace(HEARD_112, "112")
        val want = Words.words(Words.speakable(target).replace("sto dwanaście", "112", ignoreCase = true))
        val left = Words.words(heard).toMutableList()
        val figures = FIGURE.containsMatchIn(heard) && !FIGURE.containsMatchIn(target)
        val ok = want.map { w ->
            var k = left.indexOf(w)
            if (k < 0) k = left.indexOfFirst { Words.near(w, it, if (w.length > 7) 2 else if (w.length > 3) 1 else 0) }
            if (k < 0 && figures && (w in SMALL || NUMBERISH.containsMatchIn(w))) return@map true
            if (k >= 0) left.removeAt(k)
            k >= 0
        }
        return Mark(target, heard, ok)
    }

    /** the best of every acceptable target against everything the phone thinks it heard; null when that is no words */
    fun best(targets: List<String>, heard: List<String>): Mark? {
        val real = heard.filter { Words.words(it).isNotEmpty() }
        return targets.flatMap { t -> real.map { mark(t, it) } }.maxByOrNull { it.share }
    }
}
