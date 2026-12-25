package id.situs.omonomon.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.omonomon.AppModel
import id.situs.omonomon.BADGES
import id.situs.omonomon.Content
import id.situs.omonomon.ITEMS
import id.situs.omonomon.Item
import id.situs.omonomon.Kind
import id.situs.omonomon.Lang
import id.situs.omonomon.R
import id.situs.omonomon.Route
import id.situs.omonomon.levelPart
import id.situs.omonomon.randomNickname
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MePage(model: AppModel) {
    val t = model.t
    Column(Modifier.fillMaxSize()) {
        AppBar(t("meTitle"), null, {})
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile("${model.progress.balance}", t("meCandles"), Modifier.weight(1f))
                Tile("${model.progress.bestStreak} ${t("meDays")}", t("meStreak"), Modifier.weight(1f))
            }
            Quests(model)
            Language(model)
            Nickname(model)
            Bonds(model)
            Shop(model)
            Badges(model)
            Spacer(Modifier.padding(top = 10.dp))
            Door(t("meRoom")) { model.open(Route.Room) }
            Door(t("meLoved"), model.loved.size) { model.open(Route.Loved) }
            Door(t("mePrivacy")) { model.open(Route.Privacy) }
        }
    }
}

@Composable
private fun Tile(value: String, name: String, modifier: Modifier) = Column(modifier.background(Panel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp)) {
    Label(value, style = type(22.4.sp, weight = FontWeight.Bold))
    Label(name, style = type(12.8.sp, Muted))
}

/** Today's quests. On the website they are on the games page. */
@Composable
private fun Quests(model: AppModel) {
    val t = model.t
    val daily = model.progress.daily
    val streak = model.progress.streakOn(LocalDate.now())
    Heading(t("questsTitle"))
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(R.drawable.ic_flame, Candle, 16.dp)
            Label(if (streak > 0) t.count("streakDays", streak) else t("streakNone"), style = type(13.6.sp, Candle))
        }
        model.quests.forEach { quest ->
            val have = if (quest.id in daily.done) quest.target else minOf(quest.have(daily), quest.target)
            val done = have >= quest.target
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Label(quest.text[model.lang], Modifier.weight(1f), type(14.7.sp, if (done) Good else Words))
                    Label("$have/${quest.target}", style = type(13.sp, Muted))
                    Label("+${quest.reward}", style = type(13.sp, Candle, FontWeight.Bold))
                }
                Bar(have.toFloat() / quest.target, if (done) Good else Brand, height = 4.dp)
            }
        }
    }
}

@Composable
private fun Language(model: AppModel) {
    val t = model.t
    Heading(t("meLanguage"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Lang.EN to "languageEnglish", Lang.ID to "languageIndonesian").forEach { (lang, name) ->
            val active = lang == model.lang
            Square(t(name), Modifier.semantics { selected = active }, active) { model.choose(lang) }
        }
    }
}

@Composable
private fun Square(text: String, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(modifier.clip(shape).background(if (active) Brand.copy(alpha = 0.22f) else Color.Transparent).border(1.dp, if (active) Brand else Color(0xFF4A4F5C), shape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
        Label(text, style = type(13.6.sp), maxLines = 1)
    }
}

@Composable
private fun Nickname(model: AppModel) {
    val t = model.t
    val focus = LocalFocusManager.current
    var text by remember { mutableStateOf(model.nickname) }
    var note by remember { mutableStateOf("meNickNote") }
    val save = {
        val saved = model.rename(text)
        note = if (saved) "meNickSaved" else "meNickBad"
        if (saved) {
            text = model.nickname
            focus.clearFocus()
        }
    }
    Heading(t("meNickname"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            text, { text = it.replace('\n', ' ').take(24); note = "meNickNote" }, Modifier.weight(1f).semantics { contentDescription = t("meNickname") }, textStyle = type(15.sp), singleLine = true, cursorBrush = SolidColor(Brand),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { save() }),
        ) { field -> Box(Modifier.background(Panel, RoundedCornerShape(10.dp)).border(1.dp, Edge, RoundedCornerShape(10.dp)).heightIn(min = 44.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) { field() } }
        Square(t("meSave"), onClick = save)
        Square(t("meRandom")) { text = randomNickname(); save() }
    }
    Label(t(note), Modifier.padding(top = 6.dp), type(12.8.sp, if (note == "meNickBad") Color(0xFFFF8A80) else Muted))
}

@Composable
private fun Bonds(model: AppModel) {
    Heading(model.t("meBonds"))
    model.content.ghosts.forEach { ghost ->
        val level = model.progress.level(ghost.id)
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { model.open(Route.Profile(ghost)) }.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Face(ghost, 36.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(ghost.name)
                    Label(" · $level · ${model.t.title(level)}", style = type(13.3.sp, Muted), maxLines = 1)
                }
                Bar(levelPart(model.progress.bond[ghost.id] ?: 0), ghost.color, height = 4.dp)
            }
        }
    }
}

