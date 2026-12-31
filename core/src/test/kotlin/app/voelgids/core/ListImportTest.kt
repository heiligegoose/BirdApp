package app.voelgids.core

import java.io.File
import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListImportTest {
    private val head = "_id,list_id,bird_id,bird_name,place,created_date_time,sighting_date_time,gps_latitude,gps_longitude,altitude,pentad,sighting_type,class,num_birds,notes,rpt_mylist,rpt_mylist_list_id,rpt_mylist_row_id,is_report_to_mylist"
    private val life = "\uFEFF$head\r\n" +
        "90,1,33440,African Fish Eagle,Dam,02/03/2024 07:00:00,02/03/2024 07:00:00,-25.1,31.2,0.0,,,,1,,0,4,12,0\r\n" +
        "91,1,99999,Emerald Cuckoo,\"Forest, north\",03/03/2024 07:00:00,03/03/2024 07:00:00,0.0,0.0,0.0,,,,1,\"said \"\"hello\"\"\",0,0,0,0\r\n" +
        "92,1,1,Broken row,Dam,,never,0.0,0.0,0.0,,,,1,,0,0,0,0\r\n"
    private val trip = "$head\n12,4,33440,African Fish Eagle,Dam,02/03/2024 07:00:00,02/03/2024 07:00:00,-25.1,31.2,300.0,,,,1,,0,0,0,1\n13,4,33440,African Fish Eagle,Dam,02/03/2024 09:00:00,02/03/2024 09:00:00,-25.2,31.2,300.0,,,,1,,0,0,0,0\n"
    private val lists = "_id,name,place,created_date_time,default_list,use_list_date,report_to_my_list,species_count,multiple_records,updated_date_time,gps_option,gps_type\n1,My List,Home,01/01/2024 08:00:00,1,0,0,1,0,1,0,live\n4,Dam weekend,Dam,01/03/2024 18:00:00,0,0,0,1,0,1,0,live\n"

    @Test fun `the same sighting in two files is added once`() {
        val p = planImport(listOf(readExport(life), readExport(trip), readExport(lists)), book)
        assertEquals(listOf("row:4:12", "row:4:13", "row:1:91"), p.sightings.map { it.key })
        assertEquals("african-fish-eagle", p.sightings[0].birdId); assertEquals("list:4", p.sightings[0].tripKey)
        assertEquals(listOf(ImportPlan.Trip("list:4", "Dam weekend", "Dam", LocalDateTime.of(2024, 3, 1, 18, 0))), p.trips)
        assertEquals(1, p.unreadable)
    }

    @Test fun `a bird we don't know keeps its name, and 0,0 is no position`() {
        val s = planImport(listOf(readExport(life)), book).sightings.last()
        assertNull(s.birdId); assertEquals("Emerald Cuckoo", s.name); assertEquals("Forest, north", s.place); assertNull(s.lat); assertNull(s.tripKey)
    }

    @Test fun `a trip without the lists file is called after its place`() {
        val t = planImport(listOf(readExport(trip)), book).trips.single()
        assertNull(t.name); assertEquals("Dam", t.place)
    }

    @Test fun `another file is refused`() { assertFailsWith<NotAnExport> { readExport("a,b\n1,2\n") }; assertFailsWith<NotAnExport> { readExport("") } }

    /** Runs only where the person's own files are; they are never part of the project. */
    @Test fun `the person's real lists`() {
        val dir = System.getenv("VOELGIDS_MY_LISTS")?.let(::File) ?: return
        val files = dir.listFiles()!!.filter { it.name.endsWith(".csv") }.map { readExport(it.readText()) }
        val p = planImport(files, book)
        val seen = p.sightings.mapIndexed { i, s -> Sighting(i.toLong(), s.birdId, s.name, s.seenAt, tripId = s.tripKey?.substringAfter(':')?.toLong()) }
        println("REAL files=${files.size} sightings=${seen.size} life=${lifeList(seen).size} trips=${p.trips.size} known=${seen.count { it.birdId != null }} unreadable=${p.unreadable} lesotho=${tripLines(2, seen).size}")
        assertEquals(291, lifeList(seen).size); assertEquals(9, p.trips.size); assertEquals(0, p.unreadable); assertTrue(tripLines(2, seen).all { it.isNew })
    }
}
