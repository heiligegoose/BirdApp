@file:OptIn(ExperimentalFoundationApi::class)

package app.voelgids.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.Bird
import app.voelgids.core.BirdBook
import app.voelgids.core.MapWindow
import app.voelgids.core.RoutePoint
import app.voelgids.core.Sighting
import app.voelgids.core.TripLine
import app.voelgids.core.search
import app.voelgids.core.tripLines
import app.voelgids.data.Library
import app.voelgids.data.Trip
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Starts a trip, after asking to use the phone's position and to show the notification that goes with it. */
@Composable
private fun rememberBeginTrip(): () -> Unit {
    val actions = LocalActions.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { actions.beginTrip() }
    return {
        ask.launch(
            listOfNotNull(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null).toTypedArray(),
        )
    }
}

private fun birdsOn(library: Library, trip: Trip) = library.sightings.filter { it.tripId == trip.id }.distinctBy { it.birdKey }.size

@Composable
fun TripCard() {
    val library = LocalLibrary.current
    val actions = LocalActions.current
    val nav = actions.nav
    val trip = library.activeTrip
    if (trip == null) { BeginCard(); return }
    val route by remember(trip.id) { actions.store.route(trip.id) }.collectAsState(emptyList())
    Row(Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(20.dp)).background(Ink.card).clickable(role = Role.Button) { nav.go(Tab.TRIPS, Screen.TripPage(trip.id)) }) {
        TripMap(library.book, route, library.sightings.filter { it.tripId == trip.id }, trip, Modifier.width(132.dp).fillMaxHeight(), small = true)
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 12.dp, top = 14.dp)) {
            Text(stringResource(if (actions.store.locator.canRecord) R.string.trip_recording else R.string.trip_no_gps), style = Type.tiny.copy(fontSize = 13.sp), fontWeight = FontWeight.SemiBold, color = Ink.amber)
            Text(trip.name, style = Type.title.copy(fontSize = 19.sp, lineHeight = 25.sp), maxLines = 1)
            Text("${Afrikaans.birds(birdsOn(library, trip))}, ${Afrikaans.km(trip.lengthM)} km", style = Type.tiny, color = Ink.muted)
            Row(Modifier.padding(top = 4.dp).heightIn(min = 48.dp).clickable(role = Role.Button) { nav.go(Tab.TRIPS, Screen.TripPage(trip.id), Screen.TripAdd) }, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Icon(Icons.plus, null, Modifier.size(20.dp)); Text(stringResource(R.string.add_bird), style = Type.small, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BeginCard(amber: Boolean = false) {
    val begin = rememberBeginTrip()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).clip(RoundedCornerShape(20.dp)).background(if (amber) Ink.amber else Ink.card).clickable(role = Role.Button) { begin() }.padding(horizontal = 18.dp, vertical = 14.dp),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        val ink = if (amber) Ink.onAmber else Ink.text
        Icon(Icons.record, null, Modifier.size(36.dp), tint = if (amber) Ink.onAmber else Ink.amber)
        Column {
            Text(stringResource(R.string.begin_trip), style = Type.title.copy(fontSize = 21.sp, lineHeight = 26.sp), color = ink)
            Text(stringResource(R.string.begin_trip_hint), style = Type.tiny, color = if (amber) ink else Ink.muted)
        }
    }
}

@Composable
fun TripsScreen() {
    val library = LocalLibrary.current
    val nav = LocalActions.current.nav
    val years = remember(library) { library.trips.sortedByDescending { it.started }.groupBy { it.started.year } }
    val news = remember(library) { library.life.groupingBy { it.first.tripId }.eachCount() }
    Page {
        TopBar(stringResource(R.string.tab_trips), titleSize = 28)
        LazyColumn(Modifier.weight(1f)) {
            item(key = "begin") { Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) { if (library.activeTrip != null) TripCard() else BeginCard(amber = true) } }
            for ((year, trips) in years) {
                val done = trips.filterNot { it.isActive }
                if (done.isEmpty()) continue
                stickyHeader(key = "kop-$year") { SectionTitle("$year") }
                items(done, key = { it.id }) { t -> TripRow(library, t, news[t.id] ?: 0) { nav.open(Screen.TripPage(t.id)) } }
            }
            if (library.trips.none { !it.isActive }) item(key = "geen") { Text(stringResource(R.string.no_trips), Modifier.padding(20.dp), color = Ink.muted) }
        }
    }
}

