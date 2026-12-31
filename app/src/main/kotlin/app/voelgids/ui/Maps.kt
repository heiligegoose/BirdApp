package app.voelgids.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.voelgids.core.Area
import app.voelgids.core.BirdBook
import app.voelgids.core.MapWindow
import app.voelgids.core.Place

private fun MapWindow.path(area: Area) = Path().apply {
    fillType = PathFillType.EvenOdd
    for (r in area.rings) {
        for (i in r.indices step 2) if (i == 0) moveTo(x(r[0]), y(r[1])) else lineTo(x(r[i]), y(r[i + 1]))
        close()
    }
}

private class Label(val place: Place, val text: TextLayoutResult, val dot: Offset, val at: Offset)

/**
 * A map drawn from the app's own outlines, so it works without internet. [window] picks the piece of the world, given the size
 * in pixels. [places] get a dot and, where there is room, a name.
 */
@Composable
fun RegionMap(
    book: BirdBook, description: String, window: (Float, Float) -> MapWindow, modifier: Modifier = Modifier, range: Area? = null,
    places: List<Place> = emptyList(), onTap: ((lon: Double, lat: Double) -> Unit)? = null, over: DrawScope.(MapWindow) -> Unit = {},
) {
    BoxWithConstraints(modifier.background(Ink.sea).clipToBounds().semantics { contentDescription = description }) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val wide = constraints.maxWidth.toFloat(); val high = constraints.maxHeight.toFloat()
        val win = remember(wide, high, window) { window(wide, high) }
        val land = remember(win) { book.land.map { win.path(it) } }
        val area = remember(win, range) { range?.let { win.path(it) } }
        val labels = remember(win, places) {
            val style = Type.body.copy(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, shadow = Shadow(Ink.sea, Offset.Zero, 8f))
            val gap = with(density) { 8.dp.toPx() }
            val taken = ArrayList<Rect>()
            places.sortedByDescending { it.major }.mapNotNull { p ->
                val dot = Offset(win.x(p.lon), win.y(p.lat))
                if (dot.x < gap || dot.y < gap || dot.x > wide - gap || dot.y > high - gap) return@mapNotNull null
                val text = measurer.measure(p.name, style)
                val w = text.size.width.toFloat(); val h = text.size.height.toFloat()
                val own = Rect(dot.x - gap, dot.y - gap, dot.x + gap, dot.y + gap)
                if (taken.any { it.overlaps(own) }) return@mapNotNull null
                val at = listOf(Offset(dot.x + gap, dot.y - h / 2), Offset(dot.x - gap - w, dot.y - h / 2)).firstOrNull { o ->
                    val box = Rect(o, Size(w, h)); o.x >= 4 && o.x + w <= wide - 4 && taken.none { it.overlaps(box) }
                } ?: return@mapNotNull null
                taken += own; taken += Rect(at, Size(w, h))
                Label(p, text, dot, at)
            }
        }
        val tap = if (onTap == null) Modifier else Modifier.pointerInput(win) { detectTapGestures { onTap(win.lon(it.x), win.lat(it.y)) } }
        Canvas(Modifier.matchParentSize().then(tap)) {
            for (p in land) drawPath(p, Ink.land)
            if (area != null) drawPath(area, Ink.range, alpha = 0.85f)
            for (p in land) drawPath(p, Ink.border, alpha = 0.7f, style = Stroke(1.dp.toPx()))
            for (l in labels) {
                drawCircle(Ink.sea, 5.dp.toPx(), l.dot); drawCircle(Ink.text, 3.5.dp.toPx(), l.dot)
                drawText(l.text, topLeft = l.at)
            }
            over(win)
        }
    }
}
