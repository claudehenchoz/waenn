package org.henchoz.waenn

import java.util.IdentityHashMap

// The board's rules: a port of reference/board.mjs. docs/SPEC.md explains each one.

enum class Type(val word: String, val many: String, val rank: Int) {
    TRAM("Tram", "trams", 0), BUS("Bus", "buses", 2), FUNICULAR("Funicular", "funicular", 3), BOAT("Boat", "boats", 4);

    companion object {
        fun of(category: String?) = when (category) { "T" -> TRAM; "B" -> BUS; "FUN" -> FUNICULAR; "BAT" -> BOAT; else -> null }
    }
}

const val LEAVE_NOW_SECONDS = 60
const val CLOCK_AFTER_SECONDS = 3600
const val SHOW_WITHIN_SECONDS = 3600
const val LOOK_AHEAD_SECONDS = 10 * 3600 // only for the next departure when nothing leaves within the hour
const val MIN_ROW = 44 // the smallest comfortable tap
const val LARGE_ROW = 50 // what the large type needs

/** Straight-line metres to minutes on foot. 1.3 allows for corners, 75 m a minute is an unhurried walk. */
fun walkMinutes(metres: Double): Int = maxOf(1, Math.ceil(metres * 1.3 / 75).toInt())

/** One departure. All times are whole epoch seconds. [late] is minutes, [live] false means no live data. */
data class Departure(
    val line: String, val type: Type, val trip: String?, val date: String?, val terminal: String,
    val planned: Long, val late: Int, val live: Boolean, val cancelled: Boolean = false,
    val stops: List<String> = emptyList(), // the ones still to come, by short name. Empty when unknown, and for boats
) {
    val at: Long get() = planned + late * 60
    /** The same vehicle keeps its key when its delay changes. */
    val key: String get() = trip ?: "$line@$planned"
}

data class Show(val line: String, val text: String, val late: Int)

/** Departures going the same way from one stop. [terminal] is where the next one ends. Equal rows look the same, so an equal row needs no redraw. */
data class Row(
    val terminal: String, val lines: List<String>, val type: Type,
    val next: Show, val leaveNow: Boolean, val tooSoon: Show?, val then: List<Show>,
    val types: List<Type> = listOf(type), // one per line: a tram and a bus can share a terminal
    val way: String = "", // the key of its [Way]
)

data class Note(val lines: List<String>, val types: List<Type>, val text: String)
data class StopBoard(val id: String, val name: String, val walk: Int, val rows: List<Row>, val note: Note?)
data class Fit(val columns: Int, val rowHeight: Int, val size: String, val scrolls: Boolean)

/** A stop with what leaves from it, closest first in every list. [name] is the short name. */
class Stop(val id: String, val name: String, val metres: Double, val lat: Double, val lon: Double, val departures: List<Departure>) {
    val walk = walkMinutes(metres)
    val ways by lazy { ways(departures) }
    private val wayOf by lazy { IdentityHashMap<Departure, Way>().apply { for (w in ways) for (d in w.departures) put(d, w) } }
    fun way(d: Departure): Way = wayOf.getValue(d)
    fun with(d: List<Departure>) = Stop(id, name, metres, lat, lon, d)
}

private const val UNKNOWN_PLACE = 1000

/** Departures that share a row. [lead] is the one that goes furthest: it names the way, whatever leaves next. */
class Way(val lead: Departure, val departures: List<Departure>) {
    val key = lead.line + ">" + lead.terminal + ">" + lead.stops.joinToString("|")
    /** The last stop that is on the line's known route, so a run beyond it or off it still counts as that direction. */
    val place: Int = Data.routes[lead.line]?.let { route -> (lead.stops + lead.terminal).map(route::indexOf).lastOrNull { it >= 0 } } ?: UNKNOWN_PLACE
}

private fun shared(a: Departure, b: Departure) = a.stops.zip(b.stops).takeWhile { (x, y) -> x == y }.size

/** Together for more than half of the shorter ride. Without stops to compare, the terminal has to do. */
private fun sameWay(a: Departure, b: Departure) =
    if (a.stops.isEmpty() || b.stops.isEmpty()) a.terminal == b.terminal else shared(a, b) * 2 > minOf(a.stops.size, b.stops.size)

/** Longest first, each joins the one it stays with longest, or else the most frequent one. The time plays no part, so rows stay put. */
private fun join(parts: List<Way>, fits: (Departure, Departure) -> Boolean): List<Way> {
    val out = ArrayList<Way>()
    for (p in parts.sortedWith(compareByDescending<Way> { it.lead.stops.size }.thenBy { it.key })) {
        val best = out.filter { fits(it.lead, p.lead) && sameWay(it.lead, p.lead) }.maxWithOrNull(compareBy<Way> { shared(it.lead, p.lead) }.thenBy { it.departures.size })
        if (best == null) out.add(p) else out[out.indexOf(best)] = Way(best.lead, best.departures + p.departures)
    }
    return out
}

