package id.situs.omonomon

import android.app.Application
import android.text.format.DateFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The feed. [error]: the last load did not work. */
data class Feed(val items: List<Whisper> = emptyList(), val more: Boolean = false, val loading: Boolean = false, val error: Boolean = false, val waiting: List<Whisper> = emptyList(), val loaded: Boolean = false)

/** The comments under a whisper; [items] is null until they are loaded. [status] is the key of a text. */
data class Comments(val items: List<Comment>? = null, val status: String = "", val sending: Boolean = false, val draft: String = "")

/** One whisper on its own page. */
data class Single(val whisper: Whisper? = null, val gone: Boolean = false)

sealed interface Route {
    data object Home : Route
    data class Chat(val ghost: Ghost) : Route
    data class Profile(val ghost: Ghost) : Route
    data class OneWhisper(val n: Int) : Route
    data object Loved : Route
    data object Room : Route
    data object Privacy : Route
}

enum class Tab { CHATS, WHISPERS, ME }

/** A page that is open. The number keeps apart two pages of the same kind. */
data class Entry(val id: Int, val route: Route)

class AppModel(app: Application) : AndroidViewModel(app) {
    val content = Content.load(app)
    private val store = Store(app)

    // ---- where the visitor is ----

    var tab by mutableStateOf(Tab.WHISPERS)
    var stack by mutableStateOf(listOf(Entry(0, Route.Home)))
        private set
    private var opened = 0

    fun open(route: Route) {
        if (stack.last().route == route) return
        stack = stack + Entry(++opened, route)
    }

    fun back() {
        if (stack.size > 1) stack = stack.dropLast(1)
    }

    fun openTab(value: Tab) {
        tab = value
        stack = stack.take(1)
    }

    // ---- language, and the visitor ----

    var lang by mutableStateOf(store.lang)
        private set
    val t: Texts get() = content.texts(lang)
    val clock: Clock get() = Clock(lang, DateFormat.is24HourFormat(getApplication()))

    fun choose(value: Lang) {
        lang = value
        store.lang = value
    }

    var nickname by mutableStateOf(store.nickname)
        private set

    /** False when the name is not allowed. */
    fun rename(value: String): Boolean {
        nickname = cleanNickname(value) ?: return false
        store.nickname = nickname
        return true
    }

    // ---- progress, and good news ----

    var progress by mutableStateOf(store.progress.on(LocalDate.now()))
        private set
    val quests: List<Quest> get() = questsOf(LocalDate.now(), content.ghosts)

    /** Lines to show for a moment. */
    var toast by mutableStateOf<List<String>>(emptyList())

    private fun keep(value: Progress) {
        progress = value
        store.progress = value
    }

    fun buy(item: Item): Boolean = progress.buy(item)?.let(::keep) != null

    fun wear(kind: Kind, id: String?) = keep(progress.wear(kind, id))

    private fun book(result: Pair<Progress, News>, ghost: Ghost? = null) {
        keep(result.first)
        val news = result.second
        toast = buildList {
            if (news.level != null && ghost != null) add(t("bondLevelUp", "name" to ghost.name, "level" to news.level, "title" to t.title(news.level)))
            news.quests.forEach { add(t("questDone", "label" to it.text[lang], "candles" to it.reward)) }
            if (news.allDone) add(t("allQuestsDone", "bonus" to ALL_DONE_BONUS))
            news.badges.forEach { add(t("badgeUnlocked", "name" to t.badge(it).first)) }
        }.ifEmpty { return }
    }

    // ---- chats ----

    private val chats = mutableStateMapOf<String, List<ChatMessage>>().apply { content.ghosts.forEach { put(it.id, store.chat(it.id)) } }
    private val pending = mutableStateMapOf<String, Int>()
    private var failures by mutableStateOf(0)
    private val greetings = mutableMapOf<String, Int?>()
    private val moods = mutableMapOf<String, Int>()

