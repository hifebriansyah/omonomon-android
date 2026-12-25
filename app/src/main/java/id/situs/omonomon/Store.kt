package id.situs.omonomon

import android.content.Context
import androidx.core.content.edit
import java.util.Locale
import java.util.UUID
import org.json.JSONArray

/** Everything the app keeps on the phone. The names and shapes are the website's (app/lib/storage.ts). */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("omonomon", Context.MODE_PRIVATE)

    private fun text(key: String): String? = prefs.getString(key, null)

    private fun save(key: String, value: String?) = prefs.edit { if (value == null) remove(key) else putString(key, value) }

    /** Something saved that cannot be read counts as not there. */
    private fun <T> read(key: String, parse: (String) -> T): T? = text(key)?.let { runCatching { parse(it) }.getOrNull() }

    /** The chosen language; until then the phone's: Indonesian or else English. */
    var lang: Lang
        get() = Lang.entries.find { it.code == text("ghostlang") } ?: if (Locale.getDefault().language in setOf("id", "in")) Lang.ID else Lang.EN
        set(value) = save("ghostlang", value.code)

    fun chat(ghost: String): List<ChatMessage> = read("ghostchat:v1:$ghost", ::parseChat).orEmpty()

    fun saveChat(ghost: String, messages: List<ChatMessage>?) = save("ghostchat:v1:$ghost", messages?.let(::saveChat))

    /** Whether a chat was left with its history open. */
    fun historyOpen(ghost: String): Boolean = text("ghostmode:v1:$ghost") == "history"

    fun setHistoryOpen(ghost: String, open: Boolean) = save("ghostmode:v1:$ghost", if (open) "history" else null)

    /** When this visitor first met a ghost: the time of her greeting. */
    fun firstSeen(ghost: String): Long = text("ghostseen:v1:$ghost")?.toLongOrNull() ?: System.currentTimeMillis().also { save("ghostseen:v1:$ghost", it.toString()) }

    var progress: Progress
        get() = read("ghostgame:v1", Progress::parse) ?: Progress()
        set(value) = save("ghostgame:v1", value.toJson())

    /** The loved whispers with their texts, newest love first: the feed may forget them, this list does not. */
    var loved: List<Whisper>
        get() = read("ghostloved:v1") { JSONArray(it).objects().map(::parseWhisper) }.orEmpty()
        set(value) = save("ghostloved:v1", JSONArray(value.take(200).map(Whisper::toJson)).toString())

    /** The time of the newest whisper that was seen. */
    var whisperSeen: Long
        get() = text("ghostwhisper:seen")?.toLongOrNull() ?: 0
        set(value) = save("ghostwhisper:seen", value.toString())

    /** The name beside your comments. */
    var nickname: String
        get() = text("ghostnick") ?: randomNickname().also { nickname = it }
        set(value) = save("ghostnick", value)

    /** A random id, sent with comments and loves so that you can take them back; the server keeps only a hash of it. */
    val device: String by lazy { text("ghostdevice") ?: (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "").take(32).also { save("ghostdevice", it) } }

    /** The numbers of your own comments. */
    var mine: Set<Int>
        get() = read("ghostmine") { a -> JSONArray(a).let { list -> List(list.length()) { list.getInt(it) } }.toSet() }.orEmpty()
        set(value) = save("ghostmine", JSONArray(value.toList().takeLast(300)).toString())
}

private val NICKNAME = Regex("""^[\p{L}\p{N} _-]{2,24}$""")
private val ADJECTIVES = listOf("Sleepy", "Quiet", "Foggy", "Dusty", "Silver", "Moonlit", "Tiny", "Shy", "Cold", "Cozy", "Drowsy", "Pale")
private val NOUNS = listOf("Moth", "Lantern", "Candle", "Owl", "Bat", "Kitten", "Petal", "Pumpkin", "Raven", "Spider", "Willow", "Cobweb")

fun randomNickname(): String = "${ADJECTIVES.random()} ${NOUNS.random()} ${(10..99).random()}"

/** The cleaned nickname, or null when it is not allowed. */
fun cleanNickname(value: String): String? = value.replace(Regex("""\s+"""), " ").trim().takeIf { NICKNAME.matches(it) }

/** The address a whisper is shared as; the website gives it its own preview. */
fun shareUrl(whisper: Whisper, slug: String?, lang: Lang): String = "${Content.SITE}/whispers/${slug?.let { "$it/" }.orEmpty()}?n=${whisper.n}${if (lang == Lang.EN) "&lang=en" else ""}"