/** First within each line, then across lines that end at the same terminal. */
fun ways(all: List<Departure>): List<Way> {
    val runs = all.groupBy { listOf(it.line, it.type, it.terminal, it.stops) }.values.map { Way(it[0], it) }
    val lines = join(runs) { a, b -> a.line == b.line && a.type == b.type }
    return join(lines) { a, b -> a.terminal == b.terminal }
}

/** After five minutes without news minutes would be made up, so [clockOnly] shows clock times instead. */
private fun label(d: Departure, now: Long, clockOnly: Boolean) =
    if (clockOnly || d.at - now >= CLOCK_AFTER_SECONDS) clock(d.at) else Math.floorDiv(d.at - now, 60L).toString()

private fun Departure.ahead(now: Long, within: Int) = !cancelled && at > now && at - now < within
private fun Departure.reachable(walk: Int, now: Long) = at - now >= walk * 60

/** What the board and the card show: the next hour, soonest first. */
fun List<Departure>.soon(now: Long) = filter { it.ahead(now, SHOW_WITHIN_SECONDS) }.sortedBy { it.at }

/** True when nothing can be caught within the hour. The board then shows only the next departure after that. */
fun nothingSoon(stops: List<Stop>, now: Long) = stops.none { s -> s.departures.any { it.ahead(now, SHOW_WITHIN_SECONDS) && it.reachable(s.walk, now) } }

/** The closest stop with something to catch later on, with only its next departure. */
fun nextLater(stops: List<Stop>, now: Long): Stop? = stops.firstNotNullOfOrNull { s ->
    s.departures.filter { it.ahead(now, LOOK_AHEAD_SECONDS) && it.reachable(s.walk, now) }.minByOrNull { it.at }?.let { s.with(listOf(it)) }
}

private fun toRow(way: Way, list: List<Departure>, walk: Int, now: Long, clockOnly: Boolean): Row? {
    val sorted = list.sortedBy { it.at }
    val ok = sorted.filter { it.reachable(walk, now) }
    val missed = sorted.lastOrNull { !it.reachable(walk, now) } // only the closest miss is shown
    val next = ok.firstOrNull() ?: return null
    fun show(d: Departure) = Show(d.line, label(d, now, clockOnly), d.late)
    val lines = LinkedHashMap<String, Type>().apply { put(next.line, next.type); sorted.forEach { putIfAbsent(it.line, it.type) } } // next one on top
    return Row(
        next.terminal, lines.keys.toList(), next.type, show(next),
        leaveNow = !clockOnly && next.at - now - walk * 60 < LEAVE_NOW_SECONDS,
        tooSoon = missed?.let { Show(it.line, if (it.at - now < 60 && !clockOnly) "now" else label(it, now, clockOnly), 0) },
        then = ok.subList(1, minOf(3, ok.size)).map(::show),
        types = lines.values.toList(), way = way.key,
    )
}

private fun number(line: String): Int = line.filter { it in '0'..'9' }.toIntOrNull() ?: 9999
private fun Row.merged() = lines.size > 1 && type != Type.BOAT // each boat trip has its own number, they are not lines
private fun Row.number() = lines.minOf(::number)
private fun Row.rank() = if (merged()) 1 else type.rank

/** Fixed order, so a line is always in the same place: never sort rows by time. */
private fun arrange(rows: List<Row>, stop: Stop): List<Row> {
    val ways = stop.ways.associateBy { it.key }
    val byLine = Comparator<Row> { a, b ->
        val r = a.rank() - b.rank()
        if (r != 0) r else if (a.type == Type.BOAT) 0 else a.number() - b.number()
    }
    val single = LinkedHashMap<String, MutableList<Row>>()
    val left = ArrayList<Row>()
    val pairs = ArrayList<List<Row>>()
    for (r in rows) if (r.lines.size > 1 || r.type == Type.BOAT) left.add(r) else single.getOrPut(r.lines[0]) { ArrayList() }.add(r)
    for (rs in single.values) {
        // Ways the route list doesn't know still need a fixed order, whatever leaves first.
        val byPlace = compareBy<Row> { ways.getValue(it.way).place }.thenBy { it.way }
        // A rare run to somewhere else comes after the two usual directions, so it doesn't push them apart.
        val sorted = rs.sortedWith(compareByDescending<Row> { ways.getValue(it.way).departures.size }.then(byPlace)).chunked(2).flatMap { it.sortedWith(byPlace) }
        var i = 0
        while (sorted.size - i > 1) { pairs.add(sorted.subList(i, i + 2)); i += 2 } // the two directions, side by side
        if (i < sorted.size) left.add(sorted[i])
    }
    // Boats keep the order they came in, which is by time. The rest is made independent of it.
    val boats = left.filter { it.type == Type.BOAT }
    val rest = left.filter { it.type != Type.BOAT }.sortedWith(byLine.thenBy { it.way }) + boats
    for (i in rest.indices step 2) pairs.add(rest.subList(i, minOf(i + 2, rest.size)))
    return pairs.sortedWith { a, b ->
        val m = (if (a.any { it.merged() }) 1 else 0) - (if (b.any { it.merged() }) 1 else 0)
        if (m != 0) m else byLine.compare(a[0], b[0])
    }.flatten()
}

