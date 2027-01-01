package uk.newbroman.phrasemaster.core

/** How one language writes a Polish syllable. */
internal abstract class Spelling(val join: String = "-") {
    /** [before] is the last sound of the syllable before it in the word; [loud] when it is stressed (capitals are added later) */
    abstract fun syllable(s: List<Respell.S>, before: Respell.S?, loud: Boolean): String

    companion object {
        private val all = mapOf("en" to English, "ja" to Kana) + Letters.all
        /** English for a language without its own, which is only Polish: its explanations are in English too */
        fun of(lang: String): Spelling = all[lang] ?: English
        internal fun table(t: String) = t.trim().split(Regex("\\s+")).associate { it.substringBefore('=') to it.substringAfter('=') }
    }
}

internal object English : Spelling() {
    private val V = table("a=ah e=eh i=ee o=oh u=oo y=ih ą=on ę=en ąm=om ęm=em au=ow")
    private val C = table("sz=sh ś=sh ż=zh ź=zh cz=ch ć=ch dż=j dź=j c=ts ń=ny ni=n ł=w w=v j=y x=ks")
    private val HARD = setOf("s", "z", "t", "k", "p")
    override fun syllable(s: List<Respell.S>, before: Respell.S?, loud: Boolean) = s.indices.joinToString("") { k ->
        val x = s[k]; val prev = s.getOrNull(k - 1) ?: before
        // so that s + h isn't read as "sh", and ah + h is heard at all
        if (x.c == "h" && (prev?.c in HARD || (prev?.v != null && s.getOrNull(k + 1)?.v == null))) "kh"
        else x.v?.let { V.getValue(it) } ?: C[x.c] ?: x.c!!
    }
}

/**
 * A language that writes with letters. Tables name Polish sounds as Respell does; a sound that is missing keeps its letter.
 * [coda]: after the vowel. [glide]: j between a consonant and a vowel. [fit]: what the language's own spelling rules ask for.
 */
internal class Letters(vowels: String, consonants: String, coda: String = "", private val glide: String? = null, private val fit: (String) -> String = { it }) : Spelling() {
    private val v = table(vowels); private val c = table(consonants); private val end = if (coda.isEmpty()) emptyMap() else table(coda)
    override fun syllable(s: List<Respell.S>, before: Respell.S?, loud: Boolean): String {
        val at = s.indexOfFirst { it.v != null }
        return fit(s.indices.joinToString("") { k ->
            val x = s[k]; val name = if (x.c == "ni") "ń" else x.c
            when {
                x.v != null -> v.getValue(x.v)
                at in 0 until k && name in end -> end.getValue(name!!)
                name == "j" && glide != null && k > 0 && k < at -> glide
                else -> c[name] ?: name!!
            }
        })
    }

