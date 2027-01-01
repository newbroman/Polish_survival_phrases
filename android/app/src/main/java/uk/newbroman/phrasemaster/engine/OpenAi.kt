package uk.newbroman.phrasemaster.engine

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uk.newbroman.phrasemaster.core.Ai
import uk.newbroman.phrasemaster.core.AiException
import uk.newbroman.phrasemaster.core.AiFault
import uk.newbroman.phrasemaster.core.Me
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** OpenAI with the person's own key. Only what they say or type for a check or a translation is sent. */
object OpenAi {
    private suspend fun post(path: String, key: String, type: String, body: ByteArray): String = withContext(Dispatchers.IO) {
        val c = try { URL("https://api.openai.com/v1/$path").openConnection() as HttpURLConnection } catch (_: IOException) { throw AiException(AiFault.UNREACHABLE) }
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $key"); c.setRequestProperty("Content-Type", type)
            c.setFixedLengthStreamingMode(body.size)
            c.outputStream.use { it.write(body) }
            val status = c.responseCode
            if (status !in 200..299) throw AiException(Ai.faultFor(status))
            c.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
        } catch (_: IOException) { throw AiException(AiFault.UNREACHABLE) } finally { c.disconnect() }
    }

    suspend fun translate(text: String, toPolish: Boolean, me: Me, key: String, language: String = "English"): String =
        Ai.translation(post("chat/completions", key, "application/json; charset=utf-8", Ai.translateBody(text, toPolish, me, language).toByteArray()))

    suspend fun transcribe(sound: File, key: String): String {
        val edge = "phrase" + System.nanoTime()
        val out = ByteArrayOutputStream()
        fun field(name: String, value: String) = out.write("--$edge\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n".toByteArray())
        field("model", Ai.LISTEN_MODEL); field("languages[]", "pl")
        out.write("--$edge\r\nContent-Disposition: form-data; name=\"file\"; filename=\"say.m4a\"\r\nContent-Type: audio/mp4\r\n\r\n".toByteArray())
        out.write(withContext(Dispatchers.IO) { sound.readBytes() })
        out.write("\r\n--$edge--\r\n".toByteArray())
        return Ai.transcript(post("audio/transcriptions", key, "multipart/form-data; boundary=$edge", out.toByteArray()))
    }
}

/** Records one try for OpenAI to check. The file is deleted straight after. */
class Recorder(private val context: Context) {
    private var rec: MediaRecorder? = null
    val file = File(context.cacheDir, "say.m4a")

    fun start(): Boolean = try {
        @Suppress("DEPRECATION") val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        rec = r
        r.setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioChannels(1); r.setAudioSamplingRate(16_000); r.setAudioEncodingBitRate(48_000)
        r.setOutputFile(file.path)
        r.prepare(); r.start()
        true
    } catch (_: Exception) { drop(); false }

    /** true when something was recorded */
    fun stop(): Boolean {
        val r = rec ?: return false
        rec = null
        val ok = runCatching { r.stop() }.isSuccess // it throws when stopped before any sound
        r.release()
        return ok && file.length() > 0
    }
    fun drop() { rec?.let { r -> runCatching { r.stop() }; r.release() }; rec = null; file.delete() }
}
