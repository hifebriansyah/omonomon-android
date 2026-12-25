package id.situs.omonomon.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import id.situs.omonomon.AppModel
import id.situs.omonomon.R
import id.situs.omonomon.Route
import id.situs.omonomon.Tab
import kotlinx.coroutines.delay

@Composable
fun App(model: AppModel) {
    val pages = rememberSaveableStateHolder()
    val entry = model.stack.last()
    BackHandler(model.stack.size > 1 || model.tab != Tab.WHISPERS) { if (model.stack.size > 1) model.back() else model.openTab(Tab.WHISPERS) }

    // pages that were closed forget where they were scrolled to
    val seen = remember { mutableSetOf<Int>() }
    LaunchedEffect(model.stack) {
        val open = model.stack.map { it.id }.toSet()
        (seen - open).forEach { pages.removeState(it) }
        seen.retainAll(open)
        seen += open
    }

    // looks for new whispers while the app is open, whatever page is shown
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                model.checkNew()
                delay(60_000)
            }
        }
    }
    var toTop by remember { mutableIntStateOf(0) } // counts the taps on the Whispers tab while it is open

    Box(Modifier.fillMaxSize().background(Back), contentAlignment = Alignment.TopCenter) {
        val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)), horizontalAlignment = Alignment.CenterHorizontally) {
            val home = entry.route == Route.Home
            Box(Modifier.weight(1f).widthIn(max = PAGE).fillMaxWidth().then(if (home && !keyboard) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)))) {
                key(entry.id) {
                    pages.SaveableStateProvider(entry.id) {
                        when (val route = entry.route) {
                            Route.Home -> {
                                val tabs = rememberSaveableStateHolder()
                                tabs.SaveableStateProvider(model.tab.name) {
                                    when (model.tab) {
                                        Tab.CHATS -> ChatList(model)
                                        Tab.WHISPERS -> Feed(model, toTop)
                                        Tab.ME -> MePage(model)
                                    }
                                }
                            }
                            is Route.Chat -> ChatPage(model, route.ghost)
                            is Route.Profile -> ProfilePage(model, route.ghost)
                            is Route.OneWhisper -> WhisperPage(model, route.n)
                            Route.Loved -> LovedPage(model)
                            Route.Room -> RoomPage(model)
                            Route.Privacy -> PrivacyPage(model)
                        }
                    }
                }
            }
            if (home && !keyboard) TabBar(model) { toTop++ }
        }
        Toast(model, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun TabBar(model: AppModel, onAgain: () -> Unit) {
    val t = model.t
    Column(Modifier.fillMaxWidth().background(RowBack), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(Line))
        Row(Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)).widthIn(max = PAGE).fillMaxWidth()) {
            listOf(Triple(Tab.CHATS, R.drawable.ic_message_circle, "tabChats"), Triple(Tab.WHISPERS, R.drawable.ic_wind, "tabWhispers"), Triple(Tab.ME, R.drawable.ic_user_round, "tabMe")).forEach { (tab, icon, name) ->
                val current = tab == model.tab
                Column(
                    Modifier.weight(1f).clickable(role = Role.Tab) { if (current && tab == Tab.WHISPERS) onAgain() else model.openTab(tab) }.semantics { selected = current }.padding(top = 8.dp, bottom = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box {
                        Icon(icon, if (current) Brand else Muted, 23.dp)
                        if (tab == Tab.WHISPERS && model.unread && !current) Spacer(Modifier.align(Alignment.TopEnd).size(8.dp).background(Bad, CircleShape))
                    }
                    Label(t(name), style = type(11.5.sp, if (current) Words else Muted))
                }
            }
        }
    }
}

/** Good news, for a few seconds. */
@Composable
private fun Toast(model: AppModel, modifier: Modifier) {
    var shown by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(model.toast) {
        if (model.toast.isEmpty()) return@LaunchedEffect
        shown = model.toast
        delay(1500L + 1500L * model.toast.size)
        model.toast = emptyList()
    }
    AnimatedVisibility(model.toast.isNotEmpty(), modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(top = 8.dp, start = 20.dp, end = 20.dp), enter = fadeIn() + slideInVertically { -it / 3 }, exit = fadeOut()) {
        val shape = RoundedCornerShape(16.dp)
        Column(
            Modifier.shadow(8.dp, shape).clip(shape).background(Menu).border(1.dp, Candle, shape).clickable(role = Role.Button) { model.toast = emptyList() }.semantics { liveRegion = LiveRegionMode.Polite }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { shown.forEach { Label(it, style = type(14.sp)) } }
    }
}

fun share(context: Context, address: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, address)
    context.startActivity(Intent.createChooser(send, null))
}
