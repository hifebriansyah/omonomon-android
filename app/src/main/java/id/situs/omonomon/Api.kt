package id.situs.omonomon

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** What a whisper is about: a page somewhere, with its picture. */
data class Link(val url: String, val title: String?, val source: String?, val thumb: String?) {
    /** The reel itself, when it is one on Instagram: without tracking, so that the Instagram app opens it. */
    private val reel = Regex("""^https://www\.instagram\.com/reels?/([\w-]{5,20})/?(?:embed/?)?(?:[?#]|$)""").find(url)?.groupValues?.get(1)
    val isVideo get() = reel != null
    val target get() = if (reel != null) "https://www.instagram.com/reel/$reel/" else url
    val from: String get() = source ?: runCatching { URI(url).host }.getOrNull() ?: url

    fun toJson(): JSONObject = JSONObject().put("url", url).put("title", title ?: JSONObject.NULL).put("source", source ?: JSONObject.NULL).put("thumb", thumb ?: JSONObject.NULL)
}

/** A short public post of a ghost. [text] falls back to English where there is no Indonesian. */
data class Whisper(val n: Int, val ghost: String, val t: Long, val text: Both<String>, val link: Link?, val comments: Int = 0, val loves: Int = 0) {
    fun toJson(): JSONObject = JSONObject().put("n", n).put("ghost", ghost).put("t", t).put("text", JSONObject().put("en", text.en).put("id", text.id)).put("link", link?.toJson() ?: JSONObject.NULL)
}

data class Comment(val n: Int, val byGhost: Boolean, val author: String, val ghost: String?, val body: Both<String>, val deleted: Boolean, val t: Long)

data class Page(val whispers: List<Whisper>, val more: Boolean)

/** One message of what a ghost is told about the chat so far. */
data class Turn(val user: Boolean, val text: String)

data class Answer(val status: Int, val data: JSONObject)

class HttpException(val status: Int) : IOException("HTTP $status")

fun parseWhisper(o: JSONObject): Whisper {
    val text = o.getJSONObject("text")
    val en = text.getString("en")
    // only https addresses are used, whatever was sent
    val link = o.optJSONObject("link")?.let { l -> l.text("url")?.takeIf { it.startsWith("https://") }?.let { Link(it, l.text("title"), l.text("source"), l.text("thumb")?.takeIf { t -> t.startsWith("https://") }) } }
    return Whisper(o.getInt("n"), o.getString("ghost"), o.getLong("t"), Both(en, text.text("id") ?: en), link, o.optInt("comments"), o.optInt("loves"))
}

fun parsePage(o: JSONObject) = Page(o.getJSONArray("whispers").objects().map(::parseWhisper), o.optBoolean("more"))

fun parseComment(o: JSONObject): Comment {
    val body = o.text("body").orEmpty()
    return Comment(o.getInt("n"), o.getString("kind") == "ghost", o.text("author").orEmpty(), o.text("ghost"), Both(body, o.text("bodyId") ?: body), o.optBoolean("deleted"), o.getLong("t"))
}

/** The website's two Workers (worker/api.js and worker/gemini.js there). */
object Api {
    const val PAGE_SIZE = 20

    suspend fun whispers(before: Int? = null, fresh: Boolean = false): Page = read {
        // x= goes past the copy that is kept for two minutes
        parsePage(ok(request("GET", "/whispers?limit=$PAGE_SIZE${before?.let { "&before=$it" }.orEmpty()}${if (fresh) "&x=${System.currentTimeMillis()}" else ""}")))
    }

    /** Null when it is gone. */
    suspend fun whisper(n: Int): Whisper? = read { request("GET", "/whispers/$n").let { if (it.status == 404) null else parseWhisper(ok(it).getJSONObject("whisper")) } }

    suspend fun comments(n: Int): List<Comment> = read { ok(request("GET", "/whispers/$n/comments")).getJSONArray("comments").objects().map(::parseComment) }

    /** The status tells what came of it: 200, 422 (refused), 429 (too many) or 503 (later). */
    suspend fun comment(n: Int, text: String, nickname: String, device: String): Answer = request("POST", "/whispers/$n/comments", JSONObject().put("text", text).put("nickname", nickname).put("device", device))

    suspend fun deleteComment(n: Int, device: String) {
        ok(request("DELETE", "/comments/$n", JSONObject().put("device", device)))
    }

    /** Gives the new number of loves. */
    suspend fun love(n: Int, loved: Boolean, device: String): Int = read { ok(request(if (loved) "PUT" else "DELETE", "/whispers/$n/love", JSONObject().put("device", device))).getInt("loves") }

    /** A ghost's answer to the last of [turns]. */
    suspend fun chat(ghost: String, bond: Int, part: DayPart, turns: List<Turn>): String = read {
        val messages = JSONArray(turns.map { JSONObject().put("role", if (it.user) "user" else "model").put("text", it.text) })
        val body = JSONObject().put("character", ghost).put("bond", bond).put("tod", part.code).put("messages", messages)
        ok(request("POST", "/", body, BuildConfig.CHAT_URL)).text("reply")?.trim()?.ifEmpty { null } ?: throw IOException("empty reply")
    }

    private fun ok(answer: Answer): JSONObject = if (answer.status == 200) answer.data else throw HttpException(answer.status)

    private inline fun <T> read(block: () -> T): T = try {
        block()
    } catch (e: JSONException) {
        throw IOException("unreadable answer", e)
    }

    private suspend fun request(method: String, path: String, body: JSONObject? = null, base: String = BuildConfig.API_URL): Answer = withContext(Dispatchers.IO) {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        // Reading blocks the thread, so cancelling has to close the connection from the side.
        val closer = launch {
            try {
                awaitCancellation()
            } finally {
                conn.disconnect()
            }
        }
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 40_000 // a comment waits for the ghost's answer
            conn.setRequestProperty("Origin", Content.SITE) // the Workers only answer their own site (ALLOWED_ORIGINS)
            conn.setRequestProperty("User-Agent", "OmonOmonAndroid/${BuildConfig.VERSION_NAME}")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = conn.responseCode
            val text = (if (status < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            Answer(status, runCatching { JSONObject(text) }.getOrDefault(JSONObject()))
        } catch (e: IOException) {
            ensureActive() // closed because of a cancel: that is not an error
            throw e
        } finally {
            closer.cancel()
        }
    }
}
