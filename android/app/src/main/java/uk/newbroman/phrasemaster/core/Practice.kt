package uk.newbroman.phrasemaster.core

import kotlin.random.Random

/** A phrase's place in practice: the step on the ladder, and when it is next due (milliseconds). */
data class Step(val box: Int, val due: Long)

/** Spaced practice: each right answer moves a phrase to 1, 3, 7, 14, then 30 days; a miss makes it due at once. */
object Practice {
    const val DAY = 86_400_000L
    private val LADDER = listOf(0, 1, 3, 7, 14, 30)
    const val ROUND = 10

    fun grade(step: Step?, right: Boolean, now: Long): Step {
        val box = if (right) minOf((step?.box ?: 0) + 1, 5) else 0
        return Step(box, now + LADDER[box] * DAY)
    }

    /** ten phrases: those due first, then new ones, then the rest; shuffled */
    fun round(from: List<String>, steps: Map<String, Step>, now: Long, random: Random = Random): List<String> {
        fun rank(id: String) = steps[id].let { if (it == null) 1 else if (it.due <= now) 0 else 2 }
        return from.distinct().shuffled(random).sortedBy { rank(it) }.take(ROUND).shuffled(random)
    }

    /** the right phrase and three others with different meanings */
    fun choices(id: String, from: List<String>, spare: List<String>, meaning: (String) -> String, random: Random = Random): List<String> {
        val seen = hashSetOf(Words.norm(meaning(id)))
        val wrong = ArrayList<String>()
        for (o in from.shuffled(random) + spare.shuffled(random)) {
            if (wrong.size == 3) break
            if (seen.add(Words.norm(meaning(o)))) wrong += o
        }
        return (wrong + id).shuffled(random)
    }
}
