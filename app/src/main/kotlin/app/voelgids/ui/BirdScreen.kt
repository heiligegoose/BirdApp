@file:OptIn(ExperimentalLayoutApi::class)

package app.voelgids.ui

import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.R
import app.voelgids.core.Afrikaans
import app.voelgids.core.Bird
import app.voelgids.core.MapWindow
import kotlinx.coroutines.launch

@Composable
fun BirdScreen(birdId: String, adding: Boolean) {
    val library = LocalLibrary.current
    val book = library.book
    val actions = LocalActions.current
    val bird = book.bird(birdId) ?: return
    val pages = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    var big by rememberSaveable { mutableStateOf(false) }
    val mine = library.sightings.filter { it.birdId == birdId }.sortedByDescending { it.seenAt }

    Page {
        TopBar(bird.names.af, bird.names.en, actions.nav::back, titleSize = if (bird.names.af.length > 23) 21 else if (bird.names.af.length > 19) 23 else 26, italic = true) {
            val label = stringResource(R.string.bigger_letters)
            Box(Modifier.size(52.dp, 48.dp).semantics { contentDescription = label }) { LettersButton(big) { big = !big } }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            HorizontalPager(pages, Modifier.fillMaxWidth().height(356.dp)) { page -> if (page == 0) PicturePage(bird, colour(book.groupOf(bird).colour)) else MapPage(bird) }
            // with very large letters the button goes on a line of its own
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 9.dp), Arrangement.SpaceBetween, Arrangement.spacedBy(8.dp)) {
                Switch(listOf(stringResource(R.string.picture), stringResource(R.string.map)), pages.currentPage) { scope.launch { pages.animateScrollToPage(it) } }
                when {
                    adding && library.activeTrip != null -> MainButton(stringResource(R.string.add_to_trip), icon = Icons.plus) {
                        actions.see(bird); actions.nav.go(Tab.TRIPS, Screen.TripPage(library.activeTrip.id))
                    }
                    mine.isEmpty() -> MainButton(stringResource(R.string.seen), icon = Icons.plus) { actions.see(bird) }
                    else -> Row(Modifier.height(54.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Icon(Icons.check, null, Modifier.size(22.dp), tint = Ink.green)
                        Text(stringResource(R.string.on_life_list), style = Type.button, color = Ink.green)
                    }
                }
            }
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), Arrangement.spacedBy(14.dp)) {
                val t = bird.afrikaans
                val none = stringResource(R.string.no_information)
                for ((title, text) in listOf(R.string.sexes to t.sexes, R.string.juvenile to t.juvenile, R.string.status to t.status, R.string.habitat to t.habitat, R.string.food to t.food)) {
                    Part(stringResource(title)) { Words(text ?: none, big) }
                }
                Part(stringResource(R.string.call)) {
                    Words(t.call ?: none, big)
                    val sound = bird.media.callAudio
                    if (sound == null) Text(stringResource(R.string.no_recording), Modifier.padding(top = 4.dp), style = Type.tiny, color = Ink.muted) else CallPlayer(sound)
                }
                if (mine.isNotEmpty()) Part(stringResource(R.string.my_sightings)) {
                    val unknown = stringResource(R.string.unknown_place)
                    val remove = stringResource(R.string.remove)
                    for (s in mine) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${Afrikaans.day(s.seenAt.toLocalDate(), true)}, ${s.place ?: unknown}", Modifier.weight(1f), style = Type.body)
                        IconButton(Icons.close, "$remove: ${Afrikaans.day(s.seenAt.toLocalDate(), true)}", tint = Ink.muted, size = 20.dp) { actions.remove(s, bird.names.af) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LettersButton(big: Boolean, onClick: () -> Unit) {
    val state = if (big) "aan" else "af"
    Box(Modifier.fillMaxSize().then(Modifier.semantics { stateDescription = state }).pressable(onClick), Alignment.Center) {
        Text(
            buildAnnotatedString { append("A"); withStyle(SpanStyle(fontSize = 16.sp)) { append("A") } },
            Modifier.clearAndSetSemantics {}, style = Type.title.copy(fontSize = 25.sp), color = Ink.amber,
        )
    }
}

@Composable
private fun Part(title: String, content: @Composable () -> Unit) = Column {
    Text(title, Modifier.semantics { heading() }, style = Type.title.copy(fontSize = 19.sp, lineHeight = 25.sp), color = Ink.amber)
    content()
}

@Composable
private fun Words(text: String, big: Boolean) = Text(text, style = if (big) Type.body.copy(fontSize = 20.sp, lineHeight = 29.sp) else Type.body)

@Composable
private fun PicturePage(bird: Bird, ground: Color) {
    Box(Modifier.fillMaxSize().background(ground), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // a low hill behind the bird's feet
            val x = size.width / 412f; val y = size.height / 356f
            drawPath(
                Path().apply {
                    moveTo(0f, 262 * y); cubicTo(90 * x, 246 * y, 190 * x, 274 * y, 280 * x, 256 * y); cubicTo(340 * x, 246 * y, 380 * x, 254 * y, 412 * x, 248 * y)
                    lineTo(size.width, size.height); lineTo(0f, size.height); close()
                },
                Color.Black, alpha = 0.17f,
            )
        }
        Picture(bird.media.picture, Modifier.size(320.dp, 300.dp), bird.names.af)
    }
}

@Composable
private fun MapPage(bird: Bird) {
    val book = LocalLibrary.current.book
    val area = remember(bird) { book.area(bird.id) }
    // a bird of one small area gets a closer map
    val window: (Float, Float) -> MapWindow = remember(bird) {
        { w, h ->
            val b = area.bounds
            if (b != null && b.east - b.west < 9 && b.north - b.south < 7) MapWindow.around(listOf(b.north to b.west, b.south to b.east), w, h, minKm = 1300.0, margin = 1.8) else MapWindow.region(w, h)
        }
    }
    Column(Modifier.fillMaxSize().background(Ink.ground)) {
        Box(Modifier.fillMaxWidth().height(276.dp)) {
            RegionMap(book, stringResource(R.string.range_of, bird.names.af), window, Modifier.fillMaxSize(), area, book.places)
            Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp), Arrangement.spacedBy(4.dp)) {
                Key(Ink.range, stringResource(R.string.occurs)); Key(Ink.text, stringResource(R.string.city))
            }
        }
        Months(bird)
    }
}

