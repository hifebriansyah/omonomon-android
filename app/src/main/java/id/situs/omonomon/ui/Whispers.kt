package id.situs.omonomon.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import id.situs.omonomon.AppModel
import id.situs.omonomon.Comment
import id.situs.omonomon.Comments
import id.situs.omonomon.Ghost
import id.situs.omonomon.Link
import id.situs.omonomon.R
import id.situs.omonomon.Route
import id.situs.omonomon.Tab
import id.situs.omonomon.Whisper
import id.situs.omonomon.shareUrl

@Composable
fun Feed(model: AppModel, toTop: Int) {
    val t = model.t
    val feed = model.feed
    val list = rememberLazyListState()
    var tapped by remember { mutableStateOf(toTop) }
    LaunchedEffect(toTop) { // the Whispers tab again: what is new, and back to the top
        if (tapped == toTop) return@LaunchedEffect
        tapped = toTop
        model.checkNew(fresh = true)
        if (model.feed.waiting.isNotEmpty()) model.showWaiting()
        list.animateScrollToItem(0)
    }
    LaunchedEffect(feed.items.firstOrNull()?.n) { model.markSeen() }
    val nearEnd by remember { derivedStateOf { (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 4 } }
    LaunchedEffect(nearEnd, feed.items.size, feed.loading) { if (nearEnd && feed.loaded && feed.more && !feed.loading && !feed.error) model.loadMore() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(horizontal = 14.dp)) {
            items(feed.items, { it.n }) { WhisperCard(model, it) }
            item(if (feed.items.isEmpty()) "start" else "end") { // two keys: the list would stay with the row it showed first
                Row(Modifier.fillMaxWidth().padding(vertical = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    val text = if (feed.error) "whisperError" else if (feed.loading || !feed.loaded) "loadingWord" else if (feed.items.isEmpty()) "whisperNone" else if (!feed.more) "feedEnd" else null
                    if (text != null) Label(t(text), style = type(13.6.sp, Muted))
                    if (feed.error) Outlined(t("retryWord"), onClick = model::loadMore)
                }
            }
        }
        if (feed.waiting.isNotEmpty()) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(Brand).clickable(role = Role.Button) { model.showWaiting(); list.requestScrollToItem(0) }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Label("↑ ${t.count("newWhispers", feed.waiting.size)}", style = type(13.6.sp, Ink))
            }
        }
    }
}

/** A whisper on its own page, with its comments. */
@Composable
fun WhisperPage(model: AppModel, n: Int) {
    val t = model.t
    LaunchedEffect(n) { model.openWhisper(n) }
    Column(Modifier.fillMaxSize()) {
        AppBar(t("tabWhispers"), t("backWord"), model::back)
        val single = model.singles[n]
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            single?.whisper?.let { WhisperCard(model, it, single = true) }
                ?: Label(t(if (single?.gone == true) "whisperGone" else "loadingWord"), Modifier.fillMaxWidth().padding(24.dp), type(color = Muted).copy(textAlign = TextAlign.Center))
        }
    }
}

@Composable
fun LovedPage(model: AppModel) {
    val t = model.t
    Column(Modifier.fillMaxSize()) {
        AppBar(t("lovedTitle"), t("backMe"), model::back)
        if (model.loved.isEmpty()) Label(t("lovedNone"), Modifier.fillMaxWidth().padding(24.dp), type(color = Muted).copy(textAlign = TextAlign.Center))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp)) { items(model.loved, { it.n }) { WhisperCard(model, it, kept = true) } }
    }
}

