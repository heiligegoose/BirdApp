package app.voelgids.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BirdBookTest {
    @Test fun `every bird has a group, a family, a map and months`() {
        assertTrue(book.birds.size >= 62)
        for (b in book.birds) {
            assertNotNull(book.family(b.group, b.family), b.id)
            assertTrue(book.area(b.id).rings.isNotEmpty(), "${b.id} has no map")
            assertTrue(b.months.present.isNotEmpty() && b.months.present.all { it in 1..12 }, b.id)
            assertTrue(b.months.breeding.all { it in b.months.present }, "${b.id} breeds when it isn't here")
        }
    }

    @Test fun `every group has birds and every picture exists`() {
        for (g in book.groups) assertTrue(book.birds.any { it.group == g.id }, g.id)
        val used = book.birds.mapNotNull { it.media.picture } + book.groups.mapNotNull { it.picture } +
            book.groups.flatMap { g -> g.families.mapNotNull { it.picture } } + book.plates.flatMap { p -> p.pages.flatten().flatMap { it.pictures.map { x -> x.file } } }
        for (f in used.filterNot { it.startsWith("http") }) assertTrue(File(System.getProperty("voelgids.data"), "pictures/$f").exists(), f)
    }

    @Test fun `comparison pages only name birds we have`() {
        for (p in book.plates) { assertNotNull(book.family(p.group, p.family), p.id); for (id in p.birdIds) assertNotNull(book.bird(id), id) }
    }

    @Test fun `a bird from another app is found by number, or by name whatever its spelling`() {
        assertEquals("Visarend", book.match(33440, "something else")?.names?.af)
        assertEquals("Baardaasvoël", book.match(null, "bearded vulture")?.names?.af)
        assertEquals("Geelbekeend", book.match(-1, "YELLOW-BILLED DUCK")?.names?.af)
        assertNull(book.match(null, "Emperor Penguin"))
    }
}
