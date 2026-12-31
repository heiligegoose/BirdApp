package app.voelgids.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IdentifyTest {
    private val skukuza = Answers(31.59, -24.99, 12)

    @Test fun `yellow and black, small, in a tree gives the weavers and their comparison page`() {
        val r = identify(book, skukuza.copy(size = 0, colours = listOf(BirdColour.YELLOW, BirdColour.BLACK), seenAt = SeenAt.TREE))
        assertTrue(r.exact)
        assertTrue(r.birds.names.containsAll(listOf("Bontrugwewer", "Kleingeelvink", "Swartkeelgeelvink")), r.birds.names.toString())
        assertEquals("wewers", sharedPlate(book, r.birds)?.id)
    }

    @Test fun `big, black and in the air gives birds of prey first`() {
        val r = identify(book, skukuza.copy(size = 5, colours = listOf(BirdColour.BLACK), seenAt = SeenAt.AIR))
        assertTrue(r.birds.take(3).all { it.group == "roofvoels" }, r.birds.names.toString())
    }

    @Test fun `skipping everything lists all birds of that place and month`() {
        val here = identify(book, skukuza).birds
        assertTrue(here.size in 30..61); assertTrue(bird("Brilpikkewyn") !in here)
        assertTrue(bird("Brilpikkewyn") in identify(book, Answers(18.42, -33.93, 6)).birds)
    }

    @Test fun `without a place every bird of that month counts`() =
        assertEquals(book.birds.count { 12 in it.months.present }, identify(book, Answers(null, null, 12)).birds.size)

    @Test fun `summer visitors are gone in winter`() {
        val swallow = bird("Europese Swael")
        assertTrue(swallow in identify(book, skukuza.copy(month = 1)).birds); assertFalse(swallow in identify(book, skukuza.copy(month = 7)).birds)
    }

    @Test fun `when nothing fits it says so, and nothing lives far out at sea`() {
        val r = identify(book, skukuza.copy(size = 0, colours = listOf(BirdColour.BLUE, BirdColour.ORANGE, BirdColour.GREY), seenAt = SeenAt.FEEDER))
        assertFalse(r.exact && r.birds.isEmpty()); assertTrue(identify(book, Answers(5.0, -38.0, 1)).birds.isEmpty())
    }
}