@Composable
private fun TripRow(library: Library, trip: Trip, new: Int, onClick: () -> Unit) {
    val spots = remember(library, trip) { library.sightings.filter { it.tripId == trip.id && it.lat != null } }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 88.dp).padding(horizontal = 20.dp, vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Box(Modifier.size(92.dp, 72.dp).clip(RoundedCornerShape(14.dp)).background(Ink.control), Alignment.Center) {
            if (spots.isEmpty()) Icon(Icons.trips, null, Modifier.size(30.dp), tint = Ink.muted) else {
                val around = remember(spots) { spots.map { it.lat!! to it.lon!! } }
                val window: (Float, Float) -> MapWindow = remember(around) { { w, h -> MapWindow.around(around, w, h, minKm = 850.0) } }
                RegionMap(library.book, trip.place, window, Modifier.fillMaxSize()) { win -> for ((lat, lon) in around) drawCircle(Ink.amber, 4.5.dp.toPx(), Offset(win.x(lon), win.y(lat))) }
            }
        }
        val birds = birdsOn(library, trip)
        BirdNames(trip.name, listOfNotNull(trip.place.ifEmpty { null }, Afrikaans.day(trip.started.toLocalDate())).joinToString(), Modifier.weight(1f)) {
            // an imported trip only has its birds here once its own file is imported; the new ones we always know
            Text(if (trip.imported) "$new ${stringResource(R.string.new_birds)}" else "${Afrikaans.birds(birds)}, ${Afrikaans.km(trip.lengthM)} km", style = Type.tiny, color = Ink.soft)
        }
        Icon(Icons.forward, null, Modifier.size(20.dp), tint = Ink.muted)
    }
}

/** Birds seen at about the same spot. */
private class Pin(val x: Float, val y: Float, val sightings: List<Sighting>)

private fun pins(win: MapWindow, sightings: List<Sighting>, near: Float): List<Pin> {
    val out = ArrayList<Triple<Float, Float, MutableList<Sighting>>>()
    for (s in sightings) {
        val x = win.x(s.lon ?: continue); val y = win.y(s.lat ?: continue)
        val at = out.find { hypot(it.first - x, it.second - y) < near }
        if (at != null) at.third += s else out += Triple(x, y, mutableListOf(s))
    }
    return out.map { Pin(it.first, it.second, it.third) }
}

@Composable
private fun TripMap(
    book: BirdBook, route: List<RoutePoint>, sightings: List<Sighting>, trip: Trip, modifier: Modifier, small: Boolean = false,
    lit: (Sighting) -> Boolean = { true }, onPin: ((List<Sighting>) -> Unit)? = null,
) {
    val spots = remember(route, sightings) { route.map { it.lat to it.lon } + sightings.mapNotNull { s -> s.lat?.let { it to s.lon!! } } }
    val window: (Float, Float) -> MapWindow = remember(spots, trip.imported) {
        { w, h -> if (spots.isEmpty()) MapWindow.region(w, h) else MapWindow.around(spots, w, h, minKm = if (trip.imported) 60.0 else 1.5, margin = 1.45) }
    }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val win = remember(window, constraints) { window(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()) }
        RegionMap(book, stringResource(R.string.trip_map), window, Modifier.fillMaxSize(), places = if (small) emptyList() else book.places) { w -> route(w, route, trip.isActive, small) }
        // a trip with a route gets small dots along it; one without gets numbers
        val numbered = route.isEmpty()
        val size = if (small) 10.dp else if (numbered) 30.dp else 16.dp
        val found = remember(win, sightings, numbered) { pins(win, sightings, with(density) { size.toPx() * 0.85f }) }
        for (p in found) {
            val touch = if (onPin == null) size else 40.dp
            val label = p.sightings.map { book.bird(it.birdId)?.names?.af ?: it.name }.distinct().joinToString()
            Box(
                Modifier.offset(with(density) { p.x.toDp() } - touch / 2, with(density) { p.y.toDp() } - touch / 2).size(touch).clip(CircleShape)
                    .then(if (onPin == null) Modifier else Modifier.clickable(role = Role.Button) { onPin(p.sightings) }.semantics { contentDescription = label }),
                Alignment.Center,
            ) {
                Box(Modifier.size(size).alpha(if (p.sightings.any(lit)) 1f else 0.3f).background(if (numbered) Ink.amber else Ink.text, CircleShape).border(if (small) 1.dp else 2.dp, Ink.sea, CircleShape), Alignment.Center) {
                    if (numbered && !small) Text("${p.sightings.distinctBy { it.birdKey }.size}", style = Type.tiny, fontWeight = FontWeight.Bold, color = Ink.onAmber)
                }
            }
        }
    }
}

