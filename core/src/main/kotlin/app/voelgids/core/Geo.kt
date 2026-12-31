package app.voelgids.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_M = 6_371_000.0
private const val KM_PER_DEGREE = 111.2

fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = PI / 180
    val a = sin((lat2 - lat1) * r / 2).pow(2) + cos(lat1 * r) * cos(lat2 * r) * sin((lon2 - lon1) * r / 2).pow(2)
    return 2 * EARTH_M * asin(sqrt(a))
}

data class Bounds(val west: Double, val south: Double, val east: Double, val north: Double)

/** An area on the map. Each ring is lon, lat, lon, lat, ...; a ring inside another one is a hole. */
class Area(val rings: List<DoubleArray>) {
    val bounds: Bounds? = if (rings.isEmpty()) null else {
        var w = 180.0; var s = 90.0; var e = -180.0; var n = -90.0
        for (r in rings) for (i in r.indices step 2) {
            w = min(w, r[i]); e = max(e, r[i]); s = min(s, r[i + 1]); n = max(n, r[i + 1])
        }
        Bounds(w, s, e, n)
    }

    fun contains(lon: Double, lat: Double): Boolean {
        var inside = false
        for (r in rings) {
            var k = r.size - 2
            for (i in r.indices step 2) {
                if ((r[i + 1] > lat) != (r[k + 1] > lat) &&
                    lon < (r[k] - r[i]) * (lat - r[i + 1]) / (r[k + 1] - r[i + 1]) + r[i]
                ) inside = !inside
                k = i
            }
        }
        return inside
    }

    /** True inside the area or within [km] of its edge: the maps are rough, and birds don't read them. */
    fun reaches(lon: Double, lat: Double, km: Double = 25.0): Boolean {
        val b = bounds ?: return false
        val pad = km / KM_PER_DEGREE * 1.5
        if (lon < b.west - pad || lon > b.east + pad || lat < b.south - pad || lat > b.north + pad) return false
        return contains(lon, lat) || edgeKm(lon, lat) <= km
    }

    private fun edgeKm(lon: Double, lat: Double): Double {
        val kx = KM_PER_DEGREE * cos(lat * PI / 180)
        var best = Double.MAX_VALUE
        for (r in rings) {
            var k = r.size - 2
            for (i in r.indices step 2) {
                val ax = (r[k] - lon) * kx; val ay = (r[k + 1] - lat) * KM_PER_DEGREE
                val dx = (r[i] - lon) * kx - ax; val dy = (r[i + 1] - lat) * KM_PER_DEGREE - ay
                val len = dx * dx + dy * dy
                val t = if (len == 0.0) 0.0 else (-(ax * dx + ay * dy) / len).coerceIn(0.0, 1.0)
                best = min(best, hypot(ax + t * dx, ay + t * dy))
                k = i
            }
        }
        return best
    }
}

/** Reads the shapes of a GeoJSON file, each with its id. */
fun readAreas(text: String): List<Pair<String?, Area>> =
    Json.parseToJsonElement(text).jsonObject.getValue("features").jsonArray.map { f ->
        val geometry = f.jsonObject.getValue("geometry").jsonObject
        val shape = geometry.getValue("coordinates").jsonArray
        val polygons = when (val type = geometry.getValue("type").jsonPrimitive.content) {
            "Polygon" -> listOf(shape)
            "MultiPolygon" -> shape.map { it.jsonArray }
            else -> error("A map shape must be a Polygon or MultiPolygon, not $type")
        }
        f.jsonObject["id"]?.jsonPrimitive?.contentOrNull to Area(polygons.flatMap { p -> p.map { ring(it.jsonArray) } })
    }

private fun ring(points: JsonArray): DoubleArray {
    // GeoJSON repeats the first point at the end
    val n = if (points.size > 1 && points.first() == points.last()) points.size - 1 else points.size
    val out = DoubleArray(n * 2)
    for (i in 0 until n) {
        val p = points[i].jsonArray
        out[2 * i] = p[0].jsonPrimitive.double
        out[2 * i + 1] = p[1].jsonPrimitive.double
    }
    return out
}

/** Which piece of the world a map shows, and where a spot lands on it. Sizes are in any unit. */
class MapWindow(val west: Double, val north: Double, val lonSpan: Double, val width: Float, val height: Float) {
    private val latSpan: Double
    private val kx = width / lonSpan
    private val ky: Double

    init {
        // the middle of the window decides how much narrower a degree of longitude is there
        var ratio = 1 / cos(min(80.0, kotlin.math.abs(north)) * PI / 180)
        repeat(3) { ratio = 1 / cos((north - height / (kx * ratio) / 2) * PI / 180) }
        ky = kx * ratio
        latSpan = height / ky
    }

    val south get() = north - latSpan
    val east get() = west + lonSpan
    fun x(lon: Double) = ((lon - west) * kx).toFloat()
    fun y(lat: Double) = ((north - lat) * ky).toFloat()
    fun lon(x: Float) = west + x / kx
    fun lat(y: Float) = north - y / ky

    companion object {
        /** All of Southern Africa. */
        fun region(width: Float, height: Float) = MapWindow(8.2, -16.2, 31.4, width, height)

        /** A window around these spots (lat, lon), never closer than [minKm] across. */
        fun around(spots: List<Pair<Double, Double>>, width: Float, height: Float, minKm: Double = 2.0, margin: Double = 1.35): MapWindow {
            require(spots.isNotEmpty())
            val s = spots.minOf { it.first }; val n = spots.maxOf { it.first }
            val w = spots.minOf { it.second }; val e = spots.maxOf { it.second }
            val lat = (s + n) / 2; val lon = (w + e) / 2; val c = cos(lat * PI / 180)
            val acrossKm = max(max((e - w) * c * margin, (n - s) * margin * width / height) * KM_PER_DEGREE, minKm)
            val lonSpan = acrossKm / KM_PER_DEGREE / c
            return MapWindow(lon - lonSpan / 2, lat + acrossKm / KM_PER_DEGREE * height / width / 2, lonSpan, width, height)
        }
    }
}
