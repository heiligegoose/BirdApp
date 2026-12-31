package app.voelgids.core

import java.time.LocalDateTime

/** One time a bird was seen. [birdId] is null for a bird that isn't in the book yet, and then [name] is all we have. */
data class Sighting(
    val id: Long,
    val birdId: String?,
    val name: String,
    val seenAt: LocalDateTime,
    val place: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val tripId: Long? = null,
) {
    /** The same for every sighting of one kind of bird. */
    val birdKey: String get() = birdId ?: "name:${fold(name)}"
}

data class LifeEntry(val first: Sighting, val times: Int)

/** Every kind of bird once, with its first sighting, newest first. */
fun lifeList(sightings: List<Sighting>): List<LifeEntry> =
    sightings.groupBy { it.birdKey }.values
        .map { all -> LifeEntry(all.minWith(compareBy({ it.seenAt }, { it.id })), all.size) }
        .sortedWith(compareByDescending<LifeEntry> { it.first.seenAt }.thenByDescending { it.first.id })

data class TripLine(val birdKey: String, val latest: Sighting, val times: Int, val isNew: Boolean)

/** A trip's birds, each once with its count, latest first. A bird is new when its first sighting ever was on this trip. */
fun tripLines(tripId: Long, all: List<Sighting>): List<TripLine> {
    val firsts = lifeList(all).associate { it.first.birdKey to it.first.tripId }
    return all.filter { it.tripId == tripId }.groupBy { it.birdKey }
        .map { (key, seen) -> TripLine(key, seen.maxWith(compareBy({ it.seenAt }, { it.id })), seen.size, firsts[key] == tripId) }
        .sortedWith(compareByDescending<TripLine> { it.latest.seenAt }.thenByDescending { it.latest.id })
}

data class RoutePoint(val lat: Double, val lon: Double, val timeMs: Long, val accuracyM: Float = 0f)

fun routeLengthM(points: List<RoutePoint>): Double =
    points.zipWithNext { a, b -> distanceM(a.lat, a.lon, b.lat, b.lon) }.sum()

/** Keeps GPS jitter out of the route, so standing still at a hide doesn't add kilometres. */
fun isStep(last: RoutePoint?, next: RoutePoint): Boolean {
    if (next.accuracyM > 50f) return false
    if (last == null) return true
    if (next.timeMs <= last.timeMs) return false
    return !isJump(last, next) && distanceM(last.lat, last.lon, next.lat, next.lon) >= maxOf(10.0, next.accuracyM * 0.75)
}

/** Faster than 250 km/h is no drive: one of the two positions must be wrong. */
fun isJump(last: RoutePoint, next: RoutePoint): Boolean =
    next.accuracyM <= 50f && next.timeMs > last.timeMs && distanceM(last.lat, last.lon, next.lat, next.lon) / ((next.timeMs - last.timeMs) / 1000.0) > 70