private fun DrawScope.route(win: MapWindow, points: List<RoutePoint>, active: Boolean, small: Boolean) {
    if (points.isEmpty()) return
    val path = Path().apply { points.forEachIndexed { i, p -> if (i == 0) moveTo(win.x(p.lon), win.y(p.lat)) else lineTo(win.x(p.lon), win.y(p.lat)) } }
    drawPath(path, Ink.amber, style = Stroke((if (small) 3 else 5).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    val end = Offset(win.x(points.last().lon), win.y(points.last().lat))
    if (active) { drawCircle(Ink.amber, (if (small) 10 else 17).dp.toPx(), end, alpha = 0.35f); drawCircle(Ink.amber, (if (small) 5 else 8).dp.toPx(), end) }
}

@Composable
fun TripScreen(tripId: Long) {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val nav = actions.nav
    val trip = library.trip(tripId) ?: return
    val route by remember(tripId) { actions.store.route(tripId) }.collectAsState(emptyList())
    val lines = remember(library, tripId) { tripLines(tripId, library.sightings) }
    val sightings = remember(library, tripId) { library.sightings.filter { it.tripId == tripId } }
    // on a short phone the list below needs the room
    val mapHeight = with(LocalDensity.current) { min(232.dp, LocalWindowInfo.current.containerSize.height.toDp() * 0.25f) }
    /** The bird whose spots are lit up, or the birds of the pin that was tapped. */
    var bird by rememberSaveable { mutableStateOf<String?>(null) }
    var pin by remember(tripId) { mutableStateOf<Set<Long>>(emptySet()) }
    val shown = if (pin.isEmpty()) lines else lines.filter { l -> sightings.any { it.birdKey == l.birdKey && it.id in pin } }
    val days = shown.groupBy { it.latest.seenAt.toLocalDate() }

    Page {
        TripTitle(trip, sightings, actions.store.locator.canRecord, nav::back) { name -> actions.launch { actions.store.renameTrip(trip.id, name) } }
        TripMap(
            book, route, sightings, trip, Modifier.fillMaxWidth().height(mapHeight),
            lit = { s -> if (pin.isNotEmpty()) s.id in pin else bird == null || s.birdKey == bird },
        ) { at -> val ids = at.map { it.id }.toSet(); pin = if (pin == ids) emptySet() else ids; bird = null }
        Numbers(trip, lines, sightings)
        if (trip.isActive) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
            MainButton(stringResource(R.string.add_bird), Modifier.weight(1f), Icons.plus) { nav.open(Screen.TripAdd) }
            MainButton(stringResource(R.string.stop), icon = Icons.stop, ground = Ink.control, ink = Ink.text) { actions.endTrip(trip.id) }
        }
        LazyColumn(Modifier.weight(1f)) {
            if (pin.isNotEmpty()) item(key = "filter") { TextLink(stringResource(R.string.birds_at_spot, Afrikaans.birds(shown.size)), Modifier.padding(horizontal = 20.dp)) { pin = emptySet() } }
            for ((day, birds) in days) {
                if (lines.any { it.latest.seenAt.toLocalDate() != lines[0].latest.seenAt.toLocalDate() }) stickyHeader(key = "dag-$day") { SectionTitle(Afrikaans.day(day)) }
                items(birds, key = { it.birdKey }) { l -> LineRow(library, l, trip, bird == l.birdKey) { bird = if (bird == l.birdKey) null else l.birdKey; pin = emptySet() } }
            }
            if (lines.isEmpty()) item(key = "leeg") { Text(stringResource(R.string.trip_empty), Modifier.padding(20.dp), color = Ink.muted) }
        }
    }
}

@Composable
private fun TripTitle(trip: Trip, sightings: List<Sighting>, recording: Boolean, onBack: () -> Unit, onRename: (String) -> Unit) {
    var writing by rememberSaveable { mutableStateOf(false) }
    if (writing) {
        val name = rememberTextFieldState(trip.name)
        val here = remember { FocusRequester() }
        LaunchedEffect(Unit) { here.requestFocus() }
        fun done() { if (name.text.isNotBlank()) onRename(name.text.toString()); writing = false }
        val label = stringResource(R.string.trip_name)
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                name, Modifier.weight(1f).focusRequester(here).background(Ink.control, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp).semantics { contentDescription = label },
                textStyle = Type.title.copy(fontSize = 22.sp), lineLimits = TextFieldLineLimits.SingleLine, cursorBrush = SolidColor(Ink.amber),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), onKeyboardAction = { done() },
            )
            IconButton(Icons.check, stringResource(R.string.rename_trip), tint = Ink.amber) { done() }
        }
        return
    }
    val dates = Afrikaans.span(trip.started.toLocalDate(), (sightings.maxOfOrNull { it.seenAt } ?: trip.ended ?: trip.started).toLocalDate().coerceAtLeast(trip.started.toLocalDate()))
    TopBar(
        trip.name, if (trip.isActive) stringResource(if (recording) R.string.trip_recording else R.string.trip_no_gps) else listOfNotNull(trip.place.ifEmpty { null }, dates).joinToString(),
        onBack, subColour = if (trip.isActive) Ink.amber else Ink.muted,
    ) { IconButton(Icons.pencil, stringResource(R.string.rename_trip), tint = Ink.muted, size = 22.dp) { writing = true } }
}