/** [kept]: from the loved list, whose counts are old. */
@Composable
private fun WhisperCard(model: AppModel, whisper: Whisper, single: Boolean = false, kept: Boolean = false) {
    val ghost = model.content.ghost(whisper.ghost) ?: return
    val t = model.t
    val context = LocalContext.current
    var open by rememberSaveable(whisper.n) { mutableStateOf(single) }
    val words = whisper.text[model.lang]
    val visit = if (single) null else ({ model.open(Route.OneWhisper(whisper.n)) })
    Column(Modifier.fillMaxWidth().drawBehind { drawRect(Line, Offset(0f, size.height - density), Size(size.width, density)) }.padding(vertical = 14.dp)) {
        Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { model.open(Route.Profile(ghost)) }.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Face(ghost, 46.dp, line = 2.dp)
            Column {
                Label(ghost.name, style = type(weight = FontWeight.Bold))
                Label(model.clock.short(whisper.t), style = type(12.sp, Muted))
            }
        }
        if (whisper.link != null) {
            Label(words, Modifier.fillMaxWidth().then(if (visit != null) Modifier.clickable(role = Role.Button, onClick = visit) else Modifier).padding(top = 10.dp, bottom = 6.dp), comic(16.sp, Color(0xFFE8EBF2), 1.45f))
            LinkCard(whisper.link, ghost)
        } else {
            Note(whisper.n, words, ghost, visit)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            val loved = model.isLoved(whisper.n)
            Action(if (loved) R.drawable.ic_heart_filled else R.drawable.ic_heart, t(if (loved) "unloveWord" else "loveWord"), if (kept) null else model.loves(whisper), if (loved) Bad else Muted, on = loved) { model.love(whisper) }
            if (!kept) Action(R.drawable.ic_message_circle, t("commentWord"), whisper.comments, Muted, on = open) { open = !open }
            Action(R.drawable.ic_share, t("shareWord"), null, Muted) { share(context, shareUrl(whisper, ghost.slug, model.lang)) }
        }
        if (open) CommentPanel(model, whisper, ghost)
    }
}

@Composable
private fun Action(icon: Int, label: String, count: Int?, tint: Color, on: Boolean = false, onClick: () -> Unit) = Row(
    Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 8.dp).semantics { contentDescription = label; selected = on },
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, tint, 21.dp)
    if (count != null) Label("$count", style = type(13.sp, Muted))
}

/** What the ghost found: its picture, title and where it is from. */
@Composable
private fun LinkCard(link: Link, ghost: Ghost) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    val visit = {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, link.target.toUri()))
        } catch (_: ActivityNotFoundException) {
            // no browser on this phone
        }
    }
    Column(Modifier.padding(top = 6.dp, bottom = 4.dp).fillMaxWidth().clip(shape).background(RowBack).border(1.dp, Color(0xFF2F333D), shape).clickable(role = Role.Button, onClick = visit)) {
        val picture = link.thumb?.let { webPicture(it, 900) }
        if (picture != null && !picture.failed || link.isVideo) {
            Box(contentAlignment = Alignment.Center) {
                val image = picture?.image
                // until the picture is there its place is kept, so that the page does not jump
                if (image != null) Image(image, null, Modifier.fillMaxWidth().aspectRatio(maxOf(image.width.toFloat() / image.height, 0.75f)), contentScale = ContentScale.Crop)
                else Spacer(Modifier.fillMaxWidth().aspectRatio(if (picture?.failed == false) 1f else 4 / 3f).background(Line))
                if (link.isVideo) Box(Modifier.size(56.dp).background(ghost.color, CircleShape).padding(start = 3.dp), contentAlignment = Alignment.Center) { Icon(R.drawable.ic_play_filled, Ink, 24.dp) }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label(link.title ?: link.url, style = type(14.4.sp, weight = FontWeight.Bold, line = 1.3f), maxLines = 2)
            Label(link.from, style = type(12.sp, Muted), maxLines = 1)
        }
    }
}

// ---- a plain thought is a sticky note ----

private val NOTES = mapOf("pocomon" to Color(0xFFA07FD6), "ngesomon" to Color(0xFFE2707F), "sundemon" to Color(0xFFD99A3A), "kuntimon" to Color(0xFF4DB58A))