    /** The time of an answer that has not been typed out on her stage yet, by ghost. */
    val untyped = mutableStateMapOf<String, Long>()

    fun isThinking(ghost: String): Boolean = (pending[ghost] ?: 0) > 0

    /** Your chat with her, without the greeting. */
    fun chat(ghost: String): List<ChatMessage> = chats[ghost].orEmpty()

    /** The greeting goes above the messages. From a certain bond on it is sometimes one of her own lines, the same one until the app is closed. */
    fun greeting(ghost: Ghost): ChatMessage {
        val pick = greetings.getOrPut(ghost.id) { ghost.bondGreetings.en.indices.random().takeIf { progress.level(ghost.id) >= GREETING_LEVEL && listOf(true, false).random() } }
        val text = pick?.let { ghost.bondGreetings[lang].getOrNull(it) } ?: ghost.greeting[lang]
        return ChatMessage(false, text, minOf(store.firstSeen(ghost.id), chat(ghost.id).firstOrNull()?.t ?: Long.MAX_VALUE), greeting = true)
    }

    /** The line under her name. */
    fun status(ghost: Ghost): String = when {
        failures >= 3 -> content.trouble[lang]
        progress.level(ghost.id) >= MOOD_LEVEL -> ghost.moods[lang].let { it[moods.getOrPut(ghost.id) { it.indices.random() } % it.size] }
        else -> ghost.status[lang]
    }

    fun historyOpen(ghost: String): Boolean = store.historyOpen(ghost)

    fun setHistoryOpen(ghost: String, open: Boolean) = store.setHistoryOpen(ghost, open)

    fun clearChat(ghost: String) {
        chats[ghost] = emptyList()
        store.saveChat(ghost, null)
        store.setHistoryOpen(ghost, false)
        untyped.remove(ghost)
    }

    private fun say(ghost: String, message: ChatMessage) {
        val messages = (chat(ghost) + message).takeLast(MAX_SAVED)
        chats[ghost] = messages
        store.saveChat(ghost, messages)
    }

    /** The answer comes even when the visitor leaves her page meanwhile. */
    fun send(ghost: Ghost, text: String) {
        val said = text.trim().take(MAX_MESSAGE).ifEmpty { return }
        val turns = turnsOf(chat(ghost.id)).takeLast(HISTORY_TURNS) + Turn(true, said)
        say(ghost.id, ChatMessage(true, said, System.currentTimeMillis()))
        book(progress.chatted(ghost.id, LocalDate.now(), content.ghosts), ghost)
        pending[ghost.id] = (pending[ghost.id] ?: 0) + 1
        viewModelScope.launch {
            val pause = launch { delay((600L..1300L).random()) } // nobody answers at once
            var error = false
            val reply = try {
                val answer = withTimeoutOrNull(15_000) { Api.chat(ghost.id, progress.level(ghost.id), DayPart.at(System.currentTimeMillis()), turns) } ?: throw IOException("too slow")
                failures = 0
                answer
            } catch (e: IOException) {
                error = e is HttpException && e.status == 429 // too fast: she says so herself, and nothing is broken
                if (!error) failures++
                (if (error) ghost.busy else ghost.fallback)[lang].random()
            }
            pause.join()
            pending[ghost.id] = (pending[ghost.id] ?: 1) - 1
            val now = System.currentTimeMillis()
            untyped[ghost.id] = now
            say(ghost.id, ChatMessage(false, reply, now, error = error))
        }
    }

    // ---- whispers ----

    var feed by mutableStateOf(Feed())
        private set
    private var seen by mutableStateOf(store.whisperSeen)
    private var asked = 0L

    /** There are whispers the visitor has not seen: the dot on the tab. */
    val unread: Boolean get() = (feed.waiting.firstOrNull() ?: feed.items.firstOrNull())?.let { it.t > seen } == true

    fun markSeen() {
        val newest = feed.items.firstOrNull()?.t ?: return
        if (newest <= seen) return
        seen = newest
        store.whisperSeen = newest
    }

