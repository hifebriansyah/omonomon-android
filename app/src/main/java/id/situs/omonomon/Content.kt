package id.situs.omonomon

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

enum class Lang(val code: String) { EN("en"), ID("id") }

/** A text (or a list of them) in both languages. */
data class Both<T>(val en: T, val id: T) {
    operator fun get(lang: Lang): T = if (lang == Lang.ID) id else en
}

/** One of the four ghosts (characters.json of the website). [id] is a number as text and never changes. */
data class Ghost(
    val id: String,
    val name: String,
    val slug: String,
    val accent: Long,
    val status: Both<String>,
    val greeting: Both<String>,
    val bondGreetings: Both<List<String>>,
    val fallback: Both<List<String>>,
    val busy: Both<List<String>>,
    val moods: Both<List<String>>,
    val tagline: Both<String>,
    val description: Both<String>,
)

/** A ghost's story, open from bond [level] on. */
data class Story(val level: Int, val title: Both<String>, val text: Both<String>)

/** The texts of the website in one language (app/i18n). */
class Texts(val lang: Lang, private val all: JSONObject) {
    /** {{x}} in the text is filled in from [values]. */
    operator fun invoke(key: String, vararg values: Pair<String, Any>): String = values.fold(all.getString(key)) { text, (name, value) -> text.replace("{{$name}}", value.toString()) }

    /** A text with a number in it, which may have another form for one. */
    fun count(key: String, count: Int): String = invoke(if (count == 1 && all.has("${key}_one")) "${key}_one" else "${key}_other", "count" to count)

    fun title(level: Int): String = all.getJSONArray("titles").optString(level - 1)

    /** A badge's name and how to get it. */
    fun badge(id: String): Pair<String, String> = all.getJSONObject("badges").getJSONArray(id).let { it.getString(0) to it.getString(1) }

    fun item(id: String): String? = all.getJSONObject("shopItems").optString(id).ifEmpty { null }

    /** The few words only the apps need. */
    val cancel = if (lang == Lang.ID) "Batal" else "Cancel"
}

class Content(val ghosts: List<Ghost>, val trouble: Both<String>, val stories: Map<String, List<Story>>, private val texts: Map<Lang, Texts>) {
    fun texts(lang: Lang): Texts = texts.getValue(lang)

    fun ghost(id: String?): Ghost? = ghosts.find { it.id == id }

    companion object {
        const val SITE = "https://omonomon.securhat.com"

        fun load(context: Context) = parse { name -> context.assets.open(name).bufferedReader().use { it.readText() } }

        fun load(folder: File) = parse { File(folder, it).readText() }

        private fun parse(read: (String) -> String): Content {
            val file = JSONObject(read("characters.json"))
            val stories = JSONObject(read("stories.json"))
            return Content(
                ghosts = file.getJSONArray("characters").objects().map(::ghost),
                trouble = file.getJSONObject("trouble").both(),
                stories = stories.keys().asSequence().associateWith { id -> stories.getJSONArray(id).objects().map { Story(it.getInt("level"), it.getJSONObject("title").both(), it.getJSONObject("text").both()) } },
                texts = Lang.entries.associateWith { Texts(it, JSONObject(read("text-${it.code}.json"))) },
            )
        }

        private fun ghost(o: JSONObject): Ghost {
            val seo = o.getJSONObject("seo")
            val seoId = seo.getJSONObject("id")
            val name = o.getString("name")
            return Ghost(
                id = o.getString("id"),
                name = name,
                slug = o.getString("slug"),
                accent = 0xFF000000 or o.getString("accent").removePrefix("#").toLong(16),
                status = Both(o.getString("status"), o.getString("statusId")),
                greeting = o.getJSONObject("greeting").both(),
                bondGreetings = o.getJSONObject("bondGreetings").lists(),
                fallback = o.getJSONObject("fallback").lists(),
                busy = o.getJSONObject("busy").lists(),
                moods = o.getJSONObject("moods").lists(),
                tagline = Both(seo.getString("tagline"), seoId.getString("tagline")),
                description = Both(seo.getString("description").replace("{name}", name), seoId.getString("description").replace("{name}", name)),
            )
        }
    }
}

fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

fun JSONArray.strings(): List<String> = List(length()) { getString(it) }

/** A text that may be missing or null. */
fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifEmpty { null }

private fun JSONObject.both() = Both(getString("en"), getString("id"))

private fun JSONObject.lists() = Both(getJSONArray("en").strings(), getJSONArray("id").strings())
