package id.situs.omonomon

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    private val content = Content.load(File("src/main/assets"))
    private val day = LocalDate.of(2026, 12, 25)

    @Test fun `the copied texts are complete in both languages`() {
        assertEquals(listOf("Pocomon", "Ngesomon", "Sundemon", "Kuntimon"), content.ghosts.map { it.name })
        for (lang in Lang.entries) {
            val t = content.texts(lang)
            BADGES.forEach { (id, _) -> assertTrue(t.badge(id).first.isNotEmpty()) }
            ITEMS.filter { it.price != null }.forEach { assertNotNull(it.id, t.item(it.id)) }
            LEVELS.indices.forEach { assertTrue(t.title(it + 1).isNotEmpty()) }
            content.ghosts.forEach { g -> assertTrue(g.greeting[lang].isNotEmpty() && g.fallback[lang].isNotEmpty() && g.busy[lang].isNotEmpty() && g.moods[lang].isNotEmpty()) }
        }
        assertEquals("1 new whisper", content.texts(Lang.EN).count("newWhispers", 1))
        assertEquals("Chat with Pocomon", content.texts(Lang.EN)("chatWith", "name" to "Pocomon"))
    }

    @Test fun `levels start where the website's do`() {
        assertEquals(listOf(1, 1, 2, 9, 10, 10), listOf(0, 49, 50, 1169, 1170, 5000).map(::levelOf))
        assertEquals(0.5f, levelPart(25), 0.001f)
        assertEquals(1f, levelPart(5000), 0f)
    }

    @Test fun `messages give bond XP up to the daily limit, and finish quests`() {
        var p = Progress()
        val done = mutableListOf<String>()
        repeat(15) { p = p.chatted("1", day, content.ghosts).also { (_, news) -> done += news.quests.map { q -> q.id } }.first }
        assertEquals(20, p.bond["1"])
        assertEquals(15, p.daily.messages)
        assertEquals(done.distinct(), done)
        assertTrue(done.isNotEmpty())
        assertEquals(1, p.streak)
        // the next day the limit starts again
        assertEquals(22, p.chatted("1", day.plusDays(1), content.ghosts).first.bond["1"])
    }

    @Test fun `every day has two quests that chatting can finish`() {
        for (n in 0L until 60) {
            val date = day.plusDays(n)
            val quests = questsOf(date, content.ghosts)
            assertEquals(2, quests.size)
            var p = Progress()
            for (ghost in content.ghosts) repeat(11) { p = p.chatted(ghost.id, date, content.ghosts).first }
            assertTrue("$date", "all" in p.daily.done)
            assertEquals(quests.sumOf { it.reward } + ALL_DONE_BONUS, p.candles)
        }
    }

    @Test fun `the streak goes on only from one day to the next`() {
        fun play(p: Progress, date: LocalDate) = (1..12).fold(p) { q, _ -> q.chatted(content.ghosts[date.toEpochDay().toInt() % 4].id, date, content.ghosts).first }
        val two = play(play(Progress(), day), day.plusDays(1))
        assertEquals(2, two.streak)
        assertEquals(listOf(2, 2, 0), (1L..3).map { two.streakOn(day.plusDays(it)) })
        val later = play(two, day.plusDays(5))
        assertEquals(1, later.streak)
        assertEquals(2, later.bestStreak)
    }

    @Test fun `the shop takes candles once and dresses the buyer`() {
        val gold = ITEMS.first { it.id == "frame-gold" }
        assertNull(Progress(candles = 99).buy(gold))
        val p = Progress(candles = 120).buy(gold)!!
        assertEquals(20, p.balance)
        assertEquals("frame-gold", p.worn(Kind.FRAME))
        assertNull(p.buy(gold))
        assertNull(p.wear(Kind.FRAME, null).worn(Kind.FRAME))
        assertNull(p.wear(Kind.STAGE, "stage-grid").worn(Kind.STAGE)) // not owned
        assertNull(Progress(candles = 500).buy(ITEMS.first { it.id == "furn-lamp" })!!.worn(Kind.ROOM))
    }

    @Test fun `a high bond brings her ribbon and badges`() {
        val (p, news) = Progress(bond = mapOf("2" to 769)).chatted("2", day, content.ghosts)
        assertEquals(8, news.level)
        assertTrue("frame-ribbon-2" in p.owned)
        assertTrue("bond-5" in p.badges)
    }

    @Test fun `what is saved comes back`() {
        val p = Progress(candles = 7, owned = listOf("furn-bed"), bond = mapOf("3" to 12), loves = 2).chatted("3", day, content.ghosts).first
        assertEquals(p, Progress.parse(p.toJson()))
        val chat = listOf(ChatMessage(true, "hai", 5), ChatMessage(false, "slow down", 6, error = true))
        assertEquals(chat, parseChat(saveChat(listOf(ChatMessage(false, "greeting", 1, greeting = true)) + chat)))
        assertEquals(MAX_SAVED, parseChat(saveChat(List(80) { ChatMessage(true, "$it", null) })).size)
    }

    @Test fun `a ghost is told of answered messages only`() {
        val log = listOf(ChatMessage(false, "hello", 1, greeting = true), ChatMessage(true, "a", 2), ChatMessage(false, "wait", 3, error = true), ChatMessage(true, "b", 4), ChatMessage(false, "c", 5))
        assertEquals(listOf(Turn(true, "b"), Turn(false, "c")), turnsOf(log))
    }

    @Test fun `whispers are read, and only https links are kept`() {
        fun whisper(link: String) = parseWhisper(JSONObject("""{"n":5,"ghost":"1","t":9,"comments":1,"loves":2,"text":{"en":"Hi","id":null},"link":$link}"""))
        assertEquals("Hi", whisper("null").text[Lang.ID])
        assertNull(whisper("""{"url":"javascript:alert(1)"}""").link)
        val reel = whisper("""{"url":"https://www.instagram.com/reels/AbC_12345/?igsh=x","title":null,"thumb":"http://a/b.jpg"}""").link!!
        assertEquals("https://www.instagram.com/reel/AbC_12345/", reel.target)
        assertNull(reel.thumb)
        assertEquals("www.instagram.com", reel.from)
        assertEquals("https://omonomon.securhat.com/whispers/pocomon/?n=5&lang=en", shareUrl(whisper("null"), "pocomon", Lang.EN))
        assertEquals(whisper("null").copy(comments = 0, loves = 0), parseWhisper(whisper("null").toJson()))
    }

    @Test fun `times read like on the website`() {
        val now = 1_798_200_000_000 // 25 December 2026, 12:00 UTC
        val en = Clock(Lang.EN, true, ZoneOffset.UTC) { now }
        val hour = 3_600_000L
        assertEquals("Yesterday", en.short(now - 24 * hour))
        assertEquals("Hari ini", Clock(Lang.ID, true, ZoneOffset.UTC) { now }.dayLabel(now))
        assertEquals(DayPart.EVENING, DayPart.at(now)) // 19:00 in Jakarta
        assertEquals(DayPart.NIGHT, DayPart.at(now + 3 * hour))
    }

    @Test fun `nicknames follow the server's rule`() {
        assertEquals("Moth 12", cleanNickname("  Moth   12 "))
        assertNull(cleanNickname("x"))
        assertNull(cleanNickname("<b>hi</b>"))
        repeat(50) { assertNotNull(cleanNickname(randomNickname())) }
    }
}