    private fun known(list: List<Whisper>) = list.filter { content.ghost(it.ghost) != null }

    /** The first page, or the next one. */
    fun loadMore() {
        if (feed.loading) return
        feed = feed.copy(loading = true, error = false)
        viewModelScope.launch {
            feed = try {
                val page = Api.whispers(before = feed.items.lastOrNull()?.n)
                asked = System.currentTimeMillis()
                val have = feed.items.map { it.n }.toSet()
                feed.copy(items = feed.items + known(page.whispers).filter { it.n !in have }, more = page.more && page.whispers.isNotEmpty(), loading = false, loaded = true)
            } catch (_: IOException) {
                feed.copy(loading = false, error = true)
            }
        }
    }

    /** Looks for newer whispers; they wait behind the "new whispers" button. */
    suspend fun checkNew(fresh: Boolean = false) {
        progress = progress.on(LocalDate.now()) // the app may stay open over midnight
        if (!feed.loaded) {
            loadMore()
            return
        }
        if (!fresh && System.currentTimeMillis() - asked < 20_000) return
        asked = System.currentTimeMillis()
        try {
            val page = Api.whispers(fresh = fresh)
            val top = feed.items.firstOrNull()?.n ?: 0
            feed = feed.copy(waiting = known(page.whispers).filter { it.n > top })
        } catch (_: IOException) {
            // offline: the next check may work
        }
    }

    /** Puts the waiting whispers on top. So many that some in between are missing: the feed starts over with them. */
    fun showWaiting() {
        val waiting = feed.waiting
        feed = if (waiting.size >= Api.PAGE_SIZE) feed.copy(items = waiting, more = true, waiting = emptyList()) else feed.copy(items = waiting + feed.items, waiting = emptyList())
        markSeen()
    }

    val singles = mutableStateMapOf<Int, Single>()

    fun openWhisper(n: Int) {
        val known = feed.items.find { it.n == n } ?: singles[n]?.whisper
        singles[n] = Single(known)
        viewModelScope.launch {
            try {
                val whisper = Api.whisper(n)
                if (whisper != null) change(whisper) else if (known == null) singles[n] = Single(gone = true)
                if (whisper != null) singles[n] = Single(whisper)
            } catch (_: IOException) {
                if (known == null) singles[n] = Single(gone = true)
            }
        }
    }

    private fun change(whisper: Whisper) {
        feed = feed.copy(items = feed.items.map { if (it.n == whisper.n) whisper else it })
        singles[whisper.n]?.let { singles[whisper.n] = Single(whisper) }
    }

    /** The newest whispers of one ghost, for her profile. Null when they could not be loaded. */
    suspend fun latestOf(ghost: String): List<Whisper>? = try {
        Api.whispers().whispers.filter { it.ghost == ghost }.take(3)
    } catch (_: IOException) {
        null
    }

    // ---- love ----

    var loved by mutableStateOf(store.loved)
        private set
    private val loveJobs = mutableMapOf<Int, Job>()

    /** Whether the server has your love, by whisper; null when it is not known (a request was cut off). */
    private val sent = mutableMapOf<Int, Boolean?>()

    /** Loves of others, once the server told them. */
    private val others = mutableStateMapOf<Int, Int>()

    fun isLoved(n: Int): Boolean = loved.any { it.n == n }

    fun loves(whisper: Whisper): Int {
        val mine = isLoved(whisper.n)
        // the count in the feed has your own love in it when the server knew of it
        return (others[whisper.n] ?: maxOf(0, whisper.loves - if (sent.getOrPut(whisper.n) { mine } == true) 1 else 0)) + if (mine) 1 else 0
    }

    private fun setLoved(whisper: Whisper, value: Boolean) {
        loved = loved.filter { it.n != whisper.n }.let { if (value) listOf(whisper) + it else it }
        store.loved = loved
    }