@Composable
private fun Key(colour: Color, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(11.dp).background(colour, CircleShape))
    Text(text, style = Type.tiny, fontWeight = FontWeight.SemiBold)
}

/** July to June, green when the bird is here and a white dot when it breeds. */
@Composable
private fun Months(bird: Bird) {
    val m = bird.months
    val all = stringResource(R.string.all_year); val never = stringResource(R.string.never_here)
    fun words(l: List<Int>) = if (l.size == 12) all else if (l.isEmpty()) never else l.joinToString { Afrikaans.months[it - 1] }
    val label = stringResource(R.string.months_present, words(m.present), words(m.breeding))
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp).clearAndSetSemantics { contentDescription = label }, Arrangement.spacedBy(2.dp)) {
        for (n in (7..12) + (1..6)) Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp), Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(24.dp).background(if (n in m.present) Ink.present else Ink.control), Alignment.Center) {
                if (n in m.breeding) Box(Modifier.size(10.dp).background(Color.White, CircleShape))
            }
            Text(Afrikaans.months[n - 1].take(1), style = Type.tiny.copy(lineHeight = 17.sp), fontWeight = FontWeight.SemiBold)
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally)) {
        val style = Type.tiny.copy(fontSize = 13.sp, lineHeight = 16.sp)
        Text(stringResource(R.string.green_present), style = style, color = Ink.muted)
        Text(stringResource(if (m.breeding.isEmpty()) R.string.does_not_breed else R.string.white_breeding), style = style, color = Ink.muted)
    }
}

/** Plays a recording from the app's own files (calls/...) or from the web. */
@Composable
private fun CallPlayer(sound: String) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    fun stop() { player?.release(); player = null }
    DisposableEffect(sound) { onDispose { stop() } }
    MainButton(stringResource(if (player == null) R.string.play_call else R.string.stop_call), Modifier.padding(top = 10.dp), if (player == null) Icons.play else Icons.stop, Ink.control, Ink.text, height = 48.dp) {
        if (player != null) stop() else player = MediaPlayer().apply {
            if (sound.startsWith("http")) setDataSource(sound) else context.assets.openFd("calls/$sound").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stop() }
            setOnErrorListener { _, _, _ -> stop(); true }
            prepareAsync()
        }
    }
}
