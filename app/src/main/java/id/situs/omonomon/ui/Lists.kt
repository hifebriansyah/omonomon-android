package id.situs.omonomon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import id.situs.omonomon.AppModel
import id.situs.omonomon.Ghost
import id.situs.omonomon.R
import id.situs.omonomon.Route
import id.situs.omonomon.Whisper
import id.situs.omonomon.levelPart
import id.situs.omonomon.objects
import id.situs.omonomon.strings
import org.json.JSONObject

/** A page that scrolls as a whole. */
@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp), content = content)

// ---- the chat list ----

@Composable
fun ChatList(model: AppModel) {
    val t = model.t
    val clock = model.clock
    var menu by remember { mutableStateOf<Ghost?>(null) }
    var clear by remember { mutableStateOf<Ghost?>(null) }
    // the newest chat first; ghosts without one below, in their usual order
    val ghosts = model.content.ghosts.sortedByDescending { model.chat(it.id).lastOrNull()?.let { m -> m.t ?: 0 } ?: -1 }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AppBar("Omon Omon", null, {})
        ghosts.forEach { ghost ->
            val last = model.chat(ghost.id).lastOrNull()
            val time = if (last != null) last.t else model.greeting(ghost).t
            Row(Modifier.fillMaxWidth().drawBehind { drawRect(Line, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - density)) }, verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clickable(role = Role.Button) { model.open(Route.Chat(ghost)) }.padding(start = 14.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Face(ghost, 50.dp, line = 2.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.foundation.text.BasicText(
                                buildAnnotatedString {
                                    append(ghost.name)
                                    withStyle(SpanStyle(Muted, 13.6.sp, FontWeight.Normal)) { append(" ·  ${ghost.status[model.lang]}") }
                                },
                                Modifier.weight(1f), type(16.3.sp, weight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            if (time != null) Label(clock.short(time), style = type(12.sp, Muted))
                        }
                        Label(if (last == null) ghost.greeting[model.lang] else if (last.user) "${t("you")} ${last.text}" else last.text, style = type(14.4.sp, Preview), maxLines = 1)
                    }
                }
                Box {
                    IconButton(R.drawable.ic_ellipsis_vertical, "${t("moreOptions")}: ${ghost.name}", tint = Muted) { menu = ghost }
                    if (menu == ghost) {
                        Popup(Alignment.TopEnd, onDismissRequest = { menu = null }, properties = PopupProperties(focusable = true)) {
                            val shape = RoundedCornerShape(12.dp)
                            Row(
                                Modifier.padding(top = 40.dp, end = 8.dp).clip(shape).background(Menu).border(1.dp, MenuLine, shape).clickable(last != null, role = Role.Button) { menu = null; clear = ghost }.heightIn(min = 48.dp).widthIn(min = 160.dp).padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val ink = if (last != null) Words else Muted
                                Icon(R.drawable.ic_trash_2, ink, 18.dp)
                                Label(t("clearChat"), style = type(15.sp, ink))
                            }
                        }
                    }
                }
            }
        }
        Label(t("mePrivacy"), Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp).clip(CircleShape).clickable(role = Role.Button) { model.open(Route.Privacy) }.padding(14.dp), type(12.5.sp, Muted))
    }
    clear?.let { ghost ->
        Dialog({ clear = null }) {
            Column(Modifier.widthIn(max = 400.dp).clip(RoundedCornerShape(18.dp)).background(Menu).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Label(t("clearConfirm", "name" to ghost.name))
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Outlined(t.cancel) { clear = null }
                    Outlined(t("clearChat")) { model.clearChat(ghost.id); clear = null }
                }
            }
        }
    }
}

// ---- a ghost's profile ----

