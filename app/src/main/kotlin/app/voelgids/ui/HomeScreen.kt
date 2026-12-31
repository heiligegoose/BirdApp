package app.voelgids.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans

private class Shortcut(val name: String, val picture: String, val ground: Color, val screen: Screen)

private val shortcuts = listOf(
    Shortcut("Naguile", "naguil.svg", Color(0xFFDFE5DA), Screen.PlatePages("naguile")),
    Shortcut("Visvangers", "visvanger.svg", Color(0xFFD8E4EA), Screen.GroupList("visvangers", "visvangers")),
    Shortcut("Uile", "uil.svg", Color(0xFFEFE3C9), Screen.GroupList("uile-en-naguile", "uile")),
    Shortcut("Troupante", "troupant.svg", Color(0xFFE6DFEB), Screen.GroupList("visvangers", "troupante")),
)

@Composable
fun HomeScreen() {
    val library = LocalLibrary.current
    val actions = LocalActions.current
    val nav = actions.nav
    val newest = library.life.firstOrNull()?.first
    val newestBird = library.book.bird(newest?.birdId)

    Column(Modifier.fillMaxSize().background(Ink.ground).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().background(Color(0xFF17253A))) {
            // the scene stands on the search bar, however tall the status bar or the letters are
            Drawing("scene.svg", Modifier.align(Alignment.BottomCenter).offset(y = 64.dp).fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true).aspectRatio(412f / 392f), ContentScale.FillWidth)
            val picture = newestBird?.media?.takeIf { !it.pictureIsOutline }?.picture
            if (picture != null) Picture(picture, Modifier.align(Alignment.BottomEnd).padding(end = 6.dp).size(206.dp, 106.dp))
            Column(Modifier.statusBarsPadding().padding(bottom = 84.dp)) {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.app_name), style = Type.title.copy(fontSize = 22.sp))
                    IconButton(Icons.settings, stringResource(R.string.settings)) { nav.open(Screen.Settings) }
                }
                Column(Modifier.padding(start = 20.dp, top = 8.dp).width(300.dp).clickable(role = Role.Button) { nav.go(Tab.LIFE) }) {
                    Text(stringResource(R.string.my_life_list), style = Type.small, fontWeight = FontWeight.SemiBold, color = Color(0xFFD5DCE2))
                    Text("${library.life.size}", style = Type.title.copy(fontSize = 92.sp, lineHeight = 86.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-4).sp))
                    if (newest != null) {
                        Text(stringResource(R.string.newest, newestBird?.names?.af ?: newest.name), style = Type.small, fontWeight = FontWeight.Bold)
                        Text((if (newestBird == null) "" else newestBird.names.en + ", ") + Afrikaans.shortDay(newest.seenAt.toLocalDate(), true), style = Type.small)
                    } else {
                        Text(stringResource(R.string.no_birds_yet), style = Type.small, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.no_birds_yet_hint), style = Type.small)
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(19.dp)) {
            SearchBar { nav.open(Screen.Search) }
            IdentifyCard { nav.go(Tab.IDENTIFY) }
            TripCard()
        }
        Column(Modifier.padding(top = 15.dp, bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(stringResource(R.string.bird_groups), style = Type.section)
                TextLink(stringResource(R.string.show_all)) { nav.go(Tab.GROUPS) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
                for (s in shortcuts) Column(Modifier.width(96.dp).clickable(role = Role.Button) { nav.go(Tab.GROUPS, s.screen) }, Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(96.dp, 84.dp).clip(RoundedCornerShape(16.dp)).background(s.ground), Alignment.Center) { Picture(s.picture, Modifier.size(84.dp, 72.dp)) }
                    Text(s.name, style = Type.tiny, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SearchBar(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(27.dp)).background(Ink.text).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Icon(Icons.search, null, Modifier.size(22.dp), tint = Color(0xFF1A2530))
        Text(stringResource(R.string.search_hint), fontWeight = FontWeight.Medium, color = Color(0xFF55626C), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IdentifyCard(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 78.dp).clip(RoundedCornerShape(20.dp)).background(Ink.amber).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Icon(Icons.identify, null, Modifier.size(36.dp), tint = Ink.onAmber)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.identify_a_bird), style = Type.title.copy(fontSize = 21.sp, lineHeight = 25.sp), color = Ink.onAmber)
            Text(stringResource(R.string.identify_steps), style = Type.tiny, fontWeight = FontWeight.Medium, color = Ink.onAmber)
        }
        Icon(Icons.forward, null, Modifier.size(22.dp), tint = Ink.onAmber)
    }
}
