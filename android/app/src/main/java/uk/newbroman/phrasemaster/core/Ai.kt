package uk.newbroman.phrasemaster.core

import org.json.JSONArray
import org.json.JSONObject

enum class AiFault { UNREACHABLE, BAD_KEY, NO_CREDIT, OTHER }
class AiException(val fault: AiFault) : Exception(fault.name)

/** When to use OpenAI, and what is sent to it. Nothing here touches the network (engine/OpenAi does). */
object Ai {
    const val LISTEN_MODEL = "gpt-transcribe"
    const val TEXT_MODEL = "gpt-6-luna"
    private val KEY = Regex("^sk-\\S{10,}$")
    fun looksLikeKey(k: String) = KEY.matches(k)

    fun faultFor(status: Int) = when (status) { 401 -> AiFault.BAD_KEY; 429 -> AiFault.NO_CREDIT; else -> AiFault.OTHER }

    /** A refused key or an empty account won't mend itself: Google until the app restarts. Anything else: two minutes. */
    fun restUntil(fault: AiFault, now: Long) = if (fault == AiFault.BAD_KEY || fault == AiFault.NO_CREDIT) Long.MAX_VALUE else now + 120_000

    fun translateBody(text: String, toPolish: Boolean, me: Me, language: String = "English"): String {
        val who = when (me) { Me.WOMAN -> " The speaker is a woman."; Me.MAN -> " The speaker is a man."; Me.ANY -> "" }
        val ask = if (toPolish) "Translate the user's text into natural, polite, everyday Polish that a traveller would say aloud.$who Reply with the Polish only."
        else "Translate the user's Polish text into plain $language. Reply with the $language only."
        return JSONObject().put("model", TEXT_MODEL).put("reasoning_effort", "none").put("messages", JSONArray()
            .put(JSONObject().put("role", "system").put("content", ask)).put(JSONObject().put("role", "user").put("content", text))).toString()
    }
    fun translation(answer: String): String = runCatching {
        JSONObject(answer).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content").trim()
    }.getOrDefault("").ifEmpty { throw AiException(AiFault.OTHER) }
    fun transcript(answer: String): String = runCatching { JSONObject(answer).getString("text").trim() }.getOrElse { throw AiException(AiFault.OTHER) }

    /** the language of the explanations: its English name, its voice, and its code at Google Translate */
    class Tongue(val name: String, val voice: String, val google: String)
    fun tongue(code: String) = when (code) {
        "bg" -> Tongue("Bulgarian", "bg-BG", "bg"); "cy" -> Tongue("Welsh", "cy-GB", "cy"); "de" -> Tongue("German", "de-DE", "de")
        "es" -> Tongue("Spanish", "es-ES", "es"); "fr" -> Tongue("French", "fr-FR", "fr"); "it" -> Tongue("Italian", "it-IT", "it")
        "ja" -> Tongue("Japanese", "ja-JP", "ja"); "nb" -> Tongue("Norwegian (Bokmål)", "nb-NO", "no"); "nn" -> Tongue("Norwegian (Nynorsk)", "nb-NO", "no")
        "pt-BR" -> Tongue("Brazilian Portuguese", "pt-BR", "pt"); "vi" -> Tongue("Vietnamese", "vi-VN", "vi"); "zh-Hans" -> Tongue("Simplified Chinese", "zh-CN", "zh-CN")
        else -> Tongue("English", "en-GB", "en")
    }

    fun ownId(polish: String) = "own-" + Words.norm(polish).replace(' ', '-').take(60)
}
