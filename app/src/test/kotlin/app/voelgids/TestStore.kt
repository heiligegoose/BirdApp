package app.voelgids

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.voelgids.data.Db
import app.voelgids.data.Library
import app.voelgids.data.Locator
import app.voelgids.data.Spot
import app.voelgids.data.Store
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/** A phone that is always at the same spot, or that doesn't say where it is. */
class FakeLocator(context: Context, var spot: Spot?) : Locator(context) {
    override val isAllowed get() = spot != null
    override val canRecord get() = isAllowed
    override suspend fun current(waitMs: Long) = spot
}

// the closest town the app knows is George
val knysna = Spot(-34.04, 23.05)

fun testStore(spot: Spot? = knysna): Store {
    val context = ApplicationProvider.getApplicationContext<Context>()
    return Store(context, Room.inMemoryDatabaseBuilder(context, Db::class.java).build(), FakeLocator(context, spot))
}

/** The database reports changes a moment later, so this waits until they have come through. */
suspend fun Store.until(what: (Library) -> Boolean): Library = withTimeout(10_000) { library.filterNotNull().first(what) }

/** Small files in the shape of a real export, with made-up sightings. */
object MadeUpLists {
    private const val HEAD = "_id,list_id,bird_id,bird_name,place,created_date_time,sighting_date_time,gps_latitude,gps_longitude,rpt_mylist_list_id,rpt_mylist_row_id"
    const val LISTS = "_id,name,place,created_date_time,default_list\n1,My List,Home,01/01/2024 08:00:00,1\n4,Kusrit,Knysna,01/03/2024 06:00:00,0\n"
    const val LIFE = "$HEAD\n" +
        "90,1,33440,African Fish Eagle,Knysna,02/03/2024 07:10:00,02/03/2024 07:10:00,-34.04,23.05,4,12\n" +
        "91,1,99999,Emerald Cuckoo,Knysna,02/03/2024 08:00:00,02/03/2024 08:00:00,-34.10,23.30,4,14\n" +
        "92,1,99998,African Penguin,Simonstad,05/06/2023 10:00:00,05/06/2023 10:00:00,-34.19,18.45,0,0\n"
    const val TRIP = "$HEAD\n" +
        "12,4,33440,African Fish Eagle,Knysna,02/03/2024 07:10:00,02/03/2024 07:10:00,-34.04,23.05,0,0\n" +
        "13,4,33440,African Fish Eagle,Knysna,03/03/2024 09:20:00,03/03/2024 09:20:00,-34.06,23.15,0,0\n" +
        "14,4,99999,Emerald Cuckoo,Knysna,02/03/2024 08:00:00,02/03/2024 08:00:00,-34.10,23.30,0,0\n"
}
