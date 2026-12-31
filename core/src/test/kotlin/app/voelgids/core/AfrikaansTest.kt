package app.voelgids.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class AfrikaansTest {
    @Test fun `dates, distances and times`() {
        assertEquals("29 April tot 1 Mei 2023", Afrikaans.span(LocalDate.of(2023, 4, 29), LocalDate.of(2023, 5, 1)))
        assertEquals("3 tot 5 Mei 2023", Afrikaans.span(LocalDate.of(2023, 5, 3), LocalDate.of(2023, 5, 5)))
        assertEquals("30 Desember 2025 tot 2 Januarie 2026", Afrikaans.span(LocalDate.of(2025, 12, 30), LocalDate.of(2026, 1, 2)))
        assertEquals("14,2", Afrikaans.km(14_290.0)); assertEquals("0,0", Afrikaans.km(40.0))
        assertEquals("1 u 52", Afrikaans.duration(112)); assertEquals("45 min", Afrikaans.duration(45)); assertEquals("1 voël", Afrikaans.birds(1))
    }
}
