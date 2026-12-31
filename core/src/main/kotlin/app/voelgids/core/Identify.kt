package app.voelgids.core

import kotlin.math.abs

/** What the person saw. Anything still null or empty was skipped. [size] is a step from 0 (sparrow) to 5 (bigger than a hadeda). */
data class Answers(
    val lon: Double?,
    val lat: Double?,
    val month: Int,
    val size: Int? = null,
    val colours: List<BirdColour> = emptyList(),
    val seenAt: SeenAt? = null,
)

/** With [exact] false nothing really fits, and the birds are only the closest ones. */
data class Possible(val birds: List<Bird>, val exact: Boolean)

fun identify(book: BirdBook, a: Answers): Possible {
    val here = book.birds.filter { a.month in it.months.present && (a.lon == null || a.lat == null || book.area(it.id).reaches(a.lon, a.lat)) }
    val most = (if (a.size == null) 0 else 3) + a.colours.size * 2 + (if (a.seenAt == null) 0 else 2)
    if (most == 0) return Possible(here, true)

    class Score(val bird: Bird, val points: Double, val colours: Int)
    val scores = here.map { b ->
        val f = b.identify
        val off = a.size?.let { abs(f.sizeStep - it) }
        val colours = a.colours.count { it in f.colours }
        val points = (when (off) { 0 -> 3.0; 1 -> 1.5; else -> 0.0 }) + colours * 2 + (if (a.seenAt != null && a.seenAt in f.seenAt) 2 else 0)
        Score(b, points, colours)
    }.sortedByDescending { it.points } // equal points keep the order of the names
    val good = scores.filter { it.points >= most * 0.7 && it.colours * 2 >= a.colours.size }
    return if (good.isNotEmpty()) Possible(good.take(8).map { it.bird }, true) else Possible(scores.take(3).map { it.bird }, false)
}

/** The comparison page most of these birds are on, if at least two of them share one. */
fun sharedPlate(book: BirdBook, birds: List<Bird>): Plate? =
    book.plates.map { p -> p to birds.count { it.id in p.birdIds } }.filter { it.second > 1 }.maxByOrNull { it.second }?.first
