package id.situs.omonomon.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.situs.omonomon.AppModel
import id.situs.omonomon.ChatMessage
import id.situs.omonomon.GHOST_STAGE_LEVEL
import id.situs.omonomon.Ghost
import id.situs.omonomon.Kind
import id.situs.omonomon.MAX_MESSAGE
import id.situs.omonomon.R
import id.situs.omonomon.Route
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private val BUBBLES = mapOf("bubble-mint" to 0xFFDCF7E8, "bubble-rose" to 0xFFFDE0E6, "bubble-sky" to 0xFFDCECFF, "bubble-night" to 0xFF25274D)
private val STEPS = listOf(18.4, 16.8, 15.2, 13.6)

@Composable
fun ChatPage(model: AppModel, ghost: Ghost) {
    val t = model.t
    var history by rememberSaveable { mutableStateOf(model.historyOpen(ghost.id)) }
    val messages = listOf(model.greeting(ghost)) + model.chat(ghost.id)
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(R.drawable.ic_arrow_left, t("backChats"), onClick = model::back)
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { model.open(Route.Profile(ghost)) },
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                val frame = model.progress.worn(Kind.FRAME)
                Face(ghost, 44.dp, Modifier.padding(if (frame == null) 4.dp else 9.dp), line = 2.dp, frame = frame)
                Column {
                    Label(ghost.name, style = type(16.8.sp, weight = FontWeight.Bold, line = 1.2f), maxLines = 1)
                    Label(model.status(ghost), style = type(12.5.sp, Muted), maxLines = 1)
                }
            }
            IconButton(if (history) R.drawable.ic_x else R.drawable.ic_history, t(if (history) "historyClose" else "historyShow"), tint = Ink, back = ghost.color) {
                history = !history
                model.setHistoryOpen(ghost.id, history)
            }
        }
        val shape = RoundedCornerShape(20.dp)
        val look = model.progress.worn(Kind.STAGE)
        val own = model.progress.level(ghost.id) >= GHOST_STAGE_LEVEL
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(end = 6.dp, bottom = 6.dp).drawBehind { drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(6.dp.toPx(), 6.dp.toPx()), size, CornerRadius(20.dp.toPx())) }
                .background(Ink, shape).padding(4.dp).clip(RoundedCornerShape(16.dp)).stage(ghost, look, own),
        ) { if (history) History(model, ghost, messages) else Stage(model, ghost, messages) }
        Composer(t("sayTo", "name" to ghost.name), t("sendWord"), ghost.color) { model.send(ghost, it) }
    }
}

// ---- her stage ----