/**
 * Only the next hour counts. A line and terminal appear once, at the closest stop where they can be caught.
 * Further stops get a one-line note instead.
 */
fun buildBoard(stops: List<Stop>, now: Long, clockOnly: Boolean = false): List<StopBoard> {
    if (nothingSoon(stops, now)) {
        val s = nextLater(stops, now) ?: return emptyList()
        return listOf(StopBoard(s.id, s.name, s.walk, listOfNotNull(toRow(stops.first { it.id == s.id }.way(s.departures[0]), s.departures, s.walk, now, clockOnly)), null))
    }
    val seen = HashMap<String, String>()
    return stops.map { stop ->
        val own = LinkedHashMap<Way, MutableList<Departure>>()
        val repeats = LinkedHashMap<String, Pair<String, Type>>()
        val soon = stop.departures.filter { it.ahead(now, SHOW_WITHIN_SECONDS) }
        // Whatever goes the same way is settled here too, even if it only leaves later.
        for (w in soon.filter { it.reachable(stop.walk, now) }.map(stop::way).distinct()) for (d in w.departures) seen.putIfAbsent(d.line + ">" + d.terminal, stop.name)
        for (d in soon) {
            val first = seen[d.line + ">" + d.terminal] ?: stop.name // not caught anywhere yet: it can still be the one just missed
            if (first != stop.name) repeats[d.line] = first to d.type
            else own.getOrPut(stop.way(d)) { ArrayList() }.add(d)
        }
        val rows = arrange(own.mapNotNull { (w, list) -> toRow(w, list, stop.walk, now, clockOnly) }, stop)
        for (r in rows) for (l in r.lines) repeats.remove(l)
        val note = if (repeats.isEmpty()) null else {
            val at = repeats.values.map { it.first }.distinct().joinToString(" and ")
            val types = repeats.values.map { it.second }.distinct()
            val lines = repeats.keys.sortedBy(::number)
            Note(lines, lines.map { repeats[it]!!.second }, if (rows.isNotEmpty()) "closer at $at" else "Same ${if (types.size == 1) types[0].many else "lines"}, closer at $at")
        }
        StopBoard(stop.id, stop.name, stop.walk, rows, note)
    }.filter { it.rows.isNotEmpty() || it.note != null }
}

/** Everything fits on one screen: rows shrink to suit, and go side by side only when full-width ones don't fit. [height] is the screen in dp. */
fun fit(board: List<StopBoard>, height: Int): Fit = fit(board, height, 1).takeIf { !it.scrolls } ?: fit(board, height, 2)

private fun fit(board: List<StopBoard>, height: Int, columns: Int): Fit {
    val lines = board.sumOf { (it.rows.size + columns - 1) / columns }
    val strips = board.count { it.note != null && (columns == 1 || it.rows.size % 2 == 0) } // otherwise the note fills the empty half
    val max = if (columns == 2) 80 else 66
    val fit = if (lines == 0) max else Math.floorDiv(height - 134 - 33 * board.size - 42 * strips, lines)
    val rowHeight = fit.coerceIn(MIN_ROW, max)
    return Fit(columns, rowHeight, if (columns == 1) (if (rowHeight < LARGE_ROW) "compact" else "large") else if (rowHeight < 56) "dense" else "roomy", fit < MIN_ROW)
}

/** A stop near the person, before its departures are known. [raw] is the API's name. */
class Candidate(val id: String, val raw: String, val metres: Double, val lat: Double, val lon: Double, val icon: String?) {
    val usable get() = icon == "tram" || icon == "bus" || icon == "cableway" || icon == "ship" // null: nothing running this season
}

/** Straight-line distance alone would offer the top of the Polybahn to someone standing at the bottom. */
fun selectStops(
    candidates: List<Pair<Candidate, List<Departure>>>, now: Long, count: Int = 3, skipIfNothingNew: Boolean = false,
): List<Stop> {
    val chosen = ArrayList<Stop>()
    val shown = HashSet<String>()
    for ((c, all) in candidates) {
        if (chosen.size == count) break
        if (!c.usable) continue
        val list = all.filter { !it.cancelled && it.at > now }
        if (list.none { it.ahead(now, SHOW_WITHIN_SECONDS) && it.reachable(walkMinutes(c.metres), now) }) continue
        val otherEnd = list.all { d ->
            d.type == Type.FUNICULAR && shown.any { it.startsWith(d.line + ">") } && chosen.any { it.name == d.terminal }
        }
        if (otherEnd) continue // the far end of a funicular you are already next to
        val keys = list.map { it.line + ">" + it.terminal }
        if (skipIfNothingNew && keys.all { it in shown }) continue
        shown.addAll(keys)
        chosen.add(Stop(c.id, shortName(c.raw), c.metres, c.lat, c.lon, all))
    }
    return chosen
}