// ---- the Candle shop ----

@Composable
private fun Shop(model: AppModel) {
    val t = model.t
    val progress = model.progress
    var message by remember { mutableStateOf<String?>(null) }
    Heading(t("shopTitle"))
    Label(t("shopBalance", "n" to progress.balance), style = type(14.4.sp, Candle))
    message?.let { Label(t(it), Modifier.padding(top = 4.dp), type(13.6.sp, if (it == "shopPoor") Bad else Good)) }
    Kind.entries.forEach { kind ->
        Label(t(kind.title), Modifier.padding(top = 12.dp, bottom = 4.dp), type(12.8.sp, Muted, FontWeight.Bold))
        if (kind != Kind.ROOM) {
            val none = progress.worn(kind) == null
            ShopRow(t("shopDefault"), t(if (none) "shopWorn" else "shopWear"), enabled = !none) { model.wear(kind, null); message = null }
        }
        ITEMS.filter { it.kind == kind && (it.price != null || it.id in progress.owned) }.forEach { item ->
            val name = t.item(item.id) ?: t("shopRibbon", "n" to model.content.ghost(item.id.takeLast(1))?.name.orEmpty())
            when {
                item.id !in progress.owned -> ShopRow(name, t("shopBuy", "n" to (item.price ?: 0)), faint = progress.balance < (item.price ?: 0)) { message = if (model.buy(item)) bought(item) else "shopPoor" }
                kind == Kind.ROOM -> ShopRow(name, t("shopOwned"), enabled = false) {}
                progress.worn(kind) == item.id -> ShopRow(name, t("shopWorn"), enabled = false) {}
                else -> ShopRow(name, t("shopWear")) { model.wear(kind, item.id); message = null }
            }
        }
    }
    Label(t("shopGhostStage"), Modifier.padding(top = 8.dp), type(12.8.sp, Muted))
}

/** Furniture is not worn: its row says that it is owned. */
private fun bought(item: Item): String? = if (item.kind == Kind.ROOM) null else "shopBought"

@Composable
private fun ShopRow(name: String, action: String, enabled: Boolean = true, faint: Boolean = !enabled, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Label(name, Modifier.weight(1f), type(14.7.sp))
    Outlined(action, Modifier.semantics { contentDescription = "$name: $action" }, enabled, faint, onClick)
}

@Composable
private fun Badges(model: AppModel) {
    Heading(model.t("meBadges"))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BADGES.map { it.first }.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { id ->
                    val (name, how) = model.t.badge(id)
                    val got = id in model.progress.badges
                    val shape = RoundedCornerShape(12.dp)
                    Column(Modifier.weight(1f).alpha(if (got) 1f else 0.5f).background(Panel, shape).then(if (got) Modifier.border(1.dp, Candle, shape) else Modifier).padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Label(name, style = type(15.sp, weight = FontWeight.Bold))
                        Label(how, style = type(12.5.sp, Muted))
                    }
                }
            }
        }
    }
}

@Composable
private fun Door(name: String, count: Int = 0, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).drawBehind { drawRect(Line, Offset(0f, size.height - density), Size(size.width, density)) }.heightIn(min = 50.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Label(name)
    if (count > 0) Label(" · $count", style = type(color = Muted))
}

// ---- the Ghost Room ----

private class Walls(val back: Long, val wall: Long, val floor: Long, val trim: Long)

private val WALLS = mapOf(
    "stage-stripes" to Walls(0xFF170C16, 0xFF7A4A6A, 0xFF4A2C40, 0xFFA86F90),
    "stage-grid" to Walls(0xFF0B1520, 0xFF4A6A86, 0xFF2C3F55, 0xFF7AA0C0),
    "stage-stars" to Walls(0xFF070A22, 0xFF2F3A7A, 0xFF222A55, 0xFF6A78C8),
    "stage-dusk" to Walls(0xFF1A0C0A, 0xFF7A4A3A, 0xFF45281F, 0xFFC08060),
)
private val PLAIN = Walls(0xFF0E0D1F, 0xFF5B4A86, 0xFF3A2F55, 0xFF7A68A8)

