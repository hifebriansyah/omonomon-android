package id.situs.omonomon

import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

// The rules of app/features/games/progress.ts, quests.ts, achievements.ts and cosmetics.ts of the website, without the games: candles, bond XP,
// quests, the streak, badges and the shop. What is saved has the same shape as there (ghostgame:v1).

/** What counts today only. */
data class Daily(val date: String, val messages: Int = 0, val chatWith: Map<String, Int> = emptyMap(), val chatXp: Map<String, Int> = emptyMap(), val bondXp: Int = 0, val done: List<String> = emptyList())

data class Progress(
    /** All candles ever earned; what is left is [balance]. */
    val candles: Int = 0,
    val spent: Int = 0,
    val owned: List<String> = emptyList(),
    /** What is worn, by [Kind.code]. */
    val equipped: Map<String, String> = emptyMap(),
    /** Bond XP by ghost. */
    val bond: Map<String, Int> = emptyMap(),
    val streak: Int = 0,
    val streakDay: String = "",
    val bestStreak: Int = 0,
    val badges: List<String> = emptyList(),
    val comments: Int = 0,
    val loves: Int = 0,
    val daily: Daily = Daily(""),
) {
    val balance get() = maxOf(0, candles - spent)

    /** The streak still counts when its last day was yesterday. */
    fun streakOn(date: LocalDate): Int = if (streakDay == date.toString() || streakDay == date.minusDays(1).toString()) streak else 0

    fun level(ghost: String): Int = levelOf(bond[ghost] ?: 0)

    fun worn(kind: Kind): String? = equipped[kind.code]?.takeIf { it.isNotEmpty() && it != "none" }

    /** Today's counters start again on a new day. */
    fun on(date: LocalDate): Progress = if (daily.date == date.toString()) this else copy(daily = Daily(date.toString()))

    fun toJson(): String = JSONObject()
        .put("candles", candles).put("spent", spent).put("owned", JSONArray(owned)).put("equipped", JSONObject(equipped)).put("bond", JSONObject(bond))
        .put("streak", JSONObject().put("count", streak).put("last", streakDay)).put("bestStreak", bestStreak).put("badges", JSONArray(badges))
        .put("social", JSONObject().put("comments", comments).put("loves", loves))
        .put(
            "daily",
            JSONObject().put("date", daily.date).put("messages", daily.messages).put("chatWith", JSONObject(daily.chatWith)).put("chatXp", JSONObject(daily.chatXp))
                .put("bondXp", daily.bondXp).put("done", JSONArray(daily.done)),
        ).toString()

    companion object {
        fun parse(json: String): Progress {
            val o = JSONObject(json)
            val streak = o.optJSONObject("streak") ?: JSONObject()
            val social = o.optJSONObject("social") ?: JSONObject()
            val daily = o.optJSONObject("daily") ?: JSONObject()
            return Progress(
                candles = o.optInt("candles"),
                spent = o.optInt("spent"),
                owned = o.optJSONArray("owned")?.strings().orEmpty(),
                equipped = o.optJSONObject("equipped")?.let { e -> e.keys().asSequence().associateWith { e.getString(it) } }.orEmpty(),
                bond = numbers(o.optJSONObject("bond")),
                streak = streak.optInt("count"),
                streakDay = streak.optString("last"),
                bestStreak = o.optInt("bestStreak"),
                badges = o.optJSONArray("badges")?.strings().orEmpty(),
                comments = social.optInt("comments"),
                loves = social.optInt("loves"),
                daily = Daily(daily.optString("date"), daily.optInt("messages"), numbers(daily.optJSONObject("chatWith")), numbers(daily.optJSONObject("chatXp")), daily.optInt("bondXp"), daily.optJSONArray("done")?.strings().orEmpty()),
            )
        }

        private fun numbers(o: JSONObject?): Map<String, Int> = o?.let { n -> n.keys().asSequence().associateWith { n.getInt(it) } }.orEmpty()
    }
}

/** The XP a level starts at, from level 1 on. */
val LEVELS = listOf(0, 50, 120, 210, 320, 450, 600, 770, 960, 1170)
private const val XP_PER_MESSAGE = 2
private const val DAILY_CHAT_XP = 20 // for one ghost
const val ALL_DONE_BONUS = 10
const val GREETING_LEVEL = 2 // from here on she sometimes greets you with a line of her own
const val MOOD_LEVEL = 4 // ... and her status line shows her mood
const val GHOST_STAGE_LEVEL = 5 // ... and her stage has her own look
const val RIBBON_LEVEL = 8 // ... and her ribbon frame is yours

