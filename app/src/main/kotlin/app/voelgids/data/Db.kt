package app.voelgids.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Times are local, as 2026-01-31T07:57:03: a sighting at sunrise stays at sunrise in another time zone. */
@Entity(tableName = "trip", indices = [Index("importKey", unique = true)])
data class TripRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val place: String,
    val startedAt: String,
    /** Null while the trip is still being recorded. */
    val endedAt: String?,
    val lengthM: Double = 0.0,
    /** Set only for a trip that came from another app. */
    val importKey: String? = null,
)

@Entity(
    tableName = "sighting",
    indices = [Index("importKey", unique = true), Index("tripId"), Index("birdId")],
    foreignKeys = [ForeignKey(TripRow::class, ["id"], ["tripId"], onDelete = ForeignKey.SET_NULL)],
)
data class SightingRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Null for a bird the guide doesn't have yet; [number] and [name] can still find it later. */
    val birdId: String?,
    val name: String,
    val number: Int? = null,
    val seenAt: String,
    val place: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val tripId: Long? = null,
    val importKey: String? = null,
)

@Entity(
    tableName = "route_point",
    indices = [Index("tripId")],
    foreignKeys = [ForeignKey(TripRow::class, ["id"], ["tripId"], onDelete = ForeignKey.CASCADE)],
)
data class RoutePointRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val lat: Double,
    val lon: Double,
    val timeMs: Long,
    val accuracyM: Float,
)

@Entity(tableName = "recent_search")
data class RecentRow(@PrimaryKey val birdId: String, val at: Long)

@Dao
interface BirdDao {
    @Query("SELECT * FROM sighting") fun sightings(): Flow<List<SightingRow>>
    @Query("SELECT * FROM sighting WHERE id = :id") suspend fun sighting(id: Long): SightingRow?
    @Insert suspend fun add(row: SightingRow): Long
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNew(rows: List<SightingRow>): List<Long>
    @Query("DELETE FROM sighting WHERE id = :id") suspend fun removeSighting(id: Long)
    @Query("UPDATE sighting SET place = :place, lat = :lat, lon = :lon WHERE id = :id") suspend fun setSpot(id: Long, place: String?, lat: Double, lon: Double)
    @Query("SELECT * FROM sighting WHERE birdId IS NULL") suspend fun unknownBirds(): List<SightingRow>
    @Query("UPDATE sighting SET birdId = :birdId WHERE id = :id") suspend fun setBird(id: Long, birdId: String)

    @Query("SELECT * FROM trip") fun trips(): Flow<List<TripRow>>
    @Query("SELECT * FROM trip WHERE endedAt IS NULL ORDER BY id DESC LIMIT 1") suspend fun activeTrip(): TripRow?
    @Query("SELECT * FROM trip WHERE id = :id") suspend fun trip(id: Long): TripRow?
    @Query("SELECT * FROM trip WHERE importKey = :key") suspend fun tripByKey(key: String): TripRow?
    @Insert suspend fun add(row: TripRow): Long
    @Query("UPDATE trip SET name = :name WHERE id = :id") suspend fun rename(id: Long, name: String)
    /** Says where a trip is, and names it after that place unless the person has named it already. */
    @Query("UPDATE trip SET place = :place, name = CASE WHEN name = :unnamed THEN :place ELSE name END WHERE id = :id AND place = ''")
    suspend fun setPlace(id: Long, place: String, unnamed: String)
    @Query("UPDATE trip SET endedAt = :at WHERE id = :id") suspend fun setEnd(id: Long, at: String?)
    @Query("UPDATE trip SET lengthM = lengthM + :metres WHERE id = :id") suspend fun addLength(id: Long, metres: Double)

    @Query("SELECT * FROM route_point WHERE tripId = :tripId ORDER BY id") fun route(tripId: Long): Flow<List<RoutePointRow>>
    @Query("SELECT * FROM route_point WHERE tripId = :tripId ORDER BY id DESC LIMIT 1") suspend fun lastPoint(tripId: Long): RoutePointRow?
    @Query("SELECT COUNT(*) FROM route_point WHERE tripId = :tripId") suspend fun routeSize(tripId: Long): Int
    @Query("DELETE FROM route_point WHERE tripId = :tripId") suspend fun clearRoute(tripId: Long)
    @Insert suspend fun add(row: RoutePointRow)

    @Query("SELECT birdId FROM recent_search ORDER BY at DESC LIMIT 6") fun recent(): Flow<List<String>>
    @Upsert suspend fun looked(row: RecentRow)
    @Query("DELETE FROM recent_search") suspend fun clearRecent()
}

@Database(entities = [TripRow::class, SightingRow::class, RoutePointRow::class, RecentRow::class], version = 1, exportSchema = true)
abstract class Db : RoomDatabase() {
    abstract fun dao(): BirdDao

    companion object {
        fun open(context: Context): Db = Room.databaseBuilder(context, Db::class.java, "voelgids.db").build()
    }
}