@Composable
private fun Stage(model: AppModel, ghost: Ghost, messages: List<ChatMessage>) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val tall = maxHeight
    val wide = maxWidth
    // a phone on its side: a higher bubble, and what you said is beside her instead of under her
    val low = tall < 240.dp
    val bubbleMax = if (low) tall * 0.48f else tall * 0.23f
    val below = if (low) 0.dp else 50.dp
    val thinking = model.isThinking(ghost.id)
    val last = messages.last { !it.user }
    val still = isStill()

    // An answer that just came is typed out, and so is the greeting of a chat that has not started.
    val fresh = !still && if (last.greeting) messages.size == 1 && !model.untyped.containsKey("greeted-${ghost.id}") else model.untyped[ghost.id] == last.t
    var typed by remember(last.text, last.t) { mutableIntStateOf(if (fresh) 0 else last.text.length) }
    var hops by remember { mutableIntStateOf(0) }
    LaunchedEffect(last.text, last.t) {
        model.untyped.remove(ghost.id)
        model.untyped["greeted-${ghost.id}"] = 0
        if (fresh && !last.greeting) hops++
        while (typed < last.text.length) {
            delay(22)
            typed = minOf(last.text.length, typed + 2)
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp).padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        val worn = model.progress.worn(Kind.BUBBLE)
        val back = BUBBLES[worn]?.let { Color(it) } ?: Color.White
        val ink = if (worn == "bubble-night") Color(0xFFF1F1FF) else Ink
        // the biggest letters with which the whole text fits; the longest texts scroll
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val size = remember(last.text, wide, tall) {
            with(density) {
                val room = Constraints(maxWidth = ((wide - 28.dp) * 0.94f - 42.dp).roundToPx().coerceAtLeast(1))
                STEPS.firstOrNull { measurer.measure(last.text, comic(it.sp), constraints = room).size.height <= (bubbleMax - 34.dp).toPx() } ?: STEPS.last()
            }
        }
        Box(
            Modifier.widthIn(max = (wide - 28.dp) * 0.94f).bubble(back, 26.dp, 3.dp, 5.dp, 0.5f, 14.dp, 24.dp)
                .clickable(remember { MutableInteractionSource() }, null) { typed = last.text.length }
                .clearAndSetSemantics { liveRegion = LiveRegionMode.Polite; contentDescription = if (thinking) "…" else last.text }
                .padding(horizontal = 21.dp, vertical = 17.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (thinking) Dots(ink) else Label(last.text.take(typed), Modifier.heightIn(max = maxOf(bubbleMax - 34.dp, 24.dp)).verticalScroll(rememberScrollState()), comic(size.sp, ink).copy(textAlign = TextAlign.Center))
        }
        Spacer(Modifier.height(26.dp))
        val hero = maxOf(tall - 14.dp - bubbleMax - 26.dp - below, 40.dp)
        Box(Modifier.fillMaxWidth().height(hero + below)) {
            Box(Modifier.align(Alignment.TopCenter)) { Hero(ghost, hero, hops) }
            Box(Modifier.align(Alignment.BottomEnd).height(50.dp).padding(top = 6.dp, end = 4.dp)) {
                val said = messages.lastOrNull { it.user }
                if (said != null) {
                    Label(said.text, Modifier.widthIn(min = 96.dp, max = wide * if (low) 0.36f else 0.8f).bubble(ghost.color, 20.dp, 3.dp, 3.dp, 0.8f, 8.dp, 12.dp).padding(horizontal = 17.dp, vertical = 8.dp), comic(14.7.sp, Ink).copy(textAlign = TextAlign.Center), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Hero(ghost: Ghost, height: Dp, hops: Int) {
    val turn by rememberInfiniteTransition(label = "bob").animateFloat(0f, 1f, infiniteRepeatable(tween(3400, easing = LinearEasing)), label = "bob")
    val shown = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        shown.animateTo(1f, keyframes { durationMillis = 1800; 0f at 0; 0.5f at 630; 0.4f at 900; 0.85f at 1350 })
    }
    LaunchedEffect(hops) {
        if (hops > 0) {
            hop.snapTo(0f)
            hop.animateTo(1f, tween(500))
        }
    }
    Art(
        "stage-${ghost.id}",
        Modifier.fillMaxWidth().height(height).graphicsLayer {
            val angle = turn * 2 * PI
            val up = if (hop.value in 0.001f..0.999f) sin(minOf(1f, hop.value / 0.6f) * PI).toFloat() else 0f
            transformOrigin = TransformOrigin(0.5f, 1f)
            translationY = (-4 * (1 - cos(angle)).toFloat() - 14 * up) * density
            rotationZ = 0.6f * sin(angle).toFloat()
            scaleX = 1 - 0.05f * up
            scaleY = 1 + 0.07f * up
            alpha = shown.value
        },
        ghost.name,
    )
}

/** A comic bubble: a hard shadow, a black line, and a tail at [tail] of the width. */
private fun Modifier.bubble(back: Color, corner: Dp, line: Dp, shadow: Dp, tail: Float, tailWidth: Dp, tailHeight: Dp) = drawBehind {
    val round = CornerRadius(corner.toPx())
    val w = line.toPx()
    drawRoundRect(Ink, Offset(shadow.toPx(), shadow.toPx()), size, round)
    drawRoundRect(Ink, Offset.Zero, size, round)
    val x = size.width * tail
    fun triangle(half: Float, top: Float, height: Float, color: Color) = drawPath(Path().apply { moveTo(x - half, top); lineTo(x + half, top); lineTo(x, top + height); close() }, color)
    triangle(tailWidth.toPx(), size.height - w, tailHeight.toPx(), Ink)
    drawRoundRect(back, Offset(w, w), Size(size.width - 2 * w, size.height - 2 * w), CornerRadius(corner.toPx() - w))
    triangle(tailWidth.toPx() * 0.78f, size.height - w * 1.4f, tailHeight.toPx() * 0.78f, back)
}

@Composable
private fun Dots(ink: Color) {
    val turn by rememberInfiniteTransition(label = "dots").animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "dots")
    Row(Modifier.height(25.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            Spacer(Modifier.size(11.dp).graphicsLayer {
                val at = (turn - i * 0.16f + 1) % 1
                val up = if (at < 0.8f) sin(at / 0.8f * PI).toFloat() else 0f
                alpha = 0.25f + 0.75f * up
                translationY = -4 * up * density
            }.background(ink, CircleShape))
        }
    }
}

// ---- the whole chat ----

@Composable
private fun History(model: AppModel, ghost: Ghost, messages: List<ChatMessage>) {
    val clock = model.clock
    val list = rememberLazyListState(messages.size - 1)
    LaunchedEffect(messages.size) { list.scrollToItem(messages.size - 1) }
    val lastOfHers = messages.indexOfLast { !it.user }
    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(messages) { i, message ->
            val time = message.t
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (time != null && messages.take(i).lastOrNull { it.t != null }?.t?.let(clock::day) != clock.day(time)) {
                    Label(clock.dayLabel(time), Modifier.align(Alignment.CenterHorizontally).background(Color.White.copy(alpha = 0.78f), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 3.dp), type(11.5.sp, Ink.copy(alpha = 0.72f)))
                }
                Row(Modifier.align(if (message.user) Alignment.End else Alignment.Start).widthIn(max = 420.dp).padding(start = if (message.user) 40.dp else 0.dp, end = if (message.user) 0.dp else 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    if (!message.user) Box(Modifier.size(28.dp)) { if (i == lastOfHers) Art("head-${ghost.id}") }
                    Column(
                        Modifier.background(if (message.user) Color(0xFF4A5568) else Color(0xFF2F343F), RoundedCornerShape(14.dp, 14.dp, if (message.user) 4.dp else 14.dp, if (message.user) 14.dp else 4.dp)).padding(horizontal = 13.dp, vertical = 8.dp),
                    ) {
                        Label(message.text, style = type(14.7.sp))
                        if (time != null) Label(clock.time(time), Modifier.align(Alignment.End), type(10.5.sp, Words.copy(alpha = 0.6f), line = 1.2f))
                    }
                }
            }
        }
    }
}

// ---- the message box ----

private fun Modifier.hardShadow() = drawBehind { drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(3.dp.toPx(), 3.dp.toPx()), size, CornerRadius(size.height / 2)) }

@Composable
private fun Composer(hint: String, send: String, accent: Color, onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val go = {
        if (text.isNotBlank()) {
            onSend(text)
            text = ""
        }
    }
    val counting = text.length >= MAX_MESSAGE * 3 / 4
    Row(horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 3.dp, end = 3.dp)) {
        BasicTextField(
            text, { text = it.replace('\n', ' ').take(MAX_MESSAGE) }, Modifier.weight(1f), textStyle = comic(16.sp, Ink), singleLine = true, cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { go() }),
        ) { field ->
            Row(Modifier.hardShadow().background(Color.White, CircleShape).border(3.dp, Ink, CircleShape).height(50.dp).padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Label(hint, style = comic(16.sp, Color(0xFF757575)), maxLines = 1)
                    field()
                }
                if (counting) Label("${text.length}/$MAX_MESSAGE", Modifier.padding(start = 8.dp), comic(12.sp, if (text.length >= MAX_MESSAGE) Color(0xFFC0392B) else Color(0xFF6B7280)))
            }
        }
        Box(
            Modifier.hardShadow().size(50.dp).clip(CircleShape).background(accent).border(3.dp, Ink, CircleShape).clickable(role = Role.Button, onClick = go).semantics { contentDescription = send },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.offset(x = 1.dp)) { Icon(R.drawable.ic_send_horizontal, Ink, 22.dp) } }
    }
}