fun levelOf(xp: Int): Int = LEVELS.indexOfLast { xp >= it }.coerceAtLeast(0) + 1

/** How far through the current level, 0 to 1. */
fun levelPart(xp: Int): Float {
    val level = levelOf(xp)
    if (level >= LEVELS.size) return 1f
    val from = LEVELS[level - 1]
    return (xp - from).toFloat() / (LEVELS[level] - from)
}

// ---- quests ----

enum class Count { MESSAGES, CHAT_WITH, BOND_XP }

data class Quest(val id: String, val counts: Count, val target: Int, val reward: Int, val text: Both<String>, val ghost: String? = null) {
    fun have(daily: Daily): Int = when (counts) {
        Count.MESSAGES -> daily.messages
        Count.CHAT_WITH -> daily.chatWith[ghost] ?: 0
        Count.BOND_XP -> daily.bondXp
    }
}

// The website has a third row, about the games. The number of the row is part of a quest's id.
private val QUESTS = mapOf(
    0 to listOf(
        Quest("", Count.MESSAGES, 3, 5, Both("Send 3 messages", "Kirim 3 pesan")),
        Quest("", Count.CHAT_WITH, 2, 5, Both("Send 2 messages to {name}", "Kirim 2 pesan ke {name}")),
        Quest("", Count.MESSAGES, 5, 6, Both("Send 5 messages", "Kirim 5 pesan")),
    ),
    2 to listOf(
        Quest("", Count.BOND_XP, 20, 5, Both("Earn 20 bond XP", "Dapatkan 20 XP ikatan")),
        Quest("", Count.BOND_XP, 30, 6, Both("Earn 30 bond XP", "Dapatkan 30 XP ikatan")),
        Quest("", Count.BOND_XP, 40, 8, Both("Earn 40 bond XP", "Dapatkan 40 XP ikatan")),
    ),
)

/** The quests of a day: the same for everyone, picked from the date. */
fun questsOf(date: LocalDate, ghosts: List<Ghost>): List<Quest> {
    val n = date.toEpochDay().toInt()
    return QUESTS.map { (row, pool) ->
        val i = (n + row) % pool.size
        val quest = pool[i].copy(id = "q$row$i")
        if (quest.counts != Count.CHAT_WITH || ghosts.isEmpty()) return@map quest
        val ghost = ghosts[n % ghosts.size]
        quest.copy(ghost = ghost.id, text = Both(quest.text.en.replace("{name}", ghost.name), quest.text.id.replace("{name}", ghost.name)))
    }
}

// ---- badges ----

/** The badges that can be earned without the games. */
val BADGES: List<Pair<String, (Progress) -> Boolean>> = listOf(
    "streak-3" to { p -> p.bestStreak >= 3 },
    "streak-7" to { p -> p.bestStreak >= 7 },
    "streak-14" to { p -> p.bestStreak >= 14 },
    "candles-100" to { p -> p.candles >= 100 },
    "candles-500" to { p -> p.candles >= 500 },
    "candles-1000" to { p -> p.candles >= 1000 },
    "comments-10" to { p -> p.comments >= 10 },
    "first-love" to { p -> p.loves >= 1 },
    "bond-3-all" to { p -> HOUSE.all { p.level(it) >= 3 } },
    "bond-10" to { p -> p.bond.values.any { levelOf(it) >= 10 } },
    "bond-5" to { p -> p.bond.values.any { levelOf(it) >= 5 } },
    "bond-5-all" to { p -> HOUSE.all { p.level(it) >= 5 } },
)
private val HOUSE = listOf("1", "2", "3", "4")

// ---- what happens ----

/** Good news to tell the visitor. */
data class News(val level: Int? = null, val quests: List<Quest> = emptyList(), val allDone: Boolean = false, val badges: List<String> = emptyList())

private fun Progress.settle(): Pair<Progress, List<String>> {
    val earned = BADGES.filter { (id, rule) -> id !in badges && rule(this) }.map { it.first }
    val ribbons = bond.filter { (id, xp) -> id in HOUSE && levelOf(xp) >= RIBBON_LEVEL }.keys.map { "frame-ribbon-$it" }.filter { it !in owned }
    return copy(badges = badges + earned, owned = owned + ribbons) to earned
}

