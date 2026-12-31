package app.voelgids.core

import java.text.Collator
import java.text.Normalizer
import java.util.Locale
import kotlin.math.min

private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("af"))
fun compareNames(a: String, b: String): Int = synchronized(collator) { collator.compare(a, b) }

private const val SKIP = "-'’‘"

/** Text without capitals, accents, hyphens or apostrophes, with where each letter stood. */
private class Folded(source: String) {
    val at = ArrayList<Int>()
    val text = buildString {
        source.forEachIndexed { i, c ->
            Normalizer.normalize(c.toString(), Normalizer.Form.NFD).forEach { d ->
                if (Character.getType(d) != Character.NON_SPACING_MARK.toInt() && d !in SKIP) {
                    append(d.lowercaseChar()); at.add(i)
                }
            }
        }
    }
}

fun fold(text: String): String = Folded(text).text.trim().replace(Regex("\\s+"), " ")

data class SearchResult(val words: List<String>, val found: List<Bird>, val maybe: List<Bird>) {
    val isEmptyQuery get() = words.isEmpty()
}

/** Finds birds by any part of either name. With no match it suggests names spelt almost the same. */
fun search(birds: List<Bird>, query: String): SearchResult {
    val q = fold(query)
    if (q.isEmpty()) return SearchResult(emptyList(), emptyList(), emptyList())
    val words = q.split(' ')
    val names = birds.map { Triple(it, fold(it.names.af), fold(it.names.en)) }
    val found = names.filter { (_, af, en) -> words.all { it in af || it in en } }
        .sortedWith { x, y ->
            val rank = rank(q, x.second, x.third).compareTo(rank(q, y.second, y.third))
            if (rank != 0) rank else compareNames(x.first.names.af, y.first.names.af)
        }.map { it.first }
    if (found.isNotEmpty() || q.length < 4) return SearchResult(words, found, emptyList())
    val limit = if (q.length < 6) 1 else 2
    val maybe = names.map { (bird, af, en) -> bird to (listOf(af, en) + af.split(' ') + en.split(' ')).minOf { distance(q, it) } }
        .filter { it.second <= limit }.sortedBy { it.second }.take(3).map { it.first }
    return SearchResult(words, emptyList(), maybe)
}

private fun rank(q: String, af: String, en: String) = when {
    af.startsWith(q) -> 0
    " $q" in " $af" -> 1
    q in af -> 2
    " $q" in " $en" -> 3
    else -> 4
}

/** The parts of [name] that match the search, to show them in colour. */
fun matches(name: String, words: List<String>): List<IntRange> {
    val folded = Folded(name)
    return words.mapNotNull { w ->
        val i = if (w.isEmpty()) -1 else folded.text.indexOf(w)
        if (i < 0) null else folded.at[i]..folded.at[i + w.length - 1]
    }
}

/** How many letters must change to turn [a] into [b]. */
internal fun distance(a: String, b: String): Int {
    var row = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val next = IntArray(b.length + 1)
        next[0] = i
        for (j in 1..b.length) next[j] = min(min(row[j], next[j - 1]) + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        row = next
    }
    return row[b.length]
}
