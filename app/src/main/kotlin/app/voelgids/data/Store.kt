package app.voelgids.data

import android.content.Context
import androidx.room.withTransaction
import app.voelgids.R
import app.voelgids.core.Bird
import app.voelgids.core.BirdBook
import app.voelgids.core.LifeEntry
import app.voelgids.core.RoutePoint
import app.voelgids.core.Sighting
import app.voelgids.core.distanceM
import app.voelgids.core.isJump
import app.voelgids.core.isStep
import app.voelgids.core.lifeList
import app.voelgids.core.planImport
import app.voelgids.core.readExport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class Trip(
    val id: Long,
    val name: String,
    val place: String,
    val started: LocalDateTime,
    val ended: LocalDateTime?,
    val lengthM: Double,
    val imported: Boolean,
) {
    val isActive get() = ended == null
}

/** Everything the screens show: the guide itself, and what the person has seen. */
data class Library(val book: BirdBook, val sightings: List<Sighting>, val trips: List<Trip>, val recent: List<String>) {
    val life: List<LifeEntry> = lifeList(sightings)
    private val seen = life.map { it.first.birdKey }.toSet()
    val activeTrip: Trip? = trips.find { it.isActive }
    fun hasSeen(birdId: String) = birdId in seen
    fun trip(id: Long?) = trips.find { it.id == id }
}

data class Imported(val birds: Int, val sightings: Int, val trips: Int, val already: Int, val unreadable: Int)

