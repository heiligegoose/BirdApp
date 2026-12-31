@file:OptIn(ExperimentalLayoutApi::class)

package app.voelgids.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.voelgids.R
import app.voelgids.TripService
import app.voelgids.core.Bird
import app.voelgids.core.Sighting
import app.voelgids.data.Library
import app.voelgids.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

class Message(val text: String, val action: String?, val onAction: suspend () -> Unit)

/** What the screens can do, apart from showing things. */
class Actions(val store: Store, val nav: Navigator, private val scope: CoroutineScope, private val context: Context) {
    var message by mutableStateOf<Message?>(null)

    fun launch(block: suspend () -> Unit) { scope.launch { block() } }
    fun say(text: String, action: String? = null, onAction: suspend () -> Unit = {}) { message = Message(text, action, onAction) }
    private fun undoable(text: String, undo: suspend () -> Unit) = say(text, context.getString(R.string.undo), undo)

    /** Writes a bird down here and now, and says what that meant. */
    fun see(bird: Bird) = launch {
        val before = store.library.value ?: return@launch
        val id = store.addSighting(bird)
        val name = bird.names.af
        val times = before.activeTrip?.let { t -> before.sightings.count { it.tripId == t.id && it.birdId == bird.id } + 1 } ?: 0
        val text = when {
            before.activeTrip == null -> context.getString(R.string.now_on_life_list, name)
            !before.hasSeen(bird.id) -> context.getString(R.string.new_on_life_list, name)
            times > 1 -> context.getString(R.string.added_times, name, times)
            else -> context.getString(R.string.added_to_trip, name, before.activeTrip.name)
        }
        undoable(text) { store.removeSighting(id) }
    }

    fun remove(sighting: Sighting, name: String) = launch { undoable(context.getString(R.string.removed, name), store.removeSighting(sighting.id)) }

    fun beginTrip() = launch {
        val id = store.beginTrip()
        TripService.start(context)
        nav.go(Tab.TRIPS, Screen.TripPage(id))
    }

    fun endTrip(id: Long) = launch {
        store.endTrip(id)
        TripService.stop(context)
        say(context.getString(R.string.trip_saved), context.getString(R.string.go_on)) { store.continueTrip(id); TripService.start(context) }
    }
}

val LocalActions = staticCompositionLocalOf<Actions> { error("no actions") }
val LocalLibrary = compositionLocalOf<Library> { error("no library") }

@Composable
fun App(store: Store, start: NavState = NavState()) = VoelgidsTheme {
    val library by store.library.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    val nav = rememberSaveable(saver = Navigator.saver { holder.removeState(it) }) { Navigator(start) { holder.removeState(it) } }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current.applicationContext
    val actions = remember { Actions(store, nav, scope, context) }

    Box(Modifier.fillMaxSize().background(Ink.ground)) {
        library?.let { ready ->
            CompositionLocalProvider(LocalActions provides actions, LocalLibrary provides ready) {
                BackHandler(nav.canGoBack) { nav.back() }
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).imePadding()) {
                    Box(Modifier.weight(1f)) {
                        holder.SaveableStateProvider(nav.key()) { Show(nav.screen) }
                        MessageBar(actions, Modifier.align(Alignment.BottomCenter))
                    }
                    if (!nav.fullScreen && !WindowInsets.isImeVisible) TabBar(nav)
                }
            }
        }
    }
}

@Composable
private fun Show(screen: Screen) = when (screen) {
    Screen.Home -> HomeScreen()
    Screen.Groups -> GroupsScreen()
    is Screen.Families -> FamiliesScreen(screen.group)
    is Screen.GroupList -> GroupListScreen(screen.group, screen.family)
    is Screen.PlatePages -> PlateScreen(screen.plate)
    is Screen.BirdPage -> BirdScreen(screen.bird, screen.adding)
    Screen.Search -> SearchScreen()
    Screen.Identify -> IdentifyScreen()
    Screen.LifeList -> LifeListScreen()
    Screen.Trips -> TripsScreen()
    is Screen.TripPage -> TripScreen(screen.trip)
    Screen.TripAdd -> TripAddScreen()
    Screen.Settings -> SettingsScreen()
}

@Composable
private fun TabBar(nav: Navigator) {
    // five names have to fit next to each other, so these grow only a little with the phone's letter size
    val scale = LocalDensity.current.fontScale
    val size = (12f * min(scale, 1.1f) / scale).sp
    Row(Modifier.fillMaxWidth().background(Ink.nav).navigationBarsPadding().height(76.dp).padding(horizontal = 4.dp)) {
        for (tab in Tab.entries) {
            val on = tab == nav.state.tab
            val ink = if (on) Ink.amber else Ink.muted
            Column(
                Modifier.weight(1f).height(76.dp).clickable(role = Role.Tab) { nav.tab(tab) }.semantics { selected = on },
                Arrangement.spacedBy(5.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon, null, Modifier.size(24.dp), tint = ink)
                Text(stringResource(tab.label), style = Type.tiny.copy(fontSize = size, lineHeight = size * 1.25f), fontWeight = FontWeight.SemiBold, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Says what just happened, with a way to undo it, for six seconds. */
@Composable
private fun MessageBar(actions: Actions, modifier: Modifier) {
    val message = actions.message ?: return
    LaunchedEffect(message) { delay(6000); if (actions.message === message) actions.message = null }
    Row(
        modifier.padding(horizontal = 12.dp, vertical = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Ink.text)
            .heightIn(min = 56.dp).padding(start = 18.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message.text, Modifier.weight(1f).padding(vertical = 10.dp), style = Type.small, fontWeight = FontWeight.SemiBold, color = Ink.ground)
        if (message.action != null) Box(
            Modifier.heightIn(min = 56.dp).clickable(role = Role.Button) { actions.message = null; actions.launch(message.onAction) }.padding(horizontal = 18.dp), Alignment.Center,
        ) { Text(message.action, style = Type.small, fontWeight = FontWeight.Bold, color = Ink.seen) }
    }
}
