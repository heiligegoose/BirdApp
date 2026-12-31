@file:OptIn(ExperimentalLayoutApi::class)

package app.voelgids.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.Answers
import app.voelgids.core.Bird
import app.voelgids.core.BirdColour
import app.voelgids.core.MapWindow
import app.voelgids.core.SeenAt
import app.voelgids.core.identify
import app.voelgids.core.sharedPlate
import app.voelgids.data.Spot
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime

private const val TODAY = 0
private const val YESTERDAY = -1
private const val RESULT = 6

@Serializable
private data class Asked(
    val step: Int = 1,
    /** One answer is being changed; after it the birds come straight back. */
    val changing: Boolean = false,
    val here: Boolean = true,
    val lat: Double? = null,
    val lon: Double? = null,
    /** Today, yesterday, or a month from 1 to 12. */
    val day: Int = TODAY,
    val size: Int? = null,
    val colours: List<BirdColour> = emptyList(),
    val seenAt: SeenAt? = null,
    /** The bird this turned out to be, and the sighting that was written down for it. */
    val bird: String? = null,
    val sighting: Long? = null,
) {
    fun date(today: LocalDate): LocalDate = when (day) {
        TODAY -> today
        YESTERDAY -> today.minusDays(1)
        else -> today.withDayOfMonth(1).withMonth(day).let { if (it > today) it.minusYears(1) else it }
    }
}

private val askedSaver = Saver<Asked, String>({ Json.encodeToString(Asked.serializer(), it) }, { Json.decodeFromString(Asked.serializer(), it) })

private val swatches = listOf(0xFF15171A, 0xFF8A9299, 0xFFF7F5EE, 0xFF7A5233, 0xFFC8362E, 0xFFE07F2C, 0xFFF0C52E, 0xFF5F8F3A, 0xFF2F6FB5).map { Color(it) }