    companion object {
        private fun swap(vararg r: Pair<String, String>): (String) -> String { val x = r.map { Regex(it.first) to it.second }; return { t -> x.fold(t) { a, (from, to) -> from.replace(a, to) } } }
        private val norwegian = Letters("a=a e=e i=i y=i o=å u=o ą=ån ę=en ąm=åm ęm=em au=ao",
            "w=v ł=w sz=sj ś=sj ż=zj ź=zj c=ts cz=tsj ć=tsj dż=dzj dź=dzj ń=nj h=kh x=ks", "ł=o j=i", "i", swap("oo" to "o"))
        val all: Map<String, Spelling> = mapOf(
            // ъ is not used: y is и, as Bulgarian writes Polish names
            "bg" to Letters("a=а e=е i=и y=и o=о u=у ą=он ę=ен ąm=ом ęm=ем au=ау",
                "b=б c=ц ć=ч cz=ч d=д dz=дз dź=дж dż=дж f=ф g=г h=х j=й k=к l=л ł=у m=м n=н ń=нь p=п r=р s=с ś=ш sz=ш t=т w=в z=з ź=ж ż=ж x=кс",
                fit = swap("ньи" to "ни", "ньа" to "ня", "ньу" to "ню", "(?<=[бвгдзклмнпрстфх])йо" to "ьо", "(?<=[бвгдзклмнпрстфх])йе" to "ие", "йа" to "я", "йу" to "ю")),
            "cy" to Letters("a=a e=e i=i y=y o=o u=w ą=on ę=en ąm=om ęm=em au=aw",
                "w=f f=ff k=c ł=w sz=sh ś=sh ż=zh ź=zh c=ts cz=tsh ć=tsh dż=j dź=j j=i ń=ni h=ch x=cs", "ń=in", fit = swap("ni(?=i)" to "n", "iin$" to "in", "yin$" to "yn")),
            "de" to Letters("a=a e=ä i=ie y=i o=o u=u ą=on ę=en ąm=om ęm=em au=au",
                "w=w ł=u s=ß z=s sz=sch ś=sch ż=sh ź=sh c=z dz=ds cz=tsch ć=tsch dż=dsh dź=dsh ń=nj h=ch x=x", "s=s",
                fit = swap("^ch(?=[aäiou])" to "h", "äu" to "äo", "ieu" to "iu", "ä(?=[^oj])" to "e", "ie(?=j)" to "i")),
            "es" to Letters("a=a e=e i=i y=i o=o u=u ą=on ę=en ąm=om ęm=em au=au",
                "w=v ł=w sz=sh ś=sh ż=zh ź=zh c=ts cz=ch ć=ch dż=dzh dź=dzh ń=ñ j=y h=j x=ks", "ł=u j=i", "i", swap("g(?=[ei])" to "gu")),
            "fr" to Letters("a=a e=è i=i y=é o=o u=ou ą=on ę=in ąm=om ęm=im au=aou",
                "w=v ł=w sz=ch ś=ch ż=j ź=j c=ts cz=tch ć=tch dż=dj dź=dj ń=gn j=y h=kh x=ks", "ł=ou j=ï n=nn m=mm s=ss", "i", swap("g(?=[eéèi])" to "gu", "iin" to "ien", "iim" to "iem", "ouou$" to "ou")),
            // ʃ ʧ ʤ stand for sc, c and g until the next letter is known
            "it" to Letters("a=a e=e i=i y=i o=o u=u ą=on ę=en ąm=om ęm=em au=au",
                "w=v ł=w sz=ʃ ś=ʃ ż=j ź=j c=ts cz=ʧ ć=ʧ dż=ʤ dź=ʤ ń=gn j=i h=kh x=ks", "ł=u",
                fit = swap("g(?=[eiʤ])" to "gh", "ʃ(?=[ei])" to "sc", "ʃ(?=[aou])" to "sci", "ʃ" to "sc’", "ʧ(?=[ei])" to "c", "ʧ(?=[aou])" to "ci", "ʧ" to "c’", "ʤ(?=[ei])" to "g", "ʤ(?=[aou])" to "gi", "ʤ" to "g’")),
            "nb" to norwegian, "nn" to norwegian,
            "pt-BR" to Letters("a=a e=é i=i y=ê o=ó u=u ą=on ę=en ąm=om ęm=em au=au",
                "w=v ł=w sz=ch ś=ch ż=j ź=j c=ts cz=tch ć=tch dż=dj dź=dj ń=nh j=y h=rr x=ks", "ł=u j=i", "i", swap("g(?=[eéêi])" to "gu", "é(?=[nm])" to "e", "ó(?=[nm])" to "o")),
            "vi" to Letters("a=a e=e i=i y=ư o=o u=u ą=on ę=en ąm=om ęm=em au=ao",
                "d=đ f=ph w=v ł=w s=x sz=sh ś=sh ż=zh ź=zh c=ts cz=ch ć=ch dż=j dź=j ń=nh j=y h=kh x=kx", "ł=u j=i", "i", swap("g(?=[ei])" to "gh", "(?<=[ae])u$" to "o", "ph(?![aeiouư])" to "f")),
            // as pinyin where it can: x, q, j are followed by i
            "zh-Hans" to Letters("a=a e=ê i=i y=ï o=o u=u ą=ong ę=en ąm=om ęm=em au=ao",
                "w=v ł=w sz=sh ś=x ż=r ź=r r=rr cz=ch ć=q dż=zh dź=j ń=ni j=y x=ks", "ł=u j=i ń=n", "i", swap("([xqj])(?=[aêoue])" to "$1i", "nii" to "ni", "(?<=a)u$" to "o")))
    }
}