/** The app's data. The guide comes from the app's own files, the person's sightings and trips from the database. */
class Store(
    context: Context,
    private val db: Db = Db.open(context),
    val locator: Locator = Locator(context),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val dao = db.dao()
    private val assets = context.assets
    private val routeLock = Mutex()
    private val unnamedTrip = context.getString(R.string.trip_default_name)

    private val book: StateFlow<BirdBook?> = flow {
        val book = BirdBook.load { name -> assets.open(name).bufferedReader().use { it.readText() } }
        // birds that were imported before the guide knew them
        for (row in dao.unknownBirds()) book.match(row.number, row.name)?.let { dao.setBird(row.id, it.id) }
        emit(book)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Null until everything has loaded. */
    val library: StateFlow<Library?> =
        combine(book.filterNotNull(), dao.sightings(), dao.trips(), dao.recent()) { book, sightings, trips, recent ->
            Library(book, sightings.map { it.toSighting() }, trips.map { it.toTrip() }, recent)
        }.stateIn(scope, SharingStarted.Eagerly, null)

    private suspend fun guide() = book.filterNotNull().first()

    /**
     * Writes down a bird. Without [at] it is seen here and now, on the running trip if there is one. The phone can take a few
     * seconds to find out where it is, so the place is filled in afterwards.
     */
    suspend fun addSighting(bird: Bird, at: LocalDateTime? = null, spot: Spot? = null): Long {
        val id = dao.add(
            SightingRow(
                birdId = bird.id, name = bird.names.en, seenAt = (at ?: now()).toString(), place = spot?.let { placeName(it) },
                lat = spot?.lat, lon = spot?.lon, tripId = if (at == null) dao.activeTrip()?.id else null,
            ),
        )
        if (at == null && spot == null) scope.launch { locator.current()?.let { dao.setSpot(id, placeName(it), it.lat, it.lon) } }
        return id
    }

    /** Removes a sighting, and gives back a way to undo that. */
    suspend fun removeSighting(id: Long): suspend () -> Unit {
        val row = dao.sighting(id) ?: return {}
        dao.removeSighting(id)
        return { dao.add(row) }
    }

    /** Starts a trip, or gives back the one that is already running. */
    suspend fun beginTrip(): Long {
        dao.activeTrip()?.let { return it.id }
        val id = dao.add(TripRow(name = unnamedTrip, place = "", startedAt = now().toString(), endedAt = null))
        scope.launch { locator.current()?.let { nameTrip(id, it) } }
        return id
    }

    private suspend fun nameTrip(id: Long, spot: Spot) { placeName(spot)?.let { dao.setPlace(id, it, unnamedTrip) } }

    suspend fun endTrip(id: Long) = dao.setEnd(id, now().toString())
    suspend fun continueTrip(id: Long) = dao.setEnd(id, null)
    suspend fun renameTrip(id: Long, name: String) = dao.rename(id, name.trim())
    suspend fun activeTripId(): Long? = dao.activeTrip()?.id

    fun route(tripId: Long): Flow<List<RoutePoint>> = dao.route(tripId).map { rows -> rows.map { it.toPoint() } }

    /** Adds a GPS reading to the route, unless it is only jitter. A phone's first reading can be far off; the next one then replaces it. */
    suspend fun addRoutePoint(tripId: Long, point: RoutePoint) = routeLock.withLock {
        var last = dao.lastPoint(tripId)?.toPoint()
        val firstWasWrong = last != null && isJump(last, point) && dao.routeSize(tripId) == 1
        if (firstWasWrong) last = null
        if (!isStep(last, point)) return@withLock
        db.withTransaction {
            if (firstWasWrong) dao.clearRoute(tripId)
            dao.add(RoutePointRow(tripId = tripId, lat = point.lat, lon = point.lon, timeMs = point.timeMs, accuracyM = point.accuracyM))
            if (last != null) dao.addLength(tripId, distanceM(last.lat, last.lon, point.lat, point.lon))
        }
        if (last == null) nameTrip(tripId, Spot(point.lat, point.lon))
    }

    suspend fun looked(birdId: String) = dao.looked(RecentRow(birdId, System.currentTimeMillis()))
    suspend fun clearRecent() = dao.clearRecent()

    /** Reads lists exported from another app. Doing it again with the same files adds nothing twice. */
    suspend fun import(files: List<String>): Imported {
        val plan = planImport(files.map(::readExport), guide())
        return db.withTransaction {
            var newTrips = 0
            val tripIds = plan.trips.associate { t ->
                val old = dao.tripByKey(t.key)
                val started = t.started ?: plan.sightings.filter { it.tripKey == t.key }.minOfOrNull { it.seenAt } ?: now()
                t.key to if (old == null) {
                    newTrips++
                    val ended = plan.sightings.filter { it.tripKey == t.key }.maxOfOrNull { it.seenAt } ?: started
                    dao.add(TripRow(name = t.name ?: t.place, place = t.place, startedAt = started.toString(), endedAt = maxOf(started, ended).toString(), importKey = t.key))
                } else {
                    // it was called after its place until now, when the file with the names came along
                    t.name?.let { if (old.name == old.place) dao.rename(old.id, it) }
                    old.id
                }
            }
            val rows = plan.sightings.map { s ->
                SightingRow(
                    birdId = s.birdId, name = s.name, number = s.number, seenAt = s.seenAt.toString(), place = s.place.ifEmpty { null },
                    lat = s.lat, lon = s.lon, tripId = s.tripKey?.let(tripIds::get), importKey = s.key,
                )
            }
            val added = dao.addNew(rows).count { it != -1L }
            Imported(plan.sightings.distinctBy { it.birdId ?: it.name }.size, added, newTrips, rows.size - added, plan.unreadable)
        }
    }

    /** The closest place we know, if it is close enough to mean anything. */
    private suspend fun placeName(spot: Spot): String? =
        guide().nearestPlace(spot.lon, spot.lat)?.takeIf { distanceM(spot.lat, spot.lon, it.lat, it.lon) < 60_000 }?.name

    private fun now() = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
}

private fun SightingRow.toSighting() = Sighting(id, birdId, name, LocalDateTime.parse(seenAt), place, lat, lon, tripId)
private fun TripRow.toTrip() = Trip(id, name, place, LocalDateTime.parse(startedAt), endedAt?.let(LocalDateTime::parse), lengthM, importKey != null)
private fun RoutePointRow.toPoint() = RoutePoint(lat, lon, timeMs, accuracyM)