@Composable
private fun Note(n: Int, text: String, ghost: Ghost, onClick: (() -> Unit)?) = BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 10.dp)) {
    val paper = NOTES[ghost.slug] ?: ghost.color
    val side = maxWidth.value
    val shape = RoundedCornerShape(6.dp)
    // short thoughts get bigger letters, like on the website
    val size = if (text.length <= 50) (side * 0.08f).coerceIn(17.6f, 38.4f) else if (text.length <= 100) (side * 0.061f).coerceIn(16f, 32f) else (side * 0.05f).coerceIn(15.2f, 25.6f)
    val tilt = if (n % 2 != 0) -0.7f else 0.6f
    Box(Modifier.fillMaxWidth().rotate(tilt)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).shadow(8.dp, shape).background(Brush.linearGradient(listOf(mix(paper, 0.9f, Color.White), paper)), shape).clip(shape)
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).drawBehind { pattern(ghost.slug) },
            contentAlignment = Alignment.Center,
        ) {
            if (ghost.slug == "sundemon" && !isStill()) Tears(Modifier.matchParentSize().rotate(-tilt))
            Label(text, Modifier.padding(horizontal = (side * 0.1f).dp).verticalScroll(rememberScrollState()), comic(size.sp, Color.White, 1.3f).copy(textAlign = TextAlign.Center, shadow = Shadow(Color.Black.copy(alpha = 0.3f), Offset(0f, 2f), 6f)))
        }
        // a strip of tape
        Spacer(Modifier.align(Alignment.TopCenter).drawBehind {
            val wide = side * 0.22f * density
            drawRoundRect(Color.White.copy(alpha = 0.38f), Offset(-wide / 2, -9 * density), Size(wide, 20 * density), CornerRadius(2 * density))
        }.rotate(-2f))
    }
}

/** Each ghost has her own faint pattern on the paper. */
private fun DrawScope.pattern(slug: String) {
    val ink = Color.Black.copy(alpha = 0.05f)
    fun steps(gap: Float, end: Float) = generateSequence(0f) { it + gap * density }.takeWhile { it < end }
    when (slug) {
        "pocomon" -> bands(ink, 12.7f, 36.8f, down = true) // the bands of a shroud
        "ngesomon" -> { // a heartbeat line
            val beat = listOf(17f to 22f, 21f to 10f, 27f to 34f, 32f to 22f, 56f to 22f)
            val path = Path()
            steps(56f, size.height).forEach { y ->
                steps(34f, size.width).forEach { x ->
                    path.moveTo(x, y + (14.6f + 22 * 0.607f) * density)
                    beat.forEach { (px, py) -> path.lineTo(x + px * 0.607f * density, y + (14.6f + py * 0.607f) * density) }
                }
            }
            drawPath(path, ink, style = Stroke(1.8f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "sundemon" -> { // window panes
            steps(42f, size.height).forEach { drawRect(ink, Offset(0f, it), Size(size.width, 2 * density)) }
            steps(42f, size.width).forEach { drawRect(ink, Offset(it, 0f), Size(2 * density, size.height)) }
        }
        "kuntimon" -> steps(64f, size.height).forEach { y ->
            steps(64f, size.width).forEach { x ->
                drawCircle(ink, 4.5f * density, Offset(x + 16 * density, y + 16 * density))
                drawCircle(ink, 4.5f * density, Offset(x + 48 * density, y + 48 * density))
            }
        }
    }
}

/** Her note cries: three slow drops fall behind the words. */
@Composable
private fun Tears(modifier: Modifier) {
    val fall = rememberInfiniteTransition(label = "tears")
    val drops = listOf(Triple(0.2f, 9000, 0f), Triple(0.58f, 11000, 0.32f), Triple(0.82f, 8000, 0.75f)).map { (x, time, start) -> Triple(x, start, fall.animateFloat(0f, 1f, infiniteRepeatable(tween(time, easing = LinearEasing)), label = "tear")) }
    Spacer(modifier.drawBehind {
        val unit = size.width / 100
        drops.forEach { (x, start, turn) ->
            val at = (turn.value + start) % 1
            if (at > 0.76f) return@forEach
            val part = minOf(1f, at / 0.68f)
            val y = (-4 + 108 * part * part) * unit
            val alpha = if (at < 0.06f) at / 0.06f else if (at > 0.68f) 1 - (at - 0.68f) / 0.08f else 1f
            val left = x * size.width
            val dark = Color(0xFF140C00)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, dark.copy(alpha = 0.3f * alpha)), y - 14 * unit, y + unit), Offset(left - 0.3f * unit, y - 14 * unit), Size(0.6f * unit, 15 * unit))
            drawOval(dark.copy(alpha = 0.4f * alpha), Offset(left - 1.1f * unit, y), Size(2.2f * unit, 3.3f * unit))
        }
    })
}

