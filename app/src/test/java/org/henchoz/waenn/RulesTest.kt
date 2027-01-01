package org.henchoz.waenn

import android.util.JsonReader
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The same checks as reference/reference.test.mjs, against the same fixtures, and a few for what the reference leaves open. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RulesTest {
    private fun t(time: String) = seconds("2026-12-30T$time+0100")

    @Test fun boardsMatchTheDesign() {
        for (place in listOf("lake", "central", "hill")) {
            val want = load("fixtures/$place.expected.json"); val got = buildBoard(fixture(place).stops, t("10:02:30"))
            want.getJSONArray("board").objects().forEachIndexed { i, s ->
                val g = got[i]
                assertEquals(s.getString("name"), g.name); assertEquals(s.getInt("walk"), g.walk)
                val rows = s.getJSONArray("rows").objects()
                assertEquals(rows.map { it.getString("terminal") }, g.rows.map { it.terminal })
                rows.zip(g.rows).forEach { (w, r) ->
                    val id = "$place ${g.name} ${r.terminal}"
                    fun show(o: JSONObject, late: Int = o.optInt("late")) = Show(o.getString("line"), o.getString("text"), late)
                    assertEquals(id, w.getJSONArray("lines").strings(), r.lines)
                    assertEquals(id, w.getString("type"), r.type.name.lowercase())
                    assertEquals(id, show(w.getJSONObject("next")), r.next)
                    assertEquals(id, w.getJSONObject("next").getBoolean("leaveNow"), r.leaveNow)
                    assertEquals(id, w.optJSONObject("tooSoon")?.let { show(it, 0) }, r.tooSoon)
                    assertEquals(id, w.getJSONArray("then").objects().map { show(it) }, r.then)
                }
                val n = s.optJSONObject("note")
                assertEquals(n?.getString("text"), g.note?.text); assertEquals(n?.getJSONArray("lines")?.strings(), g.note?.lines)
            }
            assertEquals(got.size, want.getJSONArray("board").length())
            val l = want.getJSONObject("layout")
            assertEquals(Fit(l.getInt("columns"), l.getInt("rowHeight"), l.getString("size"), l.getBoolean("scrolls")), fit(got, 844))
        }
    }

    @Test fun reachableToTheSecond() {
        val s = fixture("lake").stops.take(1)
        fun row(time: String) = buildBoard(s, t(time))[0].rows.first { it.terminal == "Hirzenbach" }
        assertEquals("2", row("10:03:00").next.text); assertTrue(row("10:03:00").leaveNow)
        assertEquals("8", row("10:03:01").next.text); assertEquals("1", row("10:03:01").tooSoon!!.text)
    }

    /** The app only rebuilds the board on the full minute and a second later. Nothing may change in between. */
    @Test fun nothingChangesBetweenRebuilds() {
        for (place in listOf("lake", "central", "hill")) {
            val s = fixture(place).stops
            for (m in 0 until 40) {
                val at = t("10:03:01") + m * 60
                val first = buildBoard(s, at)
                for (x in listOf(1, 20, 58)) assertEquals(first, buildBoard(s, at + x))
            }
        }
    }

    @Test fun rowsKeepTheirPlace() {
        for (place in listOf("lake", "central", "hill")) {
            val s = fixture(place).stops
            var before = buildBoard(s, t("10:02:30")).map { b -> b.rows.filter { it.type != Type.BOAT }.map { it.terminal } }
            for (sec in 0 until 900 step 7) {
                val now = buildBoard(s, t("10:02:30") + sec).map { b -> b.rows.filter { it.type != Type.BOAT }.map { it.terminal } }
                // Fixtures run dry, so rows can go. Those that stay may not swap.
                now.zip(before).forEach { (n, b) -> if (n.toSet() == b.toSet()) assertEquals(b, n) }
                before = now
            }
        }
    }

    private fun tram(to: String, time: String) = Departure("8", Type.TRAM, null, null, to, seconds("2026-12-30T$time:00+0100"), 0, true)
    private fun stop(name: String, metres: Double, vararg d: Departure) = Stop(name, name, metres, 0.0, 0.0, d.toList())

    @Test fun onlyTheNextHourIsShown() {
        val stops = listOf(stop("A", 200.0, tram("Zoo", "14:05"), tram("Zoo", "14:59"), tram("Zoo", "15:00"), tram("Depot", "17:57")))
        val rows = buildBoard(stops, t("13:59:30"))[0].rows
        assertEquals(listOf("Zoo"), rows.map { it.terminal }); assertEquals(listOf("59"), rows[0].then.map { it.text })
        assertFalse(nothingSoon(stops, t("13:59:30")))
    }

    @Test fun aCloserStopWhereItCannotBeCaughtDoesNotHideALine() {
        for (time in listOf("17:57", "14:01")) {
            val b = buildBoard(listOf(stop("A", 200.0, tram("Zoo", "14:05"), tram("Depot", time)), stop("B", 300.0, tram("Depot", "14:10"))), t("13:59:30"))
            assertEquals(listOf("A" to listOf("Zoo"), "B" to listOf("Depot")), b.map { s -> s.name to s.rows.map { it.terminal } })
            assertTrue(b.all { it.note == null })
        }
    }

    @Test fun nothingInTheNextHourLeavesTheNextDeparture() {
        val stops = listOf(stop("A", 200.0, tram("Zoo", "01:02"), tram("Zoo", "05:10"), tram("Depot", "05:05")), stop("B", 300.0, tram("Zoo", "05:00")))
        val b = buildBoard(stops, t("01:00:30"))
        assertTrue(nothingSoon(stops, t("01:00:30")))
        assertEquals(listOf("A"), b.map { it.name }); assertEquals(listOf("Depot" to "05:05"), b[0].rows.map { it.terminal to it.next.text })
    }

    /** Real runs, as in the reference test. Every [step] minutes one leaves. */
    private fun runs(stop: String, from: String, step: Int = 1): List<Departure> = load("fixtures/runs.json").getJSONArray(stop).let { a -> (0 until a.length()).map { a.getJSONArray(it).strings() } }
        .mapIndexed { i, r -> Departure(r[0], Type.TRAM, "$i", null, shortName(r[1]), t(from) + i * step * 60, 0, true, stops = r.drop(2).map(::shortName)) }

    @Test fun departuresShareARowWhenTheyGoTheSameWay() {
        fun group(stop: String) = ways(runs(stop, "17:10:00")).map { w -> w.departures.map { it.line + " " + it.terminal }.toSet() }.toSet()
        assertEquals(setOf(setOf("31 Hermetschloo"), setOf("31 Kienastenwies"), setOf("8 Hardturm"), setOf("8 Kirche Fluntern", "8 Zoo", "8 Langmauerstrasse"), setOf("8 Wollishoferplatz")), group("Bäckeranlage"))
        assertEquals(setOf(setOf("2 Klusplatz"), setOf("3 Klusplatz"), setOf("2 Schlieren Geissweid"), setOf("3 Albisrieden")), group("Kalkbreite"))
        assertEquals(setOf(setOf("11 Tiefenbrunnen", "15 Tiefenbrunnen"), setOf("4 Rehalp", "5 Rehalp", "5 Bahnhof Stadelhofen"), setOf("5 Albisgütli", "5 Laubegg"), setOf("5 Wollishoferplatz")), group("Bellevue"))
    }

    @Test fun aSharedRowIsNamedAfterTheNextOneAndKeepsItsPlace() {
        val all = runs("Bäckeranlage", "17:30:00").filter { it.terminal in setOf("Hardturm", "Zoo", "Kirche Fluntern") }
        fun order(first: String) = listOf(stop("Bäckeranlage", 200.0, *(all.sortedBy { it.terminal != first }.mapIndexed { i, d -> d.copy(planned = t("17:40:00") + i * 60) }.toTypedArray())))
        for (first in listOf("Zoo", "Kirche Fluntern")) {
            val rows = buildBoard(order(first), t("17:28:30"))[0].rows
            assertEquals(listOf("Hardturm", first), rows.map { it.terminal }); assertEquals(1, rows[1].then.size)
        }
    }

    @Test fun aRareRunDoesNotPushTheUsualTwoApart() {
        val all = runs("Bäckeranlage", "17:40:00").filter { it.line == "8" && it.terminal != "Langmauerstrasse" }
        val s = stop("Bäckeranlage", 200.0, *(all + all.filter { it.terminal != "Wollishoferplatz" }.map { it.copy(trip = it.trip + "b", planned = it.planned + 600) }).toTypedArray())
        assertEquals(listOf("Hardturm", "Kirche Fluntern", "Wollishoferplatz"), buildBoard(listOf(s), t("17:28:30"))[0].rows.map { it.terminal }.map { if (it == "Zoo") "Kirche Fluntern" else it })
    }

    @Test fun fullWidthRowsWheneverTheyFit() {
        val row = Row("Zoo", listOf("8"), Type.TRAM, Show("8", "5", 0), false, null, emptyList())
        fun board(vararg n: Int) = n.mapIndexed { i, k -> StopBoard("$i", "$i", 4, List(k) { row }, if (i == 2) Note(listOf("8"), listOf(Type.TRAM), "closer") else null) }
        assertEquals(Fit(1, 56, "large", false), fit(board(4, 6, 0), 844))
        assertEquals(Fit(1, 47, "compact", false), fit(board(6, 6, 0), 844))
        assertEquals(2, fit(board(7, 6, 0), 844).columns); assertEquals(2, fit(board(4, 5, 0), 640).columns)
    }

    @Test fun topOfThePolybahnIsNotOffered() {
        fun at(to: String, category: String, number: String, m: String) =
            """{"stationboard":[{"category":"$category","number":"$number","to":"$to","stop":{"departure":"2026-12-30T10:$m:00+0100","delay":null}}]}"""
        val near = Api.readNearby(JsonReader(File(root, "fixtures/locations-zaehringerplatz.json").reader())).stops
        val got = selectStops(near.map {
            it to departures(JSONObject(when (it.id) {
                "8503499" -> at("Zürich Polyterrasse", "FUN", "24", "05"); "8503500" -> at("Zürich Central (Polybahn)", "FUN", "24", "05")
                else -> at("Zürich, Test ${it.id}", "T", "4", "10")
            }))
        }, t("10:02:30"))
        assertEquals(listOf("Polybahn", "Central", "ETH/Unispital"), got.map { it.name })
    }

    @Test fun positionAlongARealTram() {
        val trip = Api.readTrip(JsonReader(File(root, "fixtures/trip-tram-15.json").reader()))!!
        val mine = trip.indexOf("8588078", 0)
        fun at(time: String) = locate(trip, mine, t(time))
        assertEquals("Waiting at Bucheggplatz, about to leave", at("10:06:30").text)
        assertEquals("At Ottikerstrasse", at("10:12:30").text); assertEquals(3, at("10:12:30").stopsBefore)
        assertEquals("Between Haldenegg and Central", at("10:15:30").text); assertEquals(mine - .5, at("10:15:30").along, 1e-9)
        assertEquals(0, at("10:15:30").stopsBefore)
        assertEquals("At your stop", at("10:16:20").text); assertEquals(Going.GONE, at("10:17:00").state)
        var last = -1.0
        for (s in t("10:06:00")..t("10:17:00")) { val a = locate(trip, mine, s).along; assertTrue(a >= last); last = a }
    }

    @Test fun cancelledTripsStayOffTheBoard() {
        val s = fixture("lake").stops[0]
        val one = s.departures.first { it.terminal == "Hardturm" && it.at > t("10:02:30") }
        val board = buildBoard(listOf(s.with(s.departures.map { if (it === one) it.copy(cancelled = true) else it })), t("10:02:30"))
        assertEquals("12", board[0].rows.first { it.terminal == "Hardturm" }.next.text)
    }

    @Test fun timesAndNames() {
        assertEquals(java.time.OffsetDateTime.parse("2026-12-30T10:02:30+01:00").toEpochSecond(), t("10:02:30"))
        for (iso in listOf("2024-02-29T23:59:59+0100", "2027-01-01T00:00:00+0100", "2026-07-01T12:30:00+0200", "2026-03-01T00:00:00+01:00"))
            assertEquals(java.time.OffsetDateTime.parse(iso.replace(Regex("(\\d\\d)(\\d\\d)$"), "$1:$2")).toEpochSecond(), seconds(iso))
        assertEquals("10:02", clock(t("10:02:30"))); assertEquals("09:05", clock(seconds("2026-07-01T09:05:00+0200")))
        assertEquals("Lindt & Sprüngli", shortName("Zürich, Lindt & Sprüngli")); assertEquals("Kilchberg Neuweid", shortName("Kilchberg ZH, Neuweid"))
        assertEquals("Bahnhof Enge", shortName("Zürich Enge, Bahnhof")); assertEquals("Horgen", shortName("Horgen (See)")); assertEquals("Zürichbergstrasse", shortName("Zürich, Zürichbergstrasse"))
        assertEquals("Hirschengraben", Api.street("Hirschengraben 84, Zürich")); assertEquals("Rue 12a Est", Api.street("Rue 12a Est"))
    }

    @Test fun snapshotSurvivesTheDisk() {
        val s = fixture("lake"); val f = File.createTempFile("board", null)
        s.write(f); val r = Snapshot.read(f)!!
        assertEquals(s.stops.map { it.departures }, r.stops.map { it.departures })
        val w = s.with(listOf(s.stops[0].with(runs("Kalkbreite", "17:10:00"))), 0); w.write(f); assertEquals(w.stops[0].departures, Snapshot.read(f)!!.stops[0].departures); s.write(f)
        assertEquals(s.place, r.place); assertEquals(s.updatedAt, r.updatedAt)
        f.writeText("nonsense"); assertNull(Snapshot.read(f))
    }

    @Test fun oldDataShowsClockTimes() {
        val b = buildBoard(fixture("lake").stops, t("10:02:30"), clockOnly = true)
        for (r in b.flatMap { it.rows }) { assertTrue(r.next.text.contains(':')); assertFalse(r.leaveNow) }
    }

    @Test fun nearbyWithoutAsking() {
        assertEquals("Central", shortName(Data.near(47.3768, 8.5439).first { it.icon == "tram" }.raw))
        assertEquals("Limmatplatz", shortName(Data.search("limmatpl").first().raw))
    }

    /** The API was seen to leave these out: tram 2 at Bellevue, planned 14:49, came at 14:55. */
    @Test fun lateVehicleStaysUntilItHasLeft() {
        val now = seconds("2026-12-30T14:51:17+0100")
        fun tram(planned: String, late: Int) = Departure("2", Type.TRAM, null, null, "Schlieren Geissweid", seconds("2026-12-30T$planned:00+0100"), late, true)
        val late = tram("14:49", 6); val gone = tram("14:48", 1); val atStop = tram("14:51", 0); val next = tram("14:57", 0)
        val list = Api.stillToCome(listOf(gone, late, atStop, next), now)
        assertEquals(listOf(late, atStop, next), list)
        val row = buildBoard(listOf(Stop("1", "Bellevue", 50.0, 0.0, 0.0, list)), now)[0].rows[0]
        assertEquals(Show("2", "3", 6), row.next)
    }

    @Test fun datesForTheApiAreInZurichTime() {
        assertEquals("2026-12-30 14:31", dateAndTime(seconds("2026-12-30T14:31:17+0100")))
        assertEquals("2026-12-31 23:50", dateAndTime(seconds("2027-01-01T00:10:00+0100") - 1200))
        assertEquals("2026-07-01 08:00", dateAndTime(seconds("2026-07-01T08:00:00+0200")))
    }
}
