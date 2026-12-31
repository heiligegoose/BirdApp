package app.voelgids.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun dot(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"

/** Line drawings on a 24 by 24 grid. Icon() gives them their colour. */
private fun icon(name: String, width: Float, lines: String = "", filled: String = ""): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        if (lines.isNotEmpty()) addPath(addPathNodes(lines), stroke = SolidColor(Color.White), strokeLineWidth = width, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        if (filled.isNotEmpty()) addPath(addPathNodes(filled), fill = SolidColor(Color.White))
    }.build()

object Icons {
    val home = icon("home", 2f, "M4 11L12 4l8 7v9h-5.5v-5h-5v5H4Z")
    val groups = icon("groups", 2f, "M12 6C10 4.5 7 4 3.5 4.5V19C7 18.5 10 19 12 20.5C14 19 17 18.5 20.5 19V4.5C17 4 14 4.5 12 6ZM12 6v14")
    val identify = icon("identify", 2f, "M3.5 8V5.5a2 2 0 0 1 2 -2H8M16 3.5h2.5a2 2 0 0 1 2 2V8M20.5 16v2.5a2 2 0 0 1 -2 2H16M8 20.5H5.5a2 2 0 0 1 -2 -2V16M7 14.5c3.5 2 8.5 .5 9 -3.8l1.8 -1l-2.2 -.9c-1 -2 -4 -1.6 -4.3 .7C10.7 12 9 13.5 7 14.5Z")
    val trips = icon("trips", 2f, dot(6f, 18f, 2.5f) + dot(18f, 6f, 2.5f) + "M8.5 18H16a3 3 0 0 0 0 -6H8a3 3 0 0 1 0 -6h7.5")
    val life = icon("life", 2f, "M3.5 6l1.7 1.7L8.5 4.5M3.5 13l1.7 1.7l3.3 -3.2M12 6.5h8.5M12 13.5h8.5M12 20h8.5M4.5 20h2")
    val back = icon("back", 2.4f, "M15 5l-7 7l7 7")
    val forward = icon("forward", 2.4f, "M9 5l7 7l-7 7")
    val search = icon("search", 2.2f, dot(11f, 11f, 6.5f) + "M16 16l4.5 4.5")
    val settings = icon("settings", 2f, "M4 7h9M19 7h1M4 17h1M11 17h9" + dot(16f, 7f, 2.5f) + dot(8f, 17f, 2.5f))
    val plus = icon("plus", 2.6f, "M12 5v14M5 12h14")
    val check = icon("check", 2.6f, "M5 12.5l4.5 4.5L19 7.5")
    val close = icon("close", 2.4f, "M6 6l12 12M18 6L6 18")
    val sort = icon("sort", 2.2f, "M8 5v14M4.5 15.5L8 19l3.5 -3.5M16 19V5M12.5 8.5L16 5l3.5 3.5")
    val list = icon("list", 2.2f, "M9 6.5h11M9 12h11M9 17.5h11M4.5 6.5h.01M4.5 12h.01M4.5 17.5h.01")
    val pencil = icon("pencil", 2f, "M4 20l1 -4.5L16.5 4l3.5 3.5L8.5 19ZM14 6.5l3.5 3.5")
    val record = icon("record", 2.2f, dot(12f, 12f, 9f), dot(12f, 12f, 4f))
    val play = icon("play", 2f, "M8.5 5.5v13l10.5 -6.5Z", "M8.5 5.5v13l10.5 -6.5Z")
    val stop = icon("stop", 2f, filled = "M7.5 6h9a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1 -1.5 1.5h-9a1.5 1.5 0 0 1 -1.5 -1.5v-9a1.5 1.5 0 0 1 1.5 -1.5Z")
    val import = icon("import", 2.2f, "M12 4v11M7.5 11L12 15.5l4.5 -4.5M5 19.5h14")
}
