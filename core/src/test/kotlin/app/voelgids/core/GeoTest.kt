package app.voelgids.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeoTest {
    private val square = Area(listOf(doubleArrayOf(20.0, -30.0, 24.0, -30.0, 24.0, -26.0, 20.0, -26.0), doubleArrayOf(21.0, -29.0, 22.0, -29.0, 22.0, -28.0, 21.0, -28.0)))

    @Test fun `a hole is not part of the area`() {
        assertTrue(square.contains(23.0, -27.0)); assertFalse(square.contains(21.5, -28.5)); assertFalse(square.contains(25.0, -27.0))
    }

    @Test fun `close to the edge still counts, far away doesn't`() {
        assertTrue(square.reaches(24.2, -28.0)); assertFalse(square.reaches(24.4, -28.0)); assertFalse(square.reaches(40.0, -28.0))
        assertFalse(Area(emptyList()).reaches(24.0, -28.0))
    }

    @Test fun `distance from Johannesburg to Cape Town`() = assertTrue(abs(distanceM(-26.2, 28.05, -33.93, 18.42) - 1_265_000) < 10_000)

    @Test fun `the map goes there and back`() {
        val w = MapWindow.region(412f, 276f)
        assertEquals(28.05, w.lon(w.x(28.05)), 0.01); assertEquals(-26.2, w.lat(w.y(-26.2)), 0.01)
        assertTrue(w.south < -34.9, "the south coast must be on the map, not ${w.south}")
    }

    @Test fun `a trip fits in its window`() {
        val spots = listOf(-24.99 to 31.59, -24.95 to 31.80)
        val w = MapWindow.around(spots, 412f, 230f)
        for ((lat, lon) in spots) { assertTrue(w.x(lon) in 20f..392f); assertTrue(w.y(lat) in 10f..220f) }
        val one = MapWindow.around(listOf(-24.99 to 31.59), 412f, 230f)
        assertEquals(206f, one.x(31.59), 1f); assertEquals(115f, one.y(-24.99), 1f)
    }
}
