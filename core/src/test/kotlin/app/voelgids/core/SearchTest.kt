package app.voelgids.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchTest {
    @Test fun `accents, hyphens and capitals don't matter`() {
        assertEquals(listOf("Breëkoparend"), search(book.birds, "BREEKOP").found.names)
        assertEquals(listOf("Swartaasvoël"), search(book.birds, "lappet faced").found.names)
    }

    @Test fun `names that start with the search come first`() {
        assertEquals(listOf("Geelbekeend", "Geelbekwou", "Geelvleknikator"), search(book.birds, "geel").found.names.take(3))
    }

    @Test fun `a spelling mistake gets a suggestion`() {
        val r = search(book.birds, "visarent")
        assertTrue(r.found.isEmpty()); assertEquals("Visarend", r.maybe.names.first())
        assertTrue(search(book.birds, "xyzqwv").maybe.isEmpty())
    }

    @Test fun `the matching part is marked, accents and all`() {
        assertEquals(listOf(0..3), matches("Breëkoparend", listOf("bree")))
        assertEquals(listOf(6..12), matches("Swart-aasvoël", listOf("aasvoel")))
    }

    @Test fun `an empty search finds nothing`() = assertTrue(search(book.birds, "  ").isEmptyQuery)
}