// ---- comments ----

@Composable
private fun CommentPanel(model: AppModel, whisper: Whisper, ghost: Ghost) {
    val t = model.t
    val n = whisper.n
    val state = model.comments[n] ?: Comments()
    LaunchedEffect(n) { model.loadComments(n) }
    // the box stays above the keyboard, also when lines are added over it
    val box = remember { BringIntoViewRequester() }
    var typing by remember { mutableStateOf(false) }
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(typing, state.items?.size, state.status, keyboard) { if (typing) box.bringIntoView() }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.fillMaxWidth().heightIn(min = 1.dp).background(Edge))
        if (state.items?.isEmpty() == true) Label(t("commentNone"), style = type(13.6.sp, Muted).copy(fontStyle = FontStyle.Italic))
        state.items?.forEach { CommentItem(model, whisper, it, ghost) }
        if (state.status.isNotEmpty()) Label(t(state.status, "name" to ghost.name), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, type(12.8.sp, Muted))
        Row(Modifier.bringIntoViewRequester(box).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                state.draft, { model.draft(n, it.replace('\n', ' ')) }, Modifier.weight(1f).onFocusChanged { typing = it.isFocused }, textStyle = type(14.4.sp), singleLine = true, cursorBrush = SolidColor(ghost.color),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { model.comment(whisper) }),
            ) { field ->
                Box(Modifier.background(Ink, CircleShape).border(1.dp, Edge, CircleShape).heightIn(min = 42.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                    if (state.draft.isEmpty()) Label(t("commentPlaceholder", "name" to ghost.name), style = type(14.4.sp, Muted), maxLines = 1)
                    field()
                }
            }
            IconButton(R.drawable.ic_send_horizontal, t("commentSend"), Modifier.alpha(if (state.sending) 0.6f else 1f), Ink, ghost.color, 19.dp) { model.comment(whisper) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label("${t("commentAs")} ${model.nickname} · ", style = type(12.sp, Muted))
            Label(t("commentChange"), Modifier.clickable(role = Role.Button) { model.openTab(Tab.ME) }.padding(vertical = 8.dp), type(12.sp, Muted).copy(textDecoration = TextDecoration.Underline))
        }
    }
}

@Composable
private fun CommentItem(model: AppModel, whisper: Whisper, comment: Comment, ghost: Ghost) {
    val t = model.t
    Row(Modifier.fillMaxWidth().alpha(if (comment.n == AppModel.PENDING) 0.6f else 1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (comment.byGhost) Face(ghost, 26.dp, line = 2.dp)
        else Box(Modifier.size(26.dp).background(Edge, CircleShape), contentAlignment = Alignment.Center) { Label(comment.author.take(1).uppercase().ifEmpty { "?" }, style = type(12.sp, weight = FontWeight.Bold)) }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(if (comment.byGhost) ghost.name else comment.author, Modifier.weight(1f, fill = false), type(12.8.sp, weight = FontWeight.Bold), maxLines = 1)
                if (comment.byGhost) Label(t("commentGhost"), Modifier.background(ghost.color, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp), type(10.4.sp, Ink))
                Spacer(Modifier.weight(0.01f))
                Label(model.clock.short(comment.t), style = type(11.2.sp, Muted))
            }
            Label(if (comment.deleted) t("commentDeleted") else comment.body[model.lang], style = type(14.4.sp, if (comment.deleted) Muted else Words).copy(fontStyle = if (comment.deleted) FontStyle.Italic else FontStyle.Normal))
        }
        if (!comment.byGhost && !comment.deleted && comment.n in model.mine) IconButton(R.drawable.ic_x, t("commentDelete"), Modifier.size(32.dp), Muted, icons = 15.dp) { model.deleteComment(whisper, comment) }
    }
}
