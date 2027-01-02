package uk.newbroman.phrasemaster.core

import kotlin.math.ln

/**
 * Search in English or Polish: every word typed must match, then section names, then misspellings, then any one
 * of the words. The same rules and order as find() in book/src/app.js (ParityTest).
 */
class Search(book: Book) {
    class Found(val ids: List<String>, /** not in the book as typed: these are the closest */ val close: Boolean)
    private class Item(val id: String, val en: List<List<String>>, val pl: List<String>, val sec: List<String>) { val lists = en + listOf(pl) }

    private val index: List<Item> = ArrayList<Item>().also { out ->
        val seen = HashSet<String>()
        for (s in book.situations) for (sec in s.sections) {
            val name = Words.words(sec.title + " " + s.title + if (sec.english != sec.title) " " + sec.english else "")
            for (id in sec.ids) {
                if (book.homeOf[id] != s.id || !seen.add(id)) continue
                val p = book.phrases.getValue(id)
                out += Item(id, (listOf(p.en) + p.also).map { Words.words(it) }, Words.words(p.pl), name)
            }
        }
    }

    private fun hitScore(q: String, list: List<String>, loose: Boolean): Int {
        var best = 0
        for (w in list) {
            if (w == q) return 10
            if (q.length > 1 && w.startsWith(q)) best = maxOf(best, 7)
            else if (w.length > 3 && w.length > q.length - 3 && q.startsWith(w)) best = maxOf(best, 5)
            else if (Words.unspaced(q) && w.contains(q)) best = maxOf(best, 6)
            else if (q.length > 3 && w.contains(q)) best = maxOf(best, 3)
            else if (loose && q.length > 3 && Words.near(q, w, if (q.length > 6) 2 else 1)) best = maxOf(best, 2)
        }
        return best
    }

    fun find(text: String): Found {
        val qs = Words.words(text)
        if (qs.isEmpty()) return Found(emptyList(), false)
        val must = qs.filter { it !in LIGHT }.ifEmpty { qs }
        val extra = qs.filter { it !in must }
        val alike = must.map { q -> (SAME.firstOrNull { q in it } ?: emptyList()).filter { it != q } }
        val whole = qs.joinToString(" ")
        fun run(loose: Boolean, part: Boolean, sec: Boolean): List<String> {
            // when only some words match, the unusual ones count for more
            val rare = if (part) must.map { q -> 1 / (1 + log2(1.0 + index.count { it2 -> it2.lists.any { l -> q in l } })) } else emptyList()
            val out = ArrayList<Pair<Double, String>>()
            for (it in index) {
                var top = 0.0
                for (list in it.lists) {
                    var sum = 0.0
                    for (k in must.indices) {
                        var s = maxOf(if (sec && must[k] in it.sec) 4 else 0, hitScore(must[k], list, loose)).toDouble()
                        for (a in alike[k]) s = maxOf(s, hitScore(a, list, false) * 0.8)
                        if (s == 0.0 && !part) { sum = 0.0; break }
                        sum += if (part) s * rare[k] * 4 else s
                    }
                    if (sum == 0.0) continue
                    for (q in extra) if (q in list) sum += 3
                    val joined = list.joinToString(" ")
                    if (joined == whole) sum += 30 else if (joined.startsWith("$whole ")) sum += 8
                    top = maxOf(top, sum - maxOf(0, list.size - qs.size) * 0.5)
                }
                if (top != 0.0) out += top to it.id
            }
            return out.sortedByDescending { it.first }.map { it.second }
        }
        run(loose = false, part = false, sec = false).let { if (it.isNotEmpty()) return Found(it, false) }
        run(loose = false, part = false, sec = true).let { if (it.isNotEmpty()) return Found(it, false) }
        run(loose = true, part = false, sec = false).let { if (it.isNotEmpty()) return Found(it, true) }
        return Found(run(loose = false, part = true, sec = false), true)
    }

    /** situations whose title (in the phone's language or English) holds every word typed */
    fun situations(text: String, titles: List<Pair<String, String>>): List<String> {
        val q = Words.words(text).filter { it !in LIGHT }
        if (q.isEmpty() || q.any { it.length <= 2 && !Words.unspaced(it) }) return emptyList()
        return titles.filter { (_, t) -> val w = Words.words(t); q.all { x -> w.any { it.startsWith(x) || Words.unspaced(x) && it.contains(x) } } }.map { it.first }.distinct()
    }

    companion object {
        private fun log2(x: Double) = ln(x) / ln(2.0)
        private val SAME = listOf(
        "toilet restroom bathroom loo wc lavatory washroom", "bill check cheque", "pharmacy chemist drugstore", "train railway", "tram streetcar",
        "metro subway underground", "petrol gas fuel gasoline", "lift elevator", "phone mobile cell cellphone", "rubbish trash garbage bin",
        "chips fries", "pavement sidewalk", "tyre tire", "boot trunk", "windscreen windshield", "licence license permit", "diversion detour",
        "autumn fall", "mum mom mother", "biscuit cookie", "wardrobe closet", "hire rent rental", "plaster bandaid", "neighbour neighbor",
        "humour humor", "honour honor", "letterbox mailbox", "fridge refrigerator", "crossing crosswalk", "screenwash washer", "mark grade",
        "break recess", "shop store", "luggage baggage suitcase bag", "sick ill unwell", "cash atm cashpoint", "hello hi", "goodbye bye",
        "thank thanks", "sorry apologise apologize", "flat apartment", "film movie cinema", "holiday vacation", "colour color",
        "allergic allergy allergies", "hurts hurt pain ache aches", "stolen robbed thief theft stole", "wifi internet", "car vehicle",
        "motorway highway", "theatre theater", "ambulance paramedic", "supper dinner", "starter appetizer", "queue line", "speak talk",
        "expensive pricey", "breakdown broke broken", "nappy diaper", "junction intersection crossroads", "lawyer attorney solicitor", "tin can",
        "secondary high", "surgery office", "draught draft", "kindergarten preschool nursery", "bus coach", "takeaway takeout", "crisps chips",
        "trainers sneakers", "courgette zucchini", "aubergine eggplant", "tap faucet", "timetable schedule", "return roundtrip", "single oneway",
        "aseo bano servicio servicios lavabo", "bagno toilette gabinetto", "banheiro toalete sanitario", "toilette klo wc",
        "doctor gp physician", "taxi cab uber", "centre center downtown", "zloty zlotys złoty pln", "parcel package", "peanut peanuts nut nuts",
        "dairy milk lactose", "roommate flatmate", "colleague coworker", "sweets candy", "football soccer", "trousers pants",
        "aeroplane airplane plane", "moustache mustache", "diarrhoea diarrhea", "dorm dormitory halls"
        ).map { it.split(' ') }
        private val LIGHT = "a an the i me my you your we is are am was be it this that to of in on at for with and or do does did can could would will please where what how when who have has got need want there some any im id s t re".split(' ').toSet()
    }
}
