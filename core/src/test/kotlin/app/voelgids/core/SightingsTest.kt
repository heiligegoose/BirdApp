package app.voelgids.core

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SightingsTest {
    private fun seen(id: Long, bird: String?, day: Int, trip: Long? = null, name: String = bird ?: "Emerald Cuckoo") =
        Sighting(id, bird, name, LocalDateTime.of(2026, 1, day, 8, 0), tripId = trip)

    @Test fun `a bird counts once, from its first sighting, newest first`() {
        val list = lifeList(listOf(seen(1, "a", 5), seen(2, "b", 3), seen(3, "a", 1), seen(4, null, 9), seen(5, null, 2, name = "emerald  CUCKOO")))
        assertEquals(listOf(2L, 5L, 3L), list.map { it.first.id }); assertEquals(listOf(1, 2, 2), list.map { it.times })
    }

    @Test fun `a trip has one line for each bird, and only a first sighting is new`() {
        val all = listOf(seen(1, "a", 1), seen(2, "a", 5, 7), seen(3, "b", 5, 7), seen(4, "b", 6, 7), seen(5, "c", 6, 8))
        val lines = tripLines(7, all)
        assertEquals(listOf("b" to 2, "a" to 1), lines.map { it.birdKey to it.times }); assertEquals(listOf(true, false), lines.map { it.isNew })
    }

    @Test fun `standing still, bad readings and jumps don't add distance`() {
        val a = RoutePoint(-24.99, 31.59, 0, 5f)
        assertTrue(isStep(null, a))
        assertFalse(isStep(a, RoutePoint(-24.99003, 31.59, 5000, 5f)), "3 m of jitter")
        assertFalse(isStep(a, RoutePoint(-24.995, 31.59, 60_000, 80f)), "inaccurate")
        assertFalse(isStep(a, RoutePoint(-24.90, 31.59, 5000, 5f)), "10 km in five seconds")
        assertTrue(isJump(a, RoutePoint(-24.90, 31.59, 5000, 5f))); assertFalse(isJump(a, RoutePoint(-24.9905, 31.59, 10_000, 5f)))
        assertFalse(isJump(a, RoutePoint(-24.90, 31.59, 5000, 80f)), "an inaccurate position proves nothing")
        assertTrue(isStep(a, RoutePoint(-24.9905, 31.59, 10_000, 5f)))
        assertTrue(kotlin.math.abs(routeLengthM(listOf(a, RoutePoint(-25.0, 31.59, 1), RoutePoint(-24.99, 31.59, 2))) - 2224) < 5)
    }
}