/** A message to a ghost: a little bond XP, and the quests go on. */
fun Progress.chatted(ghost: String, date: LocalDate, ghosts: List<Ghost>): Pair<Progress, News> {
    val before = level(ghost)
    var p = on(date)
    val had = p.daily.chatXp[ghost] ?: 0
    val xp = minOf(XP_PER_MESSAGE, maxOf(0, DAILY_CHAT_XP - had))
    p = p.copy(
        bond = if (xp > 0) p.bond + (ghost to (p.bond[ghost] ?: 0) + xp) else p.bond,
        daily = p.daily.copy(
            messages = p.daily.messages + 1,
            chatWith = p.daily.chatWith + (ghost to (p.daily.chatWith[ghost] ?: 0) + 1),
            chatXp = if (xp > 0) p.daily.chatXp + (ghost to had + xp) else p.daily.chatXp,
            bondXp = p.daily.bondXp + xp,
        ),
    )
    val quests = questsOf(date, ghosts)
    val completed = quests.filter { it.id !in p.daily.done && it.have(p.daily) >= it.target }
    val done = p.daily.done + completed.map { it.id }
    val allDone = completed.isNotEmpty() && "all" !in done && quests.all { it.id in done }
    p = p.copy(candles = p.candles + completed.sumOf { it.reward } + if (allDone) ALL_DONE_BONUS else 0, daily = p.daily.copy(done = if (allDone) done + "all" else done))
    // the first finished quest of a day keeps the streak, or starts one
    if (completed.isNotEmpty() && p.streakDay != date.toString()) {
        val count = if (p.streakDay == date.minusDays(1).toString()) p.streak + 1 else 1
        p = p.copy(streak = count, streakDay = date.toString(), bestStreak = maxOf(p.bestStreak, count))
    }
    val (settled, badges) = p.settle()
    return settled to News(settled.level(ghost).takeIf { it > before }, completed, allDone, badges)
}

fun Progress.commented(): Pair<Progress, News> = copy(comments = comments + 1).settle().let { (p, badges) -> p to News(badges = badges) }

fun Progress.loved(): Pair<Progress, News> = copy(loves = loves + 1).settle().let { (p, badges) -> p to News(badges = badges) }

// ---- the shop ----

enum class Kind(val code: String, val title: String) { STAGE("stage", "shopStage"), BUBBLE("bubble", "shopBubble"), FRAME("frame", "shopFrame"), ROOM("room", "shopRoom") }

/** [price] is null for a reward: it is in the shop only once it is yours. */
data class Item(val id: String, val kind: Kind, val price: Int?)

val ITEMS: List<Item> = listOf(
    Item("stage-stripes", Kind.STAGE, 60),
    Item("stage-grid", Kind.STAGE, 80),
    Item("stage-stars", Kind.STAGE, 120),
    Item("stage-dusk", Kind.STAGE, 180),
    Item("bubble-mint", Kind.BUBBLE, 50),
    Item("bubble-rose", Kind.BUBBLE, 50),
    Item("bubble-sky", Kind.BUBBLE, 50),
    Item("bubble-night", Kind.BUBBLE, 150),
    Item("frame-gold", Kind.FRAME, 100),
    Item("frame-ember", Kind.FRAME, 120),
    Item("frame-moon", Kind.FRAME, 150),
    Item("frame-rainbow", Kind.FRAME, 250),
    Item("furn-lamp", Kind.ROOM, 60),
    Item("furn-rug", Kind.ROOM, 80),
    Item("furn-poster", Kind.ROOM, 70),
    Item("furn-plant", Kind.ROOM, 70),
    Item("furn-window", Kind.ROOM, 120),
    Item("furn-bed", Kind.ROOM, 150),
) + HOUSE.map { Item("frame-ribbon-$it", Kind.FRAME, null) }

/** Null when there are not enough candles (or it is already owned). A new look is worn at once. */
fun Progress.buy(item: Item): Progress? {
    if (item.id in owned || item.price == null || balance < item.price) return null
    return copy(spent = spent + item.price, owned = owned + item.id, equipped = if (item.kind == Kind.ROOM) equipped else equipped + (item.kind.code to item.id))
}

/** Wears an owned look, or none with null. */
fun Progress.wear(kind: Kind, id: String?): Progress = if (id != null && id !in owned) this else copy(equipped = equipped + (kind.code to (id ?: "none")))
