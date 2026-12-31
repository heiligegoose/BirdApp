@file:OptIn(ExperimentalFoundationApi::class)

package app.voelgids.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.Bird
import app.voelgids.core.LifeEntry
import app.voelgids.core.compareNames
import app.voelgids.data.Library

private class LifePart(val title: String, val colour: Color?, val entries: List<LifeEntry>)

private fun Library.nameOf(e: LifeEntry) = book.bird(e.first.birdId)?.names?.af ?: e.first.name

private fun Library.byMonth() = life.groupBy { Afrikaans.month(it.first.seenAt.toLocalDate()) }.map { (month, entries) -> LifePart(month, null, entries) }

private fun Library.byGroup(others: String): List<LifePart> {
    val groups = life.sortedWith { a, b -> compareNames(nameOf(a), nameOf(b)) }.groupBy { book.bird(it.first.birdId)?.group }
    return book.groups.mapNotNull { g -> groups[g.id]?.let { LifePart(g.name.af.orEmpty(), colour(g.colour), it) } } + listOfNotNull(groups[null]?.let { LifePart(others, Ink.outline, it) })
}

@Composable
fun LifeListScreen() {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val nav = actions.nav
    var side by rememberSaveable { mutableIntStateOf(0) }
    var grouped by rememberSaveable { mutableStateOf(false) }
    val others = stringResource(R.string.not_in_guide)
    val parts = remember(library, grouped) { if (grouped) library.byGroup(others) else library.byMonth() }
    val unseen = remember(library) { book.groups.associateWith { g -> book.birds.filter { it.group == g.id && !library.hasSeen(it.id) } }.filterValues { it.isNotEmpty() } }

    Page {
        TopBar(stringResource(R.string.tab_life), titleSize = 28) { IconButton(Icons.search, stringResource(R.string.search)) { nav.open(Screen.Search) } }
        Row(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(12.dp), Alignment.Bottom) {
            Text("${library.life.size}", style = Type.title.copy(fontSize = 62.sp, lineHeight = 60.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2).sp), color = Ink.amber)
            Text(stringResource(R.string.birds_seen), Modifier.padding(bottom = 8.dp), fontWeight = FontWeight.Medium)
        }
        Switch(listOf(stringResource(R.string.seen), stringResource(R.string.not_seen_yet)), side, Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), fill = true) { side = it }
        if (side == 0) {
            TextLink(stringResource(if (grouped) R.string.by_group else R.string.newest_first), Modifier.padding(horizontal = 20.dp), Icons.sort) { grouped = !grouped }
            // each order starts at its own top
            LazyColumn(Modifier.weight(1f), if (grouped) rememberLazyListState() else rememberLazyListState()) {
                for (p in parts) {
                    stickyHeader(key = "kop-${p.title}") { SectionTitle(p.title, colour = p.colour) }
                    items(p.entries, key = { it.first.birdKey }) { e -> SeenRow(library, e, grouped) { nav.open(Screen.BirdPage(it.id)) } }
                }
                if (parts.isEmpty()) item(key = "leeg") {
                    Text(stringResource(R.string.no_birds_yet_hint), Modifier.padding(20.dp), color = Ink.muted)
                    MainButton(stringResource(R.string.import_lists), Modifier.padding(horizontal = 20.dp), Icons.import) { nav.open(Screen.Settings) }
                }
            }
        } else LazyColumn(Modifier.weight(1f)) {
            for ((g, birds) in unseen) {
                stickyHeader(key = "kop-${g.id}") { SectionTitle(g.name.af.orEmpty(), colour = colour(g.colour)) }
                items(birds, key = { it.id }) { b ->
                    BirdRow(book, b, b.names.af, b.names.en, faded = true, onClick = { nav.open(Screen.BirdPage(b.id)) }) {
                        val label = stringResource(R.string.mark_seen, b.names.af)
                        // with large letters the name needs the room more than the button does
                        if (LocalDensity.current.fontScale > 1.2f) IconButton(Icons.plus, label, Modifier.background(Ink.control, CircleShape), Ink.amber) { actions.see(b) }
                        else MainButton(stringResource(R.string.seen), Modifier.semantics { contentDescription = label }, Icons.plus, Ink.control, Ink.amber, height = 48.dp) { actions.see(b) }
                    }
                }
            }
            if (unseen.isEmpty()) item(key = "alles") { Text(stringResource(R.string.all_seen), Modifier.padding(20.dp), color = Ink.muted) }
        }
    }
}

@Composable
private fun SeenRow(library: Library, e: LifeEntry, year: Boolean, onOpen: (Bird) -> Unit) {
    val bird = library.book.bird(e.first.birdId)
    val where = listOfNotNull(e.first.place, Afrikaans.shortDay(e.first.seenAt.toLocalDate(), year)).joinToString()
    BirdRow(library.book, bird, bird?.names?.af ?: e.first.name, bird?.names?.en, onClick = bird?.let { { onOpen(it) } }, below = { Text(where, style = Type.tiny, color = Ink.soft) })
}