@Composable
fun ProfilePage(model: AppModel, ghost: Ghost) {
    val t = model.t
    val lang = model.lang
    val level = model.progress.level(ghost.id)
    var whispers by remember { mutableStateOf<List<Whisper>?>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(ghost) { whispers = model.latestOf(ghost.id); loading = false }
    Column(Modifier.fillMaxSize()) {
        AppBar(ghost.name, t("backWord"), model::back)
        Page {
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier.fillMaxWidth().aspectRatio(3f).clip(shape).drawBehind {
                    drawRect(mix(ghost.color, 0.3f, Back))
                    bands(mix(ghost.color, 0.45f, Back), 25f, 51f, down = false)
                }.border(3.dp, Ink, shape),
                contentAlignment = Alignment.Center,
            ) { Label(ghost.name, style = comic(22.4.sp, Color.White)) }
            Row(Modifier.offset(y = (-24).dp).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Face(ghost, 76.dp, line = 3.dp, head = true, frame = model.progress.worn(id.situs.omonomon.Kind.FRAME))
                Column(Modifier.padding(top = 28.dp)) {
                    Label(ghost.name, style = type(20.8.sp, weight = FontWeight.Bold, line = 1.2f))
                    Label(ghost.tagline[lang], style = type(14.4.sp, Muted))
                }
            }
            Label(ghost.description[lang], Modifier.offset(y = (-12).dp), type(line = 1.5f))
            Label("${t("bond")} $level · ${t.title(level)}", Modifier.padding(bottom = 4.dp), type(13.6.sp, Muted))
            Bar(levelPart(model.progress.bond[ghost.id] ?: 0), ghost.color)
            Box(Modifier.padding(top = 14.dp).clip(CircleShape).background(ghost.color).clickable(role = Role.Button) { model.open(Route.Chat(ghost)) }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Label(t("chatWith", "name" to ghost.name), style = type(color = Ink, weight = FontWeight.Bold))
            }

            Heading(t("profileStories"))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                model.content.stories[ghost.id].orEmpty().forEach { story ->
                    if (level < story.level) {
                        Label(t("meStoryLocked", "level" to story.level), style = type(13.2.sp, Muted).copy(fontStyle = FontStyle.Italic))
                    } else {
                        var open by rememberSaveable { mutableStateOf(false) }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Panel).clickable(role = Role.Button) { open = !open }.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Label(story.title[lang], Modifier.weight(1f), comic())
                                Icon(R.drawable.ic_chevron_down, Muted, 18.dp)
                            }
                            if (open) Label(story.text[lang], Modifier.padding(top = 8.dp), type(14.7.sp, Soft, line = 1.5f))
                        }
                    }
                }
            }

            Heading(t("profileWhispers"))
            val list = whispers
            when {
                list == null -> Label(t("whisperError"), style = type(14.4.sp, Muted))
                loading -> Label(t("loadingWord"), style = type(14.4.sp, Muted))
                list.isEmpty() -> Label(t("whisperNone"), style = type(14.4.sp, Muted))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list?.forEach { w ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel).clickable(role = Role.Button) { model.open(Route.OneWhisper(w.n)) }.drawBehind { drawRect(ghost.color, size = size.copy(width = 3 * density)) }.padding(start = 15.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Label(w.text[lang])
                        Label(model.clock.short(w.t), style = type(12.sp, Muted))
                    }
                }
            }
            Label(t("allWhispers"), Modifier.clip(CircleShape).clickable(role = Role.Button) { model.openTab(id.situs.omonomon.Tab.WHISPERS) }.padding(vertical = 12.dp), type(14.sp, LinkInk))
        }
    }
}

// ---- privacy ----

/** The app's own words about privacy (assets/privacy.json): the website's page speaks of ads, sign-in and browsers. */
@Composable
fun PrivacyPage(model: AppModel) {
    val assets = LocalContext.current.assets
    val parts = remember(model.lang) { JSONObject(assets.open("privacy.json").bufferedReader().use { it.readText() }).getJSONArray(model.lang.code).objects().map { it.getString("title") to it.getJSONArray("lines").strings() } }
    Column(Modifier.fillMaxSize()) {
        AppBar(model.t("privacyTitle"), model.t("backWord"), model::back)
        Page {
            parts.forEach { (title, lines) ->
                Label(title, Modifier.padding(top = 18.dp, bottom = 6.dp), type(17.6.sp, weight = FontWeight.Bold))
                lines.forEach { line ->
                    Row(Modifier.padding(bottom = 8.dp)) {
                        if (lines.size > 1) Label("•", Modifier.padding(end = 10.dp), type(15.sp, Muted, line = 1.55f))
                        Label(line, style = type(15.sp, Soft, line = 1.55f))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
