@file:OptIn(ExperimentalFoundationApi::class)

package app.voelgids.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.Group
import app.voelgids.core.PlatePanel
import kotlinx.coroutines.launch
import kotlin.math.min

/** Short names for the coloured tabs on the edge of the book. */
private val tabNames = mapOf(
    "seevoels" to "See", "watervoels" to "Water", "grondvoels" to "Grond", "uile-en-naguile" to "Uile", "duiwe-en-papegaaie" to "Duiwe",
    "swaels" to "Swaels", "insekvreters" to "Insekte", "nektarvreters" to "Nektar", "saadvreters" to "Saad",
)

/** A big group goes to its small groups when those have their own pictures, otherwise straight to its birds. */
private fun open(group: Group): Screen = if (group.families.all { it.picture != null }) Screen.Families(group.id) else Screen.GroupList(group.id)

@Composable
fun GroupsScreen() {
    val book = LocalLibrary.current.book
    val nav = LocalActions.current.nav
    Page {
        TopBar(stringResource(R.string.bird_groups), titleSize = 28) {
            Text(stringResource(R.string.region), style = Type.small, color = Ink.muted)
            IconButton(Icons.search, stringResource(R.string.search)) { nav.open(Screen.Search) }
        }
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // an odd one out at the end gets the whole width
                items(book.groups.size, span = { GridItemSpan(if (it == book.groups.lastIndex && it % 2 == 0) 2 else 1) }) { i ->
                    val g = book.groups[i]
                    Tile(g.name.af.orEmpty(), g.name.en, null, g.picture, g.colour, 112) { nav.open(open(g)) }
                }
            }
            EdgeTabs(book.groups, null) { nav.open(open(it)) }
        }
    }
}

@Composable
fun FamiliesScreen(groupId: String) {
    val book = LocalLibrary.current.book
    val nav = LocalActions.current.nav
    val group = book.group(groupId) ?: return
    Page {
        TopBar(group.name.af.orEmpty(), group.name.en, nav::back) { IconButton(Icons.search, stringResource(R.string.search)) { nav.open(Screen.Search) } }
        Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(group.families.size) { i ->
                    val f = group.families[i]
                    Tile(f.name.af.orEmpty(), f.name.en, f.hint?.af, f.picture, group.colour, 88) {
                        nav.open(book.plateFor(f.id)?.let { Screen.PlatePages(it.id) } ?: Screen.GroupList(group.id, f.id))
                    }
                }
            }
            EdgeTabs(book.groups, group.id) { g -> if (g.id != group.id) nav.go(Tab.GROUPS, open(g)) }
        }
    }
}

@Composable
private fun Tile(name: String, english: String?, hint: String?, picture: String?, ground: String, height: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(16.dp)).background(colour(ground)), Alignment.Center) {
            Picture(picture, Modifier.size(150.dp, (height - 10).dp))
        }
        Gap(height = 7.dp)
        Text(name, style = Type.strong.copy(fontSize = 16.sp, lineHeight = 20.sp))
        if (english != null) Text(english, style = Type.tiny, color = Ink.muted)
        if (hint != null) Text(hint, Modifier.padding(top = 2.dp), style = Type.tiny.copy(lineHeight = 17.sp))
    }
}

@Composable
private fun EdgeTabs(groups: List<Group>, current: String?, onOpen: (Group) -> Unit) {
    Column(Modifier.width(44.dp).fillMaxHeight(), Arrangement.spacedBy(2.dp), Alignment.End) {
        for (g in groups) {
            val on = current == null || current == g.id
            val label = stringResource(R.string.open_group, g.name.af.orEmpty())
            val name = tabNames[g.id] ?: g.name.af.orEmpty()
            Box(
                // longer names get longer tabs
                Modifier.weight(3f + name.length).width(if (on) 44.dp else 34.dp).clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)).background(colour(g.colour))
                    .clickable(role = Role.Button) { onOpen(g) }.semantics { contentDescription = label; selected = g.id == current },
                Alignment.Center,
            ) { Text(name, Modifier.sideways(), style = Type.tiny.copy(fontSize = 13.sp, lineHeight = 16.sp), fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, softWrap = false) }
        }
    }
}

/** Turns text a quarter to the right, and swaps its width and height along with it. */
private fun Modifier.sideways() = layout { measurable, limits ->
    val p = measurable.measure(Constraints(maxWidth = limits.maxHeight))
    layout(p.height, p.width) { p.placeWithLayer(-(p.width - p.height) / 2, (p.width - p.height) / 2) { rotationZ = 90f } }
}

