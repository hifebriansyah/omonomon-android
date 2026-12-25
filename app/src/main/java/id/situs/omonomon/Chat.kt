package id.situs.omonomon

import org.json.JSONArray
import org.json.JSONObject

/** [greeting]: her first line, never saved. [error]: not a real answer (she asks you to slow down), so she is not told about it later. */
data class ChatMessage(val user: Boolean, val text: String, val t: Long?, val greeting: Boolean = false, val error: Boolean = false)

const val MAX_SAVED = 60
const val MAX_MESSAGE = 200
const val HISTORY_TURNS = 8

/** The chat as it is saved, in the shape of the website (ghostchat:v1:<id>). */
fun saveChat(messages: List<ChatMessage>): String = JSONArray(
    messages.filter { !it.greeting }.takeLast(MAX_SAVED).map { m ->
        JSONObject().put("who", if (m.user) "user" else "bot").put("text", m.text).apply {
            if (m.t != null) put("t", m.t)
            if (m.error) put("e", true)
        }
    },
).toString()

fun parseChat(json: String): List<ChatMessage> = JSONArray(json).objects().mapNotNull { o ->
    val who = o.optString("who")
    val text = o.text("text")
    if (text == null || who != "user" && who != "bot") null else ChatMessage(who == "user", text, if (o.has("t")) o.getLong("t") else null, error = o.optBoolean("e"))
}.takeLast(MAX_SAVED)

/** What a ghost is told about the chat: complete pairs of a message and its answer, without greetings and errors. */
fun turnsOf(messages: List<ChatMessage>): List<Turn> = buildList {
    var said: String? = null
    for (m in messages) {
        if (m.greeting || m.error) continue
        if (m.user) {
            said = m.text
        } else if (said != null) {
            add(Turn(true, said))
            add(Turn(false, m.text))
            said = null
        }
    }
}
