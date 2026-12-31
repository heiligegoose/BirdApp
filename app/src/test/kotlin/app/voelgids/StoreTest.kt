package app.voelgids

import androidx.test.core.app.ApplicationProvider
import app.voelgids.core.NotAnExport
import app.voelgids.core.RoutePoint
import app.voelgids.data.Imported
import app.voelgids.data.Store
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class StoreTest {
    private suspend fun Store.bird(id: String) = until { true }.book.bird(id)!!

    @Test fun `a bird seen now gets the phone's place`() = runBlocking {
        val store = testStore()
        store.addSighting(store.bird("african-penguin"))
        val s = store.until { it.sightings.singleOrNull()?.place != null }.sightings.single()
        assertEquals("George", s.place); assertEquals(knysna.lat, s.lat); assertNull(s.tripId)
    }

    @Test fun `without a position the bird is still written down`() = runBlocking {
        val store = testStore(spot = null)
        store.addSighting(store.bird("african-penguin"))
        val l = store.until { it.sightings.isNotEmpty() }
        assertTrue(l.hasSeen("african-penguin")); assertNull(l.sightings.single().place)
    }

    @Test fun `removing a sighting can be undone`() = runBlocking {
        val store = testStore()
        val id = store.addSighting(store.bird("african-penguin"), LocalDateTime.of(2025, 5, 1, 9, 0), knysna)
        val before = store.until { it.sightings.isNotEmpty() }.sightings
        val undo = store.removeSighting(id)
        assertFalse(store.until { it.sightings.isEmpty() }.hasSeen("african-penguin"))
        undo()
        assertEquals(before, store.until { it.sightings.isNotEmpty() }.sightings)
    }

    @Test fun `a trip from start to stop`() = runBlocking {
        val store = testStore()
        val id = store.beginTrip()
        assertEquals(id, store.beginTrip(), "a second tap must not start a second trip")
        assertEquals("George", store.until { it.activeTrip?.place == "George" }.activeTrip!!.name)
        store.addSighting(store.bird("african-fish-eagle"))
        assertEquals(id, store.until { it.sightings.isNotEmpty() }.sightings.single().tripId)

        store.addRoutePoint(id, RoutePoint(-34.0400, 23.0500, 1_000, 5f))
        store.addRoutePoint(id, RoutePoint(-34.0400, 23.05001, 6_000, 5f)) // a metre: only jitter
        store.addRoutePoint(id, RoutePoint(-34.0500, 23.0500, 66_000, 5f))
        val trip = store.until { (it.activeTrip?.lengthM ?: 0.0) > 0 }.activeTrip!!
        assertEquals(1112.0, trip.lengthM, 5.0); assertEquals(2, store.route(id).first().size)

        store.endTrip(id)
        assertNotNull(store.until { it.activeTrip == null }.trip(id)?.ended)
        store.addSighting(store.bird("african-penguin"))
        assertNull(store.until { it.sightings.size == 2 }.sightings.last().tripId, "the trip is over")
    }

    @Test fun `a wrong first position doesn't spoil the route`() = runBlocking {
        val store = testStore(spot = null)
        val id = store.beginTrip()
        store.addRoutePoint(id, RoutePoint(39.2, -123.1, 1_000, 5f)) // another continent
        store.addRoutePoint(id, RoutePoint(-34.0400, 23.0500, 6_000, 5f))
        store.addRoutePoint(id, RoutePoint(-34.0500, 23.0500, 66_000, 5f))
        store.addRoutePoint(id, RoutePoint(-20.0000, 23.0500, 71_000, 5f)) // once there is a route, a jump is left out
        assertEquals(listOf(-34.04, -34.05), store.route(id).first().map { it.lat })
        assertEquals(1112.0, store.until { (it.activeTrip?.lengthM ?: 0.0) > 0 }.activeTrip!!.lengthM, 5.0)
    }

    @Test fun `a name the person gave stays`() = runBlocking {
        val store = testStore(spot = null)
        val id = store.beginTrip()
        store.renameTrip(id, "  Naweek by die see ")
        store.addRoutePoint(id, RoutePoint(knysna.lat, knysna.lon, 1_000, 5f))
        val trip = store.until { it.activeTrip?.place == "George" }.activeTrip!!
        assertEquals("Naweek by die see", trip.name)
    }

    @Test fun `importing twice adds nothing twice`() = runBlocking {
        val store = testStore()
        val files = listOf(MadeUpLists.LISTS, MadeUpLists.LIFE, MadeUpLists.TRIP)
        assertEquals(Imported(birds = 3, sightings = 4, trips = 1, already = 0, unreadable = 0), store.import(files))
        assertEquals(Imported(birds = 3, sightings = 0, trips = 0, already = 4, unreadable = 0), store.import(files))
        val l = store.until { it.sightings.size == 4 && it.trips.isNotEmpty() }
        assertEquals(3, l.life.size)
        val trip = l.trips.single(); assertEquals("Kusrit", trip.name); assertFalse(trip.isActive)
    }

    @Test fun `a trip gets its name when that file comes later`() = runBlocking {
        val store = testStore()
        store.import(listOf(MadeUpLists.TRIP))
        assertEquals("Knysna", store.until { it.trips.isNotEmpty() }.trips.single().name)
        store.import(listOf(MadeUpLists.LISTS))
        assertEquals("Kusrit", store.until { it.trips.single().name != "Knysna" }.trips.single().name)
    }

    @Test fun `one wrong file and nothing is added`() = runBlocking {
        val store = testStore()
        assertFailsWith<NotAnExport> { store.import(listOf(MadeUpLists.LIFE, "a,b\n1,2\n")) }
        assertTrue(store.until { true }.sightings.isEmpty())
    }

    @Test fun `the import says what it did`() {
        val r = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        assertEquals("1 waarneming en 1 reis bygevoeg.", app.voelgids.ui.words(r, Imported(1, 1, 1, 0, 0)))
        assertEquals("291 waarnemings en 9 reise bygevoeg. 1 waarneming was reeds hier. 2 rye kon nie gelees word nie.", app.voelgids.ui.words(r, Imported(291, 291, 9, 1, 2)))
    }
}
