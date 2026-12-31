package app.voelgids.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.search

@Composable
fun SearchScreen() {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val nav = actions.nav
    val typed = rememberTextFieldState()
    val query = typed.text.toString()
    val result = remember(query, book) { search(book.birds, query) }
    val recent = library.recent.mapNotNull(book::bird)
    val shown = when { result.isEmptyQuery -> recent; result.found.isNotEmpty() -> result.found; else -> result.maybe }

    Page {
        Row(Modifier.padding(start = 6.dp, end = 20.dp, top = 6.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            IconButton(Icons.back, stringResource(R.string.back), size = 26.dp, onClick = nav::back)
            SearchField(typed, stringResource(R.string.search_hint), Modifier.weight(1f))
        }
        LazyColumn(Modifier.weight(1f)) {
            if (!result.isEmptyQuery && result.found.isEmpty()) item(key = "geen") {
                Text(stringResource(R.string.nothing_found, query.trim()), Modifier.padding(horizontal = 20.dp, vertical = 8.dp), color = Ink.muted)
            }
            if (shown.isNotEmpty()) item(key = "kop") {
                Row(Modifier.fillMaxWidth().padding(end = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.recent).takeIf { result.isEmptyQuery } ?: if (result.found.isEmpty()) stringResource(R.string.did_you_mean) else Afrikaans.birds(shown.size), Modifier.weight(1f))
                    if (result.isEmptyQuery) TextLink(stringResource(R.string.wipe)) { actions.launch { actions.store.clearRecent() } }
                }
            }
            items(shown, key = { it.id }) { b ->
                BirdRow(book, b, b.names.af, b.names.en, words = result.words, onClick = { actions.launch { actions.store.looked(b.id) }; nav.open(Screen.BirdPage(b.id)) }) { if (library.hasSeen(b.id)) SeenMark() }
            }
            item(key = "anders") {
                SectionTitle(stringResource(R.string.name_unknown), Modifier.padding(top = 10.dp))
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 20.dp), Arrangement.spacedBy(10.dp)) {
                    MainButton(stringResource(R.string.tab_identify), Modifier.weight(1f), Icons.identify, Ink.control, Ink.text) { nav.go(Tab.IDENTIFY) }
                    MainButton(stringResource(R.string.tab_groups), Modifier.weight(1f), Icons.groups, Ink.control, Ink.text) { nav.go(Tab.GROUPS) }
                }
            }
        }
    }
}