@Composable
fun GroupListScreen(groupId: String, familyId: String?) {
    val library = LocalLibrary.current
    val book = library.book
    val nav = LocalActions.current.nav
    val group = book.group(groupId) ?: return
    val families = group.families.filter { familyId == null || it.id == familyId }
    val total = book.birds.count { it.group == groupId && (familyId == null || it.family == familyId) }
    Page {
        TopBar(
            (if (familyId == null) group.name.af else families.firstOrNull()?.name?.af).orEmpty(),
            "${if (familyId == null) group.name.en else group.name.af}, ${Afrikaans.birds(total)}", nav::back,
        ) { Box(Modifier.padding(end = 12.dp).size(14.dp, 36.dp).background(colour(group.colour), RoundedCornerShape(5.dp))) }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 14.dp)) {
            for (f in families) {
                val birds = book.birds.filter { it.group == groupId && it.family == f.id }
                if (families.size > 1) stickyHeader(key = "kop-${f.id}") { SectionTitle(f.name.af.orEmpty()) }
                items(birds, key = { it.id }) { b ->
                    BirdRow(book, b, b.names.af, b.names.en, onClick = { nav.open(Screen.BirdPage(b.id)) }) { if (library.hasSeen(b.id)) SeenMark() }
                }
                book.plateFor(f.id)?.let { plate ->
                    item(key = "plaat-${f.id}") { OutlineButton(stringResource(R.string.compare), Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)) { nav.open(Screen.PlatePages(plate.id)) } }
                }
            }
        }
    }
}

@Composable
fun PlateScreen(plateId: String) {
    val book = LocalLibrary.current.book
    val nav = LocalActions.current.nav
    val plate = book.plate(plateId) ?: return
    val pages = rememberPagerState { plate.pages.size }
    val scope = rememberCoroutineScope()
    Page {
        TopBar(plate.name.af.orEmpty(), listOfNotNull(plate.name.en, plate.note.af?.ifEmpty { null }).joinToString(", "), nav::back) {
            if (plate.pages.size > 1) Text(stringResource(R.string.page_of, pages.currentPage + 1, plate.pages.size), fontWeight = FontWeight.SemiBold, color = Ink.amber)
            IconButton(Icons.list, stringResource(R.string.all_as_list)) { nav.open(Screen.GroupList(plate.group, plate.family)) }
        }
        HorizontalPager(pages, Modifier.weight(1f)) { p ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // the birds share the page, but on a short screen they keep a size that can be read and the page scrolls
                val height = max(maxHeight / plate.pages[p].size, maxWidth * (237f / 412f))
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    for (panel in plate.pages[p]) Panel(panel, Modifier.height(height)) { nav.open(Screen.BirdPage(panel.bird)) }
                }
            }
        }
        if (plate.pages.size > 1) PageDots(plate.pages.size, pages.currentPage) { scope.launch { pages.animateScrollToPage(it) } }
    }
}

/** One bird with its differences pointed out. Drawn on 412 by 237 and scaled to whatever room there is. */
@Composable
private fun Panel(panel: PlatePanel, modifier: Modifier, onClick: () -> Unit) {
    val bird = LocalLibrary.current.book.bird(panel.bird) ?: return
    val label = stringResource(R.string.read_about, bird.names.af)
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier.fillMaxWidth().background(colour(panel.colour)).clipToBounds().clickable(role = Role.Button, onClickLabel = label, onClick = onClick), Alignment.TopCenter,
    ) {
        val f = min(maxWidth.value / 412f, maxHeight.value / 237f)
        // the words belong to the drawing, so they grow with it and not with the phone's letter size
        val sp = { size: Float -> (size * f / fontScale).sp }
        Box(Modifier.size((412 * f).dp, (237 * f).dp)) {
            for (p in panel.pictures) Picture(p.file, Modifier.offset((p.x * f).dp, (p.y * f).dp).size((p.w * f).dp, (p.h * f).dp), p.alt.ifEmpty { null })
            Canvas(Modifier.fillMaxSize()) {
                val k = size.width / 412f
                for (l in panel.lines) {
                    drawLine(Ink.callout, Offset(l.x1 * k, l.y1 * k), Offset(l.x2 * k, l.y2 * k), 1.6f * k)
                    drawCircle(Ink.callout, 3f * k, Offset(l.x2 * k, l.y2 * k))
                }
            }
            Column(Modifier.offset((20 * f).dp, (12 * f).dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(bird.names.af, style = Type.title.copy(fontSize = sp(20f), lineHeight = sp(24f)))
                    Icon(Icons.forward, null, Modifier.size((17 * f).dp))
                }
                Text(bird.names.en, style = Type.small.copy(fontSize = sp(15f), lineHeight = sp(19f)), color = Ink.soft)
            }
            for (l in panel.labels) Text(
                l.text, Modifier.offset((l.x * f).dp, (l.y * f).dp).width((l.w * f).dp),
                style = Type.tiny.copy(fontSize = sp(if (l.sign) 16f else 14f), lineHeight = sp(if (l.sign) 20f else 17f), fontWeight = if (l.sign) FontWeight.Bold else FontWeight.SemiBold),
                color = if (l.sign) Ink.text else Ink.callout, softWrap = !l.sign,
            )
        }
    }
}