@Composable
fun IdentifyScreen() {
    val actions = LocalActions.current
    val nav = actions.nav
    var a by rememberSaveable(stateSaver = askedSaver) { mutableStateOf(Asked()) }
    val asking = a.step < RESULT
    DisposableEffect(asking) { nav.fullScreen = asking; onDispose { nav.fullScreen = false } }

    fun next() { a = a.copy(step = if (a.changing) RESULT else a.step + 1, changing = false) }
    fun back() { if (a.changing) a = a.copy(step = RESULT, changing = false) else if (a.step > 1) a = a.copy(step = a.step - 1) else nav.tab(Tab.HOME) }
    BackHandler(a.step > 1) { back() }

    // tapping a size or a place where it sat moves on by itself, after a moment to see what was tapped
    var picked by remember { mutableIntStateOf(0) }
    LaunchedEffect(picked) { if (picked > 0) { delay(300); next() } }

    if (!asking) {
        Results(a, { a = it }) { a = Asked() }
        return
    }
    val answered = when (a.step) { 1 -> a.lat != null; 2 -> true; 3 -> a.size != null; 4 -> a.colours.isNotEmpty(); else -> a.seenAt != null }
    Page {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(Icons.back, stringResource(R.string.back), size = 26.dp) { back() }
            Text(stringResource(R.string.step_of, a.step), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            IconButton(Icons.close, stringResource(R.string.close)) { a = Asked(); nav.tab(Tab.HOME) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.spacedBy(6.dp)) {
            for (n in 1..5) Box(Modifier.weight(1f).height(6.dp).background(if (n <= a.step) Ink.amber else Ink.step, RoundedCornerShape(3.dp)))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            when (a.step) {
                1 -> Where(a) { a = it }
                2 -> When(a) { a = it }
                3 -> HowBig(a) { a = a.copy(size = it); picked++ }
                4 -> WhichColours(a) { a = it }
                5 -> WhatDoing(a) { a = a.copy(seenAt = it); picked++ }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding()) {
            val on = stringResource(if (a.changing || a.step == 5) R.string.show_birds else R.string.next)
            if (answered) MainButton(on, Modifier.fillMaxWidth(), height = 60.dp) { next() }
            else OutlineButton(stringResource(R.string.skip), Modifier.fillMaxWidth().height(60.dp), Ink.text, Ink.outline) { next() }
        }
    }
}

@Composable
private fun Question(title: Int, hint: Int) {
    Text(stringResource(title), Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp).semantics { heading() }, style = Type.page)
    Text(stringResource(hint), Modifier.padding(start = 20.dp, end = 20.dp, top = 5.dp), color = Ink.muted)
}

/** A choice that can be on, with an amber edge when it is. */
@Composable
private fun Choice(on: Boolean, modifier: Modifier = Modifier, ground: Color = Ink.card, radius: Int = 20, enabled: Boolean = true, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(radius.dp)
    Box(modifier.clip(shape).background(ground).border(2.dp, if (on) Ink.amber else Color.Transparent, shape).clickable(enabled, role = Role.RadioButton, onClick = onClick).semantics { selected = on }, Alignment.Center) { content() }
}

@Composable
private fun Tick(modifier: Modifier = Modifier) = Box(modifier.size(28.dp).background(Ink.amber, CircleShape), Alignment.Center) { Icon(Icons.check, null, Modifier.size(18.dp), tint = Ink.onAmber) }

@Composable
private fun Where(a: Asked, set: (Asked) -> Unit) {
    val book = LocalLibrary.current.book
    val locator = LocalActions.current.store.locator
    var allowed by remember { mutableStateOf(locator.isAllowed) }
    var searching by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var tries by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { answer -> allowed = answer.values.any { it }; tries++ }
    LaunchedEffect(allowed, tries) {
        if (!allowed || !a.here || a.lat != null) return@LaunchedEffect
        searching = true
        val spot = locator.current(8000)
        searching = false; failed = spot == null
        if (spot != null) set(a.copy(lat = spot.lat, lon = spot.lon))
    }
    fun near(lat: Double, lon: Double) = book.nearestPlace(lon, lat)?.name.orEmpty()

    Question(R.string.where, R.string.where_hint)
    RegionMap(
        book, stringResource(R.string.where_hint), MapWindow::region, Modifier.padding(top = 18.dp).fillMaxWidth().aspectRatio(412f / 276f),
        places = remember(book) { book.places.filter { it.major } }, onTap = { lon, lat -> set(a.copy(here = false, lat = lat, lon = lon)) },
    ) { win -> if (a.lat != null && a.lon != null) pin(Offset(win.x(a.lon), win.y(a.lat))) }
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), Arrangement.spacedBy(10.dp)) {
        val spot = if (a.here && a.lat != null && a.lon != null) stringResource(R.string.near, near(a.lat, a.lon)) else null
        PlaceChoice(stringResource(R.string.where_i_am), spot ?: stringResource(if (searching) R.string.where_searching else if (!allowed) R.string.where_allow else if (failed) R.string.where_unavailable else R.string.where_allow), a.here && a.lat != null) {
            set(a.copy(here = true, lat = null, lon = null))
            if (allowed) tries++ else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        if (!a.here && a.lat != null && a.lon != null) PlaceChoice(stringResource(R.string.spot_on_map), stringResource(R.string.near, near(a.lat, a.lon)), true) {}
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.pin(at: Offset) {
    val u = 1.dp.toPx()
    val shape = Path().apply {
        moveTo(at.x, at.y); cubicTo(at.x - 5 * u, at.y - 12 * u, at.x - 15 * u, at.y - 16 * u, at.x - 15 * u, at.y - 27 * u)
        cubicTo(at.x - 15 * u, at.y - 47 * u, at.x + 15 * u, at.y - 47 * u, at.x + 15 * u, at.y - 27 * u); cubicTo(at.x + 15 * u, at.y - 16 * u, at.x + 5 * u, at.y - 12 * u, at.x, at.y); close()
    }
    drawPath(shape, Ink.sea, style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u)); drawPath(shape, Ink.amber); drawCircle(Ink.sea, 5.5f * u, Offset(at.x, at.y - 27 * u))
}

@Composable
private fun PlaceChoice(title: String, sub: String, on: Boolean, onClick: () -> Unit) = Choice(on, Modifier.fillMaxWidth(), onClick = onClick) {
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, style = Type.strong); Text(sub, style = Type.small, color = Ink.muted) }
        if (on) Tick()
    }
}

