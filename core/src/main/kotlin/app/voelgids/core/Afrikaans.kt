package app.voelgids.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.floor

/** Dates and numbers the way they are written in Afrikaans. */
object Afrikaans {
    val months = listOf("Januarie", "Februarie", "Maart", "April", "Mei", "Junie", "Julie", "Augustus", "September", "Oktober", "November", "Desember")
    private val short = listOf("Jan.", "Feb.", "Maart", "April", "Mei", "Junie", "Julie", "Aug.", "Sept.", "Okt.", "Nov.", "Des.")

    /** 3 Oktober, or 3 Oktober 2025 */
    fun day(d: LocalDate, year: Boolean = false) = "${d.dayOfMonth} ${months[d.monthValue - 1]}" + if (year) " ${d.year}" else ""

    /** 3 Okt., or 3 Okt. 2025 */
    fun shortDay(d: LocalDate, year: Boolean = false) = "${d.dayOfMonth} ${short[d.monthValue - 1]}" + if (year) " ${d.year}" else ""

    /** Oktober 2025 */
    fun month(d: LocalDate) = "${months[d.monthValue - 1]} ${d.year}"

    /** 29 April tot 1 Mei 2023 */
    fun span(from: LocalDate, to: LocalDate): String = when {
        from == to -> day(to, true)
        from.year != to.year -> "${day(from, true)} tot ${day(to, true)}"
        from.month != to.month -> "${day(from)} tot ${day(to, true)}"
        else -> "${from.dayOfMonth} tot ${day(to, true)}"
    }

    /** 07:57 */
    fun time(t: LocalDateTime) = String.format(Locale.ROOT, "%02d:%02d", t.hour, t.minute)

    /** 14,2 */
    fun km(metres: Double) = String.format(Locale.ROOT, "%.1f", floor(metres / 100) / 10).replace('.', ',')

    /** 45 min, or 1 u 52 */
    fun duration(minutes: Long) = if (minutes < 60) "$minutes min" else "${minutes / 60} u ${minutes % 60}"

    fun birds(n: Int) = if (n == 1) "1 voël" else "$n voëls"
}