@Composable
private fun Numbers(trip: Trip, lines: List<TripLine>, sightings: List<Sighting>) {
    val now by produceState(LocalDateTime.now(), trip) { while (trip.isActive) { value = LocalDateTime.now(); delay(5000) } }
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), Arrangement.spacedBy(26.dp)) {
        if (!trip.imported) {
            Number(Afrikaans.km(trip.lengthM), stringResource(R.string.km))
            Number(Afrikaans.duration(ChronoUnit.MINUTES.between(trip.started, trip.ended ?: now).coerceAtLeast(0)), "")
        }
        Number("${lines.size}", pluralStringResource(R.plurals.birds_word, lines.size))
        if (trip.imported) {
            Number("${lines.count { it.isNew }}", stringResource(R.string.new_birds))
            val days = sightings.map { it.seenAt.toLocalDate() }.distinct().size
            if (days > 0) Number("$days", pluralStringResource(R.plurals.days_word, days))
        }
    }
}

@Composable
private fun Number(number: String, word: String) = Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(number, Modifier.alignByBaseline(), style = Type.title.copy(fontSize = 24.sp)); if (word.isNotEmpty()) Text(word, Modifier.alignByBaseline(), style = Type.small, color = Ink.muted)
}

@Composable
private fun LineRow(library: Library, l: TripLine, trip: Trip, lit: Boolean, onTap: () -> Unit) {
    val nav = LocalActions.current.nav
    val actions = LocalActions.current
    val bird = library.book.bird(l.latest.birdId)
    val time = Afrikaans.time(l.latest.seenAt)
    Row(Modifier.fillMaxWidth().background(if (lit) Ink.card else Ink.ground).heightIn(min = 88.dp).padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val label = bird?.let { stringResource(R.string.read_about, it.names.af) }
        BirdTile(library.book, bird, if (bird == null) Modifier else Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = label) { nav.open(Screen.BirdPage(bird.id)) }.semantics { contentDescription = label!! })
        Column(Modifier.weight(1f)) {
            Box(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onTap).heightIn(min = 72.dp).padding(start = 14.dp), Alignment.CenterStart) {
                BirdNames(bird?.names?.af ?: l.latest.name, bird?.names?.en) {
                    Row(Modifier.padding(top = 2.dp), Arrangement.spacedBy(8.dp)) {
                        Text(if (l.times > 1) stringResource(R.string.times_last, l.times, time) else time, style = Type.tiny, color = if (lit) Ink.amber else Ink.soft)
                        if (l.isNew && !trip.imported) Text(stringResource(R.string.is_new), style = Type.tiny, fontWeight = FontWeight.Bold, color = Ink.green)
                    }
                }
            }
            if (lit && bird != null) Row(Modifier.padding(start = 14.dp).heightIn(min = 48.dp).clickable(role = Role.Button) { nav.open(Screen.BirdPage(bird.id)) }, Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                Text(stringResource(R.string.read_about, "voël"), style = Type.small, fontWeight = FontWeight.Bold, color = Ink.amber); Icon(Icons.forward, null, Modifier.size(18.dp), tint = Ink.amber)
            }
        }
        if (trip.isActive && bird != null) IconButton(Icons.plus, stringResource(R.string.another, bird.names.af), Modifier.background(Ink.control, CircleShape), Ink.amber) { actions.see(bird) }
    }
}