/** Japanese: whole kana, without hyphens; a stressed syllable that ends in a vowel is written long. */
internal object Kana : Spelling("") {
    private val ROWS = """ア イ ウ エ オ イ|p パ ピ プ ペ ポ プィ|b バ ビ ブ ベ ボ ブィ|t タ ティ トゥ テ ト ティ|d ダ ディ ドゥ デ ド ディ|k カ キ ク ケ コ クィ|g ガ ギ グ ゲ ゴ グィ|f ファ フィ フ フェ フォ フィ
        |w ヴァ ヴィ ヴ ヴェ ヴォ ヴィ|s サ スィ ス セ ソ スィ|z ザ ズィ ズ ゼ ゾ ズィ|sz シャ シ シュ シェ ショ シ|ż ジャ ジ ジュ ジェ ジョ ジ|c ツァ ツィ ツ ツェ ツォ ツィ|dz ヅァ ヅィ ヅ ヅェ ヅォ ヅィ
        |cz チャ チ チュ チェ チョ チ|dż ヂャ ヂ ヂュ ヂェ ヂョ ヂ|h ハ ヒ フ ヘ ホ ヒ|m マ ミ ム メ モ ムィ|n ナ ニ ヌ ネ ノ ヌィ|ń ニャ ニ ニュ ニェ ニョ ニ|r ラ リ ル レ ロ ルィ|l ラ リ ル レ ロ ルィ|ł ワ ウィ ウ ウェ ウォ ウィ|j ヤ イ ユ イェ ヨ イ"""
        .split('|').map { it.trim().split(' ') }.associate { r -> if (r.size == 6) "" to r else r[0] to r.drop(1) }
        .let { it + mapOf("ś" to it.getValue("sz"), "ź" to it.getValue("ż"), "ć" to it.getValue("cz"), "dź" to it.getValue("dż"), "ni" to it.getValue("ń"), "x" to it.getValue("s").map { k -> "ク$k" }) }
    private val ALONE = table("p=プ b=ブ t=ト d=ド k=ク g=グ f=フ w=ヴ s=ス z=ズ sz=シュ ś=シ ż=ジュ ź=ジ c=ツ dz=ヅ cz=チュ ć=チ dż=ヂュ dź=ヂ h=フ m=ム n=ン r=ル l=ル ł=ウ j=イ x=クス")
    override fun syllable(s: List<Respell.S>, before: Respell.S?, loud: Boolean): String {
        val out = StringBuilder(); var k = 0
        fun vowel(c: String, v: String) {
            val r = ROWS.getValue(c); val o = v[0]
            out.append(r["aiueoy".indexOf(if (o == 'ą') 'o' else if (o == 'ę') 'e' else o)])
            if (v == "au") out.append('ウ') else if (v.length == 2 || o == 'ą' || o == 'ę') out.append('ン') else if (loud && k == s.size - 1) out.append('ー')
        }
        while (k < s.size) {
            val x = s[k]; val n = s.getOrNull(k + 1)
            if (x.v != null) vowel("", x.v)
            else if (n?.v != null) { k++; vowel(x.c!!, n.v) }
            else if (n?.c == "j" && s.getOrNull(k + 2)?.v != null) { // pies: ピェス
                k += 2; val v = s[k].v!!; val i = ROWS.getValue(x.c!!)[1]
                val small = if (i.length > 1) mapOf('a' to "ヤ", 'u' to "ユ", 'e' to "エ", 'o' to "ヨ") else mapOf('a' to "ャ", 'u' to "ュ", 'e' to "ェ", 'o' to "ョ")
                val o = if (v[0] == 'ą') 'o' else if (v[0] == 'ę') 'e' else v[0]
                if (o == 'i' || o == 'y') out.append(i).append('イ') else out.append(i).append(small.getValue(o))
                if (v == "au") out.append('ウ') else if (v.length == 2 || v == "ą" || v == "ę") out.append('ン') else if (loud && k == s.size - 1) out.append('ー')
            } else {
                val last = s.getOrNull(k - 1)?.v
                out.append(when {
                    x.c == "ń" || x.c == "ni" -> if (last == "i" || last == "y") "ン" else "イン"
                    x.c == "h" && last == "a" -> "ハ"
                    x.c == "h" && last == "o" -> "ホ"
                    x.c == "h" && (last == "i" || last == "e" || last == "y") -> "ヒ"
                    x.c == "m" && (n?.c == "p" || n?.c == "b") -> "ン"
                    else -> ALONE.getValue(x.c!!)
                })
            }
            k++
        }
        return out.toString()
    }
}
