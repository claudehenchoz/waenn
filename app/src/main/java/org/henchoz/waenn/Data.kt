package org.henchoz.waenn

import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sqrt

/** What ships with the app, from data/. Each part is unpacked the first time it is needed. */
object Data {
    private fun table(raw: String) = raw.split('\n').map { it.split('\t') }

    val names: Map<String, String> by lazy(LazyThreadSafetyMode.PUBLICATION) { table(Raw.NAMES).associate { it[0] to it[1] } }
    val routes: Map<String, List<String>> by lazy(LazyThreadSafetyMode.PUBLICATION) { table(Raw.ROUTES).associate { it[0] to it.subList(1, it.size) } }
    val stops: Map<String, DoubleArray> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        table(Raw.STOPS).associate { it[0] to doubleArrayOf(it[1].toDouble(), it[2].toDouble()) }
    }
    val stations: List<Candidate> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        table(Raw.STATIONS).map { Candidate(it[0], it[1], 0.0, it[2].toDouble(), it[3].toDouble(), it[4].ifEmpty { null }) }
    }

    /** Known stops around a point, so their departures can be asked for before the API says what is nearby. */
    fun near(lat: Double, lon: Double, count: Int = 10): List<Candidate> = stations
        .map { Candidate(it.id, it.raw, metres(lat, lon, it.lat, it.lon), it.lat, it.lon, it.icon) }
        .filter { it.metres < 1500 }.sortedBy { it.metres }.take(count)

    fun search(text: String): List<Candidate> {
        val q = text.trim()
        if (q.length < 2) return emptyList()
        return stations.filter { it.usable }.map { it to shortName(it.raw).indexOf(q, ignoreCase = true) }
            .filter { it.second >= 0 }.sortedBy { it.second }.map { it.first }.take(12)
    }
}

fun metres(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val y = (lat2 - lat1) * 111_195
    val x = (lon2 - lon1) * 111_195 * cos(Math.toRadians((lat1 + lat2) / 2))
    return sqrt(x * x + y * y)
}

private val shortNames = java.util.concurrent.ConcurrentHashMap<String, String>()

/** API name to the short name on screen. */
fun shortName(raw: String): String = shortNames.getOrPut(raw) {
    Data.names[raw]?.let { return@getOrPut it }
    var s = raw.replaceFirst(" (See)", "")
    var i = s.indexOf(" ZH")
    while (i >= 0) {
        if (i + 3 == s.length || s[i + 3] == ',') { s = s.removeRange(i, i + 3); break }
        i = s.indexOf(" ZH", i + 1)
    }
    if (s.startsWith("Zürich ") && s.endsWith(", Bahnhof") && s.length > 16) return@getOrPut "Bahnhof " + s.substring(7, s.length - 9)
    if (s.startsWith("Zürich") && s.length > 6) {
        val rest = s.substring(6).removePrefix(",").removePrefix(" ")
        if (rest.isNotEmpty()) return@getOrPut rest
    }
    s.replaceFirst(", ", " ")
}

private val zurich = TimeZone.getTimeZone("Europe/Zurich")

/** Epoch seconds to "2026-12-30 10:02" in Zürich, as the API wants it. */
fun dateAndTime(s: Long): String =
    java.time.LocalDateTime.ofEpochSecond(s + zurich.getOffset(s * 1000) / 1000, 0, java.time.ZoneOffset.UTC).toString().take(16).replace('T', ' ')

/** Epoch seconds to "10:02" in Zürich, wherever the phone thinks it is. */
fun clock(s: Long): String {
    val m = Math.floorMod(s + zurich.getOffset(s * 1000) / 1000, 86400L).toInt() / 60
    return String(charArrayOf('0' + m / 600, '0' + m / 60 % 10, ':', '0' + m % 60 / 10, '0' + m % 10))
}

/** "2026-12-30T10:16:00+0100", with or without a colon in the offset. Written out because it runs for every departure. */
fun seconds(iso: String): Long {
    fun n(from: Int, to: Int): Int { var v = 0; for (i in from until to) v = v * 10 + (iso[i] - '0'); return v }
    val y = n(0, 4); val m = n(5, 7); val d = n(8, 10)
    val a = if (m <= 2) y - 1 else y // days since 1970, counting years from March
    val era = a / 400; val yoe = a - era * 400
    val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
    val days = era * 146097L + yoe * 365 + yoe / 4 - yoe / 100 + doy - 719468
    var t = days * 86400 + n(11, 13) * 3600 + n(14, 16) * 60 + n(17, 19)
    val z = iso.indexOfAny(charArrayOf('+', '-'), 19)
    if (z > 0) {
        val offset = n(z + 1, z + 3) * 3600 + n(iso.length - 2, iso.length) * 60
        t -= if (iso[z] == '+') offset else -offset
    }
    return t
}