@Composable
private fun When(a: Asked, set: (Asked) -> Unit) {
    val today = LocalDate.now()
    Question(R.string.`when`, R.string.when_hint)
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), Arrangement.spacedBy(10.dp)) {
        PlaceChoice(stringResource(R.string.today), Afrikaans.day(today), a.day == TODAY) { set(a.copy(day = TODAY)) }
        PlaceChoice(stringResource(R.string.yesterday), Afrikaans.day(today.minusDays(1)), a.day == YESTERDAY) { set(a.copy(day = YESTERDAY)) }
    }
    SectionTitle(stringResource(R.string.or_month), Modifier.padding(top = 14.dp))
    Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(10.dp)) {
        for (row in (1..12).chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (m in row) Choice(a.day == m, Modifier.weight(1f).height(58.dp), radius = 16, onClick = { set(a.copy(day = m)) }) { Text(Afrikaans.months[m - 1], fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

@Composable
private fun HowBig(a: Asked, pick: (Int) -> Unit) {
    // the drawings keep their real sizes next to each other
    val drawn = mapOf(0 to (30 to 20), 2 to (66 to 43), 4 to (152 to 102))
    Question(R.string.how_big, R.string.how_big_hint)
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), Arrangement.spacedBy(8.dp)) {
        stringArrayResource(R.array.sizes).forEachIndexed { i, name ->
            val size = drawn[i]
            Choice(a.size == i, Modifier.fillMaxWidth().heightIn(min = if (size != null) 116.dp else 56.dp), if (size != null) Ink.card else Ink.cardDim, onClick = { pick(i) }) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Box(Modifier.width(160.dp).then(if (size != null) Modifier.height(104.dp) else Modifier), Alignment.BottomCenter) { if (size != null) Drawing("size_$i.svg", Modifier.size(size.first.dp, size.second.dp)) }
                    Text(name, Modifier.weight(1f), style = if (size != null) Type.strong.copy(fontSize = 18.sp) else Type.body.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@Composable
private fun WhichColours(a: Asked, set: (Asked) -> Unit) {
    val names = stringArrayResource(R.array.colours)
    Question(R.string.which_colours, R.string.which_colours_hint)
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), Arrangement.spacedBy(10.dp)) {
        for (row in BirdColour.entries.chunked(3)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in row) {
                val on = c in a.colours; val full = a.colours.size > 2 && !on
                Choice(on, Modifier.weight(1f).alpha(if (full) 0.4f else 1f), radius = 22, enabled = !full, onClick = { set(a.copy(colours = if (on) a.colours - c else a.colours + c)) }) {
                    Column(Modifier.fillMaxWidth().padding(7.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(92.dp).clip(RoundedCornerShape(15.dp)).background(swatches[c.ordinal]).border(1.dp, Ink.outline, RoundedCornerShape(15.dp))) { if (on) Tick(Modifier.align(Alignment.TopEnd).padding(6.dp)) }
                        Text(names[c.ordinal], Modifier.padding(bottom = 4.dp), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WhatDoing(a: Asked, pick: (SeenAt) -> Unit) {
    val names = stringArrayResource(R.array.seen_at)
    Question(R.string.what_doing, R.string.what_doing_hint)
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), Arrangement.spacedBy(10.dp)) {
        for (row in SeenAt.entries.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (s in row) Choice(a.seenAt == s, Modifier.weight(1f).height(168.dp), radius = 22, onClick = { pick(s) }) {
                Column(Modifier.padding(6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Drawing("seen_${s.name.lowercase()}.svg", Modifier.size(160.dp, 100.dp))
                    Text(names[s.ordinal], fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Results(a: Asked, set: (Asked) -> Unit, startOver: () -> Unit) {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val nav = actions.nav
    val date = a.date(LocalDate.now())
    val result = remember(a, book) { identify(book, Answers(a.lon, a.lat, date.monthValue, a.size, a.colours, a.seenAt)) }
    val plate = remember(result) { if (a.size == null && a.colours.isEmpty() && a.seenAt == null) null else sharedPlate(book, result.birds) }
    val colours = stringArrayResource(R.array.colours); val sizes = stringArrayResource(R.array.sizes); val seenAt = stringArrayResource(R.array.seen_at)

    Page {
        TopBar(if (result.exact) pluralStringResource(R.plurals.possible_birds, result.birds.size, result.birds.size) else stringResource(R.string.closest_birds), onBack = { set(a.copy(step = 5)) }) {
            TextLink(stringResource(R.string.start_over), Modifier.padding(end = 12.dp), onClick = startOver)
        }
        LazyColumn(Modifier.weight(1f)) {
            item(key = "antwoorde") {
                FlowRow(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(2.dp)) {
                    val answers = listOf(
                        if (a.lat != null && a.lon != null) book.nearestPlace(a.lon, a.lat)?.name else null, Afrikaans.months[date.monthValue - 1], a.size?.let { sizes[it] },
                        a.colours.mapIndexed { i, c -> if (i == 0) colours[c.ordinal] else colours[c.ordinal].lowercase() }.joinToString().ifEmpty { null }, a.seenAt?.let { seenAt[it.ordinal] },
                    )
                    val asks = listOf(R.string.ask_place, null, R.string.ask_size, R.string.ask_colours, R.string.ask_seen_at)
                    answers.forEachIndexed { i, text ->
                        Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Button) { set(a.copy(step = i + 1, changing = true)) }, Alignment.Center) {
                            Text(text ?: asks[i]?.let { stringResource(it) }.orEmpty(), Modifier.background(Ink.control, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 8.dp), style = Type.small, fontWeight = FontWeight.SemiBold, color = if (text == null) Ink.muted else Ink.text)
                        }
                    }
                }
            }
            if (!result.exact || result.birds.isEmpty()) item(key = "uitleg") {
                Text(stringResource(if (result.birds.isEmpty()) R.string.no_birds_here else R.string.closest_birds_hint), Modifier.padding(horizontal = 20.dp, vertical = 6.dp), color = Ink.muted)
            }
            items(result.birds, key = { it.id }) { b ->
                Card(b, a.bird == b.id) {
                    if (a.bird == b.id) actions.launch { a.sighting?.let { actions.store.removeSighting(it) }; set(a.copy(bird = null, sighting = null)) }
                    else actions.launch {
                        a.sighting?.let { actions.store.removeSighting(it) }
                        val now = a.day == TODAY
                        val at = if (now) null else date.atTime(if (a.day == YESTERDAY) LocalDateTime.now().hour else 12, 0)
                        val spot = if (a.lat != null && a.lon != null && !(now && a.here)) Spot(a.lat, a.lon) else null
                        set(a.copy(bird = b.id, sighting = actions.store.addSighting(b, at, spot)))
                    }
                }
            }
            if (plate != null) item(key = "vergelyk") { OutlineButton(stringResource(R.string.compare), Modifier.fillMaxWidth().padding(20.dp)) { nav.open(Screen.PlatePages(plate.id)) } }
        }
    }
}

@Composable
private fun Card(bird: Bird, chosen: Boolean, onChoose: () -> Unit) {
    val book = LocalLibrary.current.book
    val nav = LocalActions.current.nav
    Row(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Ink.card).padding(12.dp), Arrangement.spacedBy(14.dp)) {
        BirdTile(book, bird, Modifier.clickable(role = Role.Button) { nav.open(Screen.BirdPage(bird.id)) }, width = 124.dp, height = 112.dp)
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { nav.open(Screen.BirdPage(bird.id)) }) {
                BirdNames(bird.names.af, bird.names.en, Modifier.weight(1f)); Icon(Icons.forward, null, Modifier.size(20.dp), tint = Ink.muted)
            }
            MainButton(stringResource(if (chosen) R.string.written_down else R.string.this_one), Modifier.padding(top = 4.dp), if (chosen) Icons.check else null, if (chosen) Ink.seen else Ink.amber, if (chosen) Color.White else Ink.onAmber, height = 48.dp, onClick = onChoose)
        }
    }
}