@Composable
fun RoomPage(model: AppModel) {
    val t = model.t
    val context = LocalContext.current
    val items = model.progress.owned.filter { id -> ITEMS.any { it.id == id && it.kind == Kind.ROOM } }
    val walls = WALLS[model.progress.worn(Kind.STAGE)] ?: PLAIN
    Column(Modifier.fillMaxSize()) {
        AppBar(t("roomTitle"), t("backMe"), model::back) {
            if (items.isNotEmpty()) Outlined(t("roomShare"), Modifier.padding(end = 8.dp)) { share(context, "${Content.SITE}/room/#r=${items.joinToString(",")}") }
        }
        val shape = RoundedCornerShape(14.dp)
        BoxWithConstraints(Modifier.padding(horizontal = 14.dp).fillMaxWidth().aspectRatio(400 / 260f).clip(shape).drawBehind { scale(size.width / 400, Offset.Zero) { room(walls, items) } }.border(3.dp, Ink, shape)) {
            val turn by rememberInfiniteTransition(label = "bob").animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing)), label = "bob")
            listOf(0.16f to 0.52f, 0.38f to 0.60f, 0.62f to 0.54f, 0.86f to 0.62f).zip(model.content.ghosts).forEachIndexed { i, (spot, ghost) ->
                Art("stage-${ghost.id}", Modifier.offset(maxWidth * (spot.first - 0.075f), maxHeight * spot.second).width(maxWidth * 0.15f).graphicsLayer {
                    val angle = (turn + i * 0.19f) * 2 * PI
                    translationY = -4 * (1 - cos(angle)).toFloat() * density
                    rotationZ = 0.6f * sin(angle).toFloat()
                }, ghost.name)
            }
        }
        if (items.isEmpty()) Label(t("roomEmpty"), Modifier.padding(14.dp), type(14.sp, Muted))
    }
}

/** The room of the website's Room2D.tsx, 400 by 260. */
private fun DrawScope.room(walls: Walls, items: List<String>) {
    fun box(x: Int, y: Int, w: Int, h: Int, color: Long, round: Int = 0) = drawRoundRect(Color(color), Offset(x.toFloat(), y.toFloat()), Size(w.toFloat(), h.toFloat()), CornerRadius(round.toFloat()))
    fun dot(x: Int, y: Int, r: Float, color: Long, alpha: Float = 1f) = drawCircle(Color(color), r, Offset(x.toFloat(), y.toFloat()), alpha)
    fun oval(x: Int, y: Int, rx: Int, ry: Int, color: Long, line: Float = 0f) = drawOval(Color(color), Offset((x - rx).toFloat(), (y - ry).toFloat()), Size(2f * rx, 2f * ry), style = if (line > 0) Stroke(line) else androidx.compose.ui.graphics.drawscope.Fill)
    fun shape(d: String, color: Long, line: Float = 0f, alpha: Float = 1f) = drawPath(PathParser().parsePathString(d).toPath(Path()), Color(color), alpha, if (line > 0) Stroke(line) else androidx.compose.ui.graphics.drawscope.Fill)

    box(0, 0, 400, 260, walls.back)
    box(10, 10, 380, 188, walls.wall)
    shape("M10 198h380l10 52H0z", walls.floor)
    box(10, 194, 380, 6, walls.trim)
    if ("furn-window" in items) {
        box(58, 43, 84, 84, 0xFF6A5A90, 3)
        box(64, 49, 72, 72, 0xFF0B1238)
        dot(114, 72, 9f, 0xFFF4F0C8)
        dot(118, 69, 8f, 0xFF0B1238)
        listOf(78 to 62, 96 to 100, 124 to 104, 82 to 88).forEach { (x, y) -> dot(x, y, 1.4f, 0xFFFFFFFF) }
        shape("M100 49v72M64 85h72", 0xFF6A5A90, 3f)
    }
    if ("furn-poster" in items) {
        box(236, 46, 66, 86, 0xFF7A6A50)
        box(239, 49, 60, 80, 0xFFE8DCC0)
        box(244, 54, 50, 70, 0xFF2A2658)
        dot(269, 80, 11f, 0xFFF4F0C8)
        shape("M257 124v-18q12-18 24 0v18l-4-4-4 4-4-4-4 4-4-4z", 0xFFFFFFFF, alpha = 0.9f)
    }
    if ("furn-rug" in items) {
        oval(140, 228, 112, 20, 0xFFA0405A)
        oval(140, 228, 84, 14, 0xFFE8B0A0, 3f)
        oval(140, 228, 52, 8, 0xFF7A2C44)
    }
    if ("furn-lamp" in items) {
        dot(205, 150, 46f, 0xFFFFC27A, 0.16f)
        box(203, 150, 4, 78, 0xFF4A3A2A)
        oval(205, 229, 14, 4, 0xFF4A3A2A)
        shape("M190 152l6-24h18l6 24z", 0xFFFFD89A)
    }
    if ("furn-plant" in items) {
        shape("M24 190q-18-30 0-48q4 30 10 38zM30 190q4-34 24-42q-6 30-16 42zM28 190q-2-40 6-56q10 24 0 56z", 0xFF4A9A5A)
        shape("M14 190h28l-4 36H18z", 0xFFB86A4A)
    }
    if ("furn-bed" in items) {
        box(262, 176, 124, 46, 0xFF7A5A3A, 4)
        box(266, 164, 120, 30, 0xFFD8D0F0, 6)
        box(266, 176, 86, 22, 0xFF7A68C8, 4)
        box(270, 166, 30, 14, 0xFFFFFFFF, 6)
        box(262, 222, 6, 10, 0xFF4A3A2A)
        box(380, 222, 6, 10, 0xFF4A3A2A)
    }
}
