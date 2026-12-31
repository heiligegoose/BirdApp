package app.voelgids.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import app.voelgids.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed interface Screen {
    @Serializable data object Home : Screen
    @Serializable data object Groups : Screen
    /** The small groups inside a big one, such as eagles and vultures. */
    @Serializable data class Families(val group: String) : Screen
    @Serializable data class GroupList(val group: String, val family: String? = null) : Screen
    @Serializable data class PlatePages(val plate: String) : Screen
    /** With [adding] the button puts the bird on the running trip, even if it has been seen before. */
    @Serializable data class BirdPage(val bird: String, val adding: Boolean = false) : Screen
    @Serializable data object Search : Screen
    @Serializable data object Identify : Screen
    @Serializable data object LifeList : Screen
    @Serializable data object Trips : Screen
    @Serializable data class TripPage(val trip: Long) : Screen
    @Serializable data object TripAdd : Screen
    @Serializable data object Settings : Screen
}

enum class Tab(val root: Screen, @StringRes val label: Int, val icon: ImageVector) {
    HOME(Screen.Home, R.string.tab_home, Icons.home),
    GROUPS(Screen.Groups, R.string.tab_groups, Icons.groups),
    IDENTIFY(Screen.Identify, R.string.tab_identify, Icons.identify),
    TRIPS(Screen.Trips, R.string.tab_trips, Icons.trips),
    LIFE(Screen.LifeList, R.string.tab_life, Icons.life),
}

@Serializable
data class NavState(val tab: Tab = Tab.HOME, val stacks: Map<Tab, List<Screen>> = emptyMap()) {
    val stack get() = stacks[tab] ?: listOf(tab.root)
}

/** Each tab remembers where it was. Back goes up inside a tab, then to the main page, then out of the app. */
class Navigator(first: NavState = NavState(), private val forget: (String) -> Unit = {}) {
    var state by mutableStateOf(first)
        private set

    /** True while a page needs the whole screen, without the tabs. */
    var fullScreen by mutableStateOf(false)

    val screen get() = state.stack.last()
    val canGoBack get() = state.stack.size > 1 || state.tab != Tab.HOME

    /** Tells one opened screen from another, so each keeps its own scroll position. */
    fun key(tab: Tab = state.tab, depth: Int = state.stack.lastIndex) = "$tab/$depth/${(state.stacks[tab] ?: listOf(tab.root))[depth]}"

    private fun set(tab: Tab, stack: List<Screen>) { state = NavState(tab, state.stacks + (tab to stack)) }

    fun open(screen: Screen) { if (this.screen != screen) set(state.tab, state.stack + screen) }

    fun back() {
        if (state.stack.size > 1) {
            forget(key())
            set(state.tab, state.stack.dropLast(1))
        } else if (state.tab != Tab.HOME) state = state.copy(tab = Tab.HOME)
    }

    /** Tapping the tab you are on goes back to its first page. */
    fun tab(tab: Tab) = if (tab == state.tab) go(tab) else state = state.copy(tab = tab)

    /** Opens a tab at its first page, or at a page on top of that. */
    fun go(tab: Tab, vararg screens: Screen) {
        (state.stacks[tab]?.indices ?: 0..-1).drop(1).forEach { forget(key(tab, it)) }
        set(tab, listOf(tab.root) + screens)
    }

    companion object {
        fun saver(forget: (String) -> Unit) = Saver<Navigator, String>(
            save = { Json.encodeToString(NavState.serializer(), it.state) },
            restore = { Navigator(Json.decodeFromString(NavState.serializer(), it), forget) },
        )
    }
}