    /** Shown at once; only the last of several quick taps is sent. It is undone when the server cannot be reached. */
    fun love(whisper: Whisper) {
        val n = whisper.n
        val value = !isLoved(n)
        others[n] = loves(whisper) - if (value) 0 else 1
        if (n !in sent) sent[n] = !value
        setLoved(whisper, value)
        loveJobs[n]?.cancel()
        loveJobs[n] = viewModelScope.launch {
            delay(500)
            if (sent[n] == value) return@launch
            val before = sent[n]
            try {
                sent[n] = null
                val count = Api.love(n, value, store.device)
                sent[n] = value
                others[n] = maxOf(0, count - if (value) 1 else 0)
                if (value) book(progress.loved())
            } catch (e: IOException) {
                sent[n] = before ?: !value
                setLoved(whisper, sent[n] == true)
            }
        }
    }

    // ---- comments ----

    val comments = mutableStateMapOf<Int, Comments>()
    var mine by mutableStateOf(store.mine)
        private set

    private fun edit(n: Int, change: (Comments) -> Comments) {
        comments[n] = change(comments[n] ?: Comments())
    }

    private fun count(whisper: Whisper, by: Int) {
        val now = feed.items.find { it.n == whisper.n } ?: singles[whisper.n]?.whisper ?: return
        change(now.copy(comments = maxOf(0, now.comments + by)))
    }

    fun draft(n: Int, text: String) = edit(n) { it.copy(draft = text.take(MAX_MESSAGE)) }

    fun loadComments(n: Int) {
        viewModelScope.launch {
            try {
                val items = Api.comments(n)
                edit(n) { it.copy(items = items, status = "") }
            } catch (_: IOException) {
                edit(n) { if (it.items == null) it.copy(status = "commentLoadError") else it }
            }
        }
    }

    /** The comment is there at once, the ghost's answer follows. A refused comment is taken off again and its text goes back into the box. */
    fun comment(whisper: Whisper) {
        val n = whisper.n
        val said = comments[n]?.draft?.trim().orEmpty()
        if (said.isEmpty() || comments[n]?.sending == true) return
        val own = Comment(PENDING, false, nickname, null, Both(said, said), false, System.currentTimeMillis())
        edit(n) { it.copy(items = it.items.orEmpty() + own, draft = "", sending = true, status = "commentThinking") }
        count(whisper, 1)
        viewModelScope.launch {
            var refusal = "commentError"
            try {
                val (status, data) = Api.comment(n, said, own.author, store.device)
                refusal = when (status) {
                    200 -> ""
                    422 -> if (data.optBoolean("care")) "commentCare" else "commentRefused"
                    429 -> "commentLimit"
                    503 -> "commentLater"
                    else -> "commentError"
                }
                if (status == 200) {
                    val posted = parseComment(data.getJSONObject("comment"))
                    val reply = data.optJSONObject("reply")?.let(::parseComment)
                    mine = mine + posted.n
                    store.mine = mine
                    edit(n) { c -> c.copy(items = c.items.orEmpty().map { if (it === own) posted else it } + listOfNotNull(reply), sending = false, status = "") }
                    if (reply != null) count(whisper, 1)
                    book(progress.commented())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // no connection, or an answer that makes no sense
                refusal = "commentError"
            }
            if (refusal.isNotEmpty()) {
                edit(n) { c -> c.copy(items = c.items.orEmpty().filter { it !== own }, draft = c.draft.ifEmpty { said }, sending = false, status = refusal) }
                count(whisper, -1)
            }
        }
    }

    fun deleteComment(whisper: Whisper, comment: Comment) {
        viewModelScope.launch {
            try {
                Api.deleteComment(comment.n, store.device)
            } catch (_: IOException) {
                return@launch
            }
            mine = mine - comment.n
            store.mine = mine
            edit(whisper.n) { c -> c.copy(items = c.items?.map { if (it.n == comment.n) it.copy(deleted = true) else it }) }
            count(whisper, -1)
        }
    }

    companion object {
        /** The number of a comment that is still on its way. */
        const val PENDING = -1
    }
}
