package app.voelgids.core

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** A file exported from the person's other bird app: either their lists, or the birds on one list. */
sealed interface ExportFile {
    data class Lists(val lists: List<ExportList>) : ExportFile
    data class Birds(val rows: List<ExportRow>, val unreadable: Int) : ExportFile
}

data class ExportList(val id: String, val name: String, val place: String, val created: LocalDateTime?, val isLifeList: Boolean)

data class ExportRow(
    val rowId: String,
    val listId: String,
    val birdNumber: Int?,
    val name: String,
    val place: String,
    val seenAt: LocalDateTime,
    val lat: Double?,
    val lon: Double?,
    /** For a bird on the life list: the trip list, and the row on it, that it came from. */
    val fromList: String?,
    val fromRow: String?,
)

class NotAnExport : Exception("This isn't one of the lists the app can read")

private val DATE = DateTimeFormatter.ofPattern("d/M/yyyy H:mm:ss")
private const val LIFE_LIST = "1"

private fun date(text: String?): LocalDateTime? = try {
    text?.trim()?.takeIf { it.isNotEmpty() }?.let { LocalDateTime.parse(it, DATE) }
} catch (_: DateTimeParseException) { null }

fun readExport(text: String): ExportFile {
    val lines = readCsv(text)
    val head = lines.firstOrNull()?.map { it.trim() } ?: throw NotAnExport()
    val rows = lines.drop(1).filter { r -> r.any { it.isNotBlank() } }.map { r -> head.zip(r).toMap() }
    fun Map<String, String>.id(key: String) = this[key]?.trim()?.takeIf { it.isNotEmpty() && it != "0" }
    return when {
        listOf("_id", "list_id", "bird_name", "sighting_date_time").all { it in head } -> {
            val read = rows.mapNotNull { r ->
                val at = date(r["sighting_date_time"]) ?: date(r["created_date_time"]) ?: return@mapNotNull null
                val name = r["bird_name"]?.trim().orEmpty().ifEmpty { return@mapNotNull null }
                val lat = r["gps_latitude"]?.toDoubleOrNull(); val lon = r["gps_longitude"]?.toDoubleOrNull()
                // 0, 0 means the phone had no position
                val spot = lat != null && lon != null && !(lat == 0.0 && lon == 0.0) && lat in -90.0..90.0 && lon in -180.0..180.0
                ExportRow(
                    rowId = r.getValue("_id").trim(), listId = r["list_id"]?.trim().orEmpty(),
                    birdNumber = r["bird_id"]?.trim()?.toIntOrNull(), name = name, place = r["place"]?.trim().orEmpty(), seenAt = at,
                    lat = lat.takeIf { spot }, lon = lon.takeIf { spot },
                    fromList = r.id("rpt_mylist_list_id"), fromRow = r.id("rpt_mylist_row_id"),
                )
            }
            ExportFile.Birds(read, rows.size - read.size)
        }
        listOf("_id", "name", "default_list").all { it in head } -> ExportFile.Lists(
            rows.map { r -> ExportList(r.getValue("_id").trim(), r["name"]?.trim().orEmpty(), r["place"]?.trim().orEmpty(), date(r["created_date_time"]), r["default_list"]?.trim() == "1") },
        )
        else -> throw NotAnExport()
    }
}

/** What an import will add. The keys stay the same every time, so importing a file twice adds nothing twice. */
data class ImportPlan(val trips: List<Trip>, val sightings: List<Seen>, val unreadable: Int) {
    data class Trip(val key: String, val name: String?, val place: String, val started: LocalDateTime?)
    data class Seen(
        val key: String, val tripKey: String?, val birdId: String?, val name: String, val number: Int?,
        val place: String, val seenAt: LocalDateTime, val lat: Double?, val lon: Double?,
    )
}

fun planImport(files: List<ExportFile>, book: BirdBook): ImportPlan {
    val lists = files.filterIsInstance<ExportFile.Lists>().flatMap { it.lists }
    val rows = files.filterIsInstance<ExportFile.Birds>().flatMap { it.rows }
    val lifeLists = lists.filter { it.isLifeList }.map { it.id }.toSet().ifEmpty { setOf(LIFE_LIST) }
    fun tripKey(list: String) = "list:$list"

    val seen = LinkedHashMap<String, ImportPlan.Seen>()
    // trip files first: a life list row points at the same sighting, and the trip's own row knows more
    for (r in rows.sortedBy { it.listId in lifeLists }) {
        val onLifeList = r.listId in lifeLists
        val trip = if (onLifeList) r.fromList?.takeIf { it !in lifeLists } else r.listId
        val key = if (onLifeList && trip != null && r.fromRow != null) "row:$trip:${r.fromRow}" else "row:${r.listId}:${r.rowId}"
        val bird = book.match(r.birdNumber, r.name)
        seen.getOrPut(key) {
            ImportPlan.Seen(key, trip?.let(::tripKey), bird?.id, r.name, r.birdNumber, r.place, r.seenAt, r.lat, r.lon)
        }
    }
    val named = lists.filter { it.id !in lifeLists }
    val trips = named.map { ImportPlan.Trip(tripKey(it.id), it.name.ifEmpty { it.place }, it.place, it.created) }
    // a trip whose name we haven't been given yet is called after where it was
    val unnamed = seen.values.filter { it.tripKey != null && trips.none { t -> t.key == it.tripKey } }.groupBy { it.tripKey!! }.map { (key, birds) ->
        val place = birds.groupingBy { it.place }.eachCount().maxBy { it.value }.key
        ImportPlan.Trip(key, null, place, birds.minOf { it.seenAt })
    }
    return ImportPlan(trips + unnamed, seen.values.toList(), files.filterIsInstance<ExportFile.Birds>().sumOf { it.unreadable })
}

/** Reads CSV with quotes, commas and line breaks inside quotes, and either kind of line ending. */
fun readCsv(text: String): List<List<String>> {
    val rows = ArrayList<List<String>>(); var row = ArrayList<String>(); val cell = StringBuilder()
    var quoted = false; var i = 0; val s = text.removePrefix("\uFEFF")
    fun endCell() { row.add(cell.toString()); cell.clear() }
    fun endRow() { endCell(); if (row.size > 1 || row[0].isNotEmpty()) rows.add(row); row = ArrayList() }
    while (i < s.length) {
        val c = s[i]
        when {
            quoted && c == '"' && s.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
            c == '"' -> quoted = !quoted
            quoted -> cell.append(c)
            c == ',' -> endCell()
            c == '\n' -> endRow()
            c == '\r' -> if (s.getOrNull(i + 1) != '\n') endRow()
            else -> cell.append(c)
        }
        i++
    }
    if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
}