@Composable
fun TripAddScreen() {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val nav = actions.nav
    val trip = library.activeTrip
    // the trip was stopped, from here there is nothing to add to
    if (trip == null) { LaunchedEffect(Unit) { nav.back() }; return }
    val typed = rememberTextFieldState()
    val query = typed.text.toString()
    val counts = remember(library) { library.sightings.filter { it.tripId == trip.id && it.birdId != null }.groupingBy { it.birdId!! }.eachCount() }
    val result = remember(query, book) { search(book.birds, query) }
    val found = result.found.ifEmpty { result.maybe }

    Page {
        Row(Modifier.padding(start = 6.dp, end = 20.dp, top = 6.dp, bottom = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            IconButton(Icons.back, stringResource(R.string.back), size = 26.dp, onClick = nav::back)
            SearchField(typed, stringResource(R.string.which_bird), Modifier.weight(1f), focus = false)
        }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink.card).clickable(role = Role.Button) { nav.go(Tab.IDENTIFY) }.heightIn(min = 52.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icon(Icons.identify, null, Modifier.size(24.dp), tint = Ink.amber)
            Text(stringResource(R.string.name_unknown), Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Text(stringResource(R.string.tab_identify), fontWeight = FontWeight.SemiBold, color = Ink.amber)
        }
        LazyColumn(Modifier.weight(1f)) {
            if (result.isEmptyQuery) {
                val (on, rest) = book.birds.partition { it.id in counts }
                if (on.isNotEmpty()) { stickyHeader(key = "kop-reeds") { SectionTitle(stringResource(R.string.already_on_trip)) }; items(on, key = { it.id }) { AddRow(it, counts[it.id] ?: 0) } }
                stickyHeader(key = "kop-alles") { SectionTitle(stringResource(R.string.all_birds)) }; items(rest, key = { it.id }) { AddRow(it, 0) }
            } else {
                item(key = "kop") {
                    if (result.found.isEmpty()) Text(stringResource(R.string.nothing_found, query.trim()), Modifier.padding(horizontal = 20.dp, vertical = 12.dp), color = Ink.muted)
                    if (found.isNotEmpty()) SectionTitle(if (result.found.isEmpty()) stringResource(R.string.did_you_mean) else Afrikaans.birds(found.size))
                }
                items(found, key = { it.id }) { AddRow(it, counts[it.id] ?: 0, result.words) }
            }
        }
    }
}

@Composable
private fun AddRow(bird: Bird, times: Int, words: List<String> = emptyList()) {
    val library = LocalLibrary.current
    val actions = LocalActions.current
    val label = stringResource(R.string.read_about, bird.names.af)
    val add = stringResource(R.string.add_named, bird.names.af)
    Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        BirdTile(library.book, bird, Modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClickLabel = label) { actions.nav.open(Screen.BirdPage(bird.id, adding = true)) }.semantics { contentDescription = label }, height = 66.dp)
        Row(Modifier.weight(1f).clickable(role = Role.Button, onClickLabel = add) { actions.see(bird); actions.nav.back() }.heightIn(min = 66.dp).padding(start = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            BirdNames(bird.names.af, bird.names.en, Modifier.weight(1f), words)
            if (times > 0) Text(stringResource(R.string.times, times), style = Type.small, fontWeight = FontWeight.SemiBold, color = Ink.soft)
            Icon(Icons.plus, null, Modifier.size(24.dp), tint = Ink.amber)
        }
    }
}
