package org.henchoz.waenn

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/** Draws the fixtures at 390 × 844 with the clock at 10:02:30, next to the design. Images land in app/build/look. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xhdpi")
class LookTest {
    private val now = seconds("2026-12-30T10:02:30+0100")
    private val out = File(root, "app/build/look").apply { mkdirs() }

    /** A made-up run for the fixtures, which have no trips: the prototype's distances and speeds. */
    private fun run(stop: Stop, d: Departure): Live.Run {
        val r = Live.Run()
        if (d.type == Type.BOAT) { r.trip = Trip(listOf(at(stop.name, stop.id, d.at - 15, d.at, d), at("Horgen", "x", d.at + 1500, d.at + 1500, d)), false); return r }
        if (d.stops.isNotEmpty()) { r.trip = Trip((listOf(stop.name) + d.stops).mapIndexed { k, n -> at(n, if (k == 0) stop.id else n, d.at + 90 * k, d.at + 90 * k, d) }, false); return r }
        val route = Data.routes[d.line]!!.let { if (it.indexOf(d.terminal) < it.indexOf(stop.name)) it.reversed() else it }
        val i = route.indexOf(stop.name); val speed = if (d.type == Type.FUNICULAR) 2.2 else 5.0
        var t = d.at
        val before = ArrayList<TripStop>()
        var last = stop.name
        for (n in route.subList(0, i).reversed()) {
            val a = Data.stops[last]!!; val b = Data.stops[n]!!
            t -= (hypot((a[1] - b[1]) * 75280, (a[0] - b[0]) * 111200) / speed + 20).toLong()
            before.add(at(n, n, t - 20, t, d)); last = n
        }
        val all = before.reversed() + at(stop.name, stop.id, d.at - 15, d.at, d) + route.drop(i + 1).mapIndexed { k, n -> at(n, n, d.at + 90 * (k + 1), d.at + 90 * (k + 1), d) }
        r.trip = Trip(all, false); return r
    }
    private fun at(name: String, id: String, a: Long, l: Long, d: Departure): TripStop {
        val p = Data.stops[name] ?: doubleArrayOf(47.262, 8.5985)
        return TripStop(id, name, p[0], p[1], a, l, if (l == d.at) d.planned else l)
    }

    private fun draw(name: String, place: String, open: String? = null, soon: Boolean = false, settings: Boolean = false, change: (Snapshot) -> Snapshot = { it }): Bitmap {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        Look.init(activity)
        val s = change(fixture(place)); val screen = Screen(activity)
        screen.runOf = { d -> run(s.stops.first { d in it.departures }, d) }
        activity.setContentView(screen)
        fun lay() { screen.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY)); screen.layout(0, 0, 780, 1688) }
        fun show() = screen.show(s, Problem.NONE, doubleArrayOf(s.lat, s.lon), false, now)
        show(); lay()
        if (open != null) {
            val (line, to) = open.split('>')
            val b = buildBoard(s.stops, now).first { b -> b.rows.any { it.terminal == to && line in it.lines } }; val r = b.rows.first { it.terminal == to }
            val stop = s.stops.first { it.id == b.id }
            val d = stop.departures.filter { it.terminal == to && it.line == line && it.at > now }.sortedBy { it.at }
            screen.open(b, r, null, if (soon) d.first() else d.first { it.at - now >= stop.walk * 60 })
            lay(); show(); lay()
            screen.prepare().apply { animate().cancel(); translationY = 0f }
        }
        if (settings) { screen.openSettings(slide = false); lay() }
        val bitmap = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888)
        screen.draw(Canvas(bitmap))
        File(out, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return bitmap
    }

    /** The share of pixels that differ clearly. Browser and Android smooth text differently, so it is never zero. */
    private fun compare(name: String, limit: Double, got: Bitmap) {
        val want = BitmapFactory.decodeFile(File(root, "design/screenshots/$name.png").path)
        val a = IntArray(780 * 1688); val b = IntArray(a.size); got.getPixels(a, 0, 780, 0, 0, 780, 1688); want.getPixels(b, 0, 780, 0, 0, 780, 1688)
        val diff = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888); var n = 0
        for (i in a.indices) {
            val x = abs(Color.red(a[i]) - Color.red(b[i])) + abs(Color.green(a[i]) - Color.green(b[i])) + abs(Color.blue(a[i]) - Color.blue(b[i]))
            if (x > 120) { n++; a[i] = Color.RED } else a[i] = Color.rgb((Color.red(b[i]) + 510) / 3, (Color.green(b[i]) + 510) / 3, (Color.blue(b[i]) + 510) / 3)
        }
        diff.setPixels(a, 0, 780, 0, 0, 780, 1688)
        File(out, "$name.diff.png").outputStream().use { diff.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val share = 100.0 * n / a.size
        println("LOOK $name %.2f%%".format(share))
        assertTrue("$name differs by %.2f%%".format(share), share < limit)
    }

    private val limit = 4.0
    @Test fun lake() = compare("01-board-lake", limit, draw("01-board-lake", "lake"))
    @Test fun central() = compare("02-board-central-busiest", limit, draw("02-board-central-busiest", "central"))
    @Test fun hill() = compare("03-board-hill-quiet", limit, draw("03-board-hill-quiet", "hill"))
    @Test @Config(qualifiers = "w390dp-h844dp-night-xhdpi") fun centralDark() = compare("04-board-central-dark", limit, draw("04-board-central-dark", "central"))
    @Test fun cardLate() = compare("05-card-tram-late", limit, draw("05-card-tram-late", "lake", "9>Heuried"))
    @Test fun cardTwoLines() = compare("06-card-two-lines-one-terminal", limit, draw("06-card-two-lines-one-terminal", "central", "10>Bahnhofplatz/HB"))
    @Test fun cardBoat() = compare("07-card-boat", limit, draw("07-card-boat", "lake", fixtureBoat()))
    @Test @Config(qualifiers = "w390dp-h844dp-night-xhdpi") fun cardDark() = compare("08-card-tram-dark", limit, draw("08-card-tram-dark", "central", "4>Rehalp"))
    @Test fun cardLeaveNow() = compare("09-card-leave-now", limit, draw("09-card-leave-now", "hill", "33>Triemliplatz"))
    @Test fun cardTooSoon() = compare("10-card-too-soon", limit, draw("10-card-too-soon", "central", "13>Frankental", soon = true))
    private fun fixtureBoat() = fixture("lake").stops[1].departures.first { it.terminal == "Kilchberg round trip" }.line + ">Kilchberg round trip"

    @Test fun stale() { draw("20-stale", "lake") { it.with(it.stops, now - 100) }; draw("21-clock-only", "central") { it.with(it.stops, now - 400) } }

    /** Zoo, Kirche Fluntern and Langmauerstrasse in one row, 2 and 3 to Klusplatz in two. */
    @Test @Config(qualifiers = "w390dp-h844dp-night-xhdpi") fun sharedWays() {
        fun stop(name: String, metres: Double) = load("fixtures/runs.json").getJSONArray(name).let { a -> (0 until a.length()).map { a.getJSONArray(it).strings() } }.let { runs ->
            val p = Data.stops[name]!!
            Stop(name, name, metres, p[0], p[1], runs.flatMapIndexed { i, r -> (0..1).map { n ->
                Departure(r[0], if (r[0].length > 1) Type.BUS else Type.TRAM, "$name$i.$n", null, shortName(r[1]), now + 30 + (5 + 3 * i + 15 * n) * 60, i % 2, true, stops = r.drop(2).map(::shortName)) } })
        }
        draw("24-full-width-compact", "lake") { s -> s.with(listOf(stop("Bäckeranlage", 200.0), stop("Kalkbreite", 300.0), stop("Bellevue", 340.0)), now) }
        val change = { s: Snapshot -> s.with(listOf(stop("Bäckeranlage", 200.0), stop("Kalkbreite", 300.0)), now) }
        draw("22-shared-ways", "lake", change = change)
        val first = buildBoard(change(fixture("lake")).stops, now)[0].rows.first { it.lines == listOf("8") && it.terminal != "Hardturm" && it.terminal != "Wollishoferplatz" }
        draw("23-shared-ways-card", "lake", "8>${first.terminal}", change = change)
    }

    /** The choice wins over the phone, which is light here, and the other way round. */
    @Test fun settings() = settings("25-settings", Mode.DARK, true)
    @Test @Config(qualifiers = "w390dp-h844dp-night-xhdpi") fun settingsLight() = settings("26-settings-light", Mode.LIGHT, false)
    @Test @Config(sdk = [30]) fun settingsAndroid11() = settings("27-settings-android-11", Mode.DARK, true)
    private fun settings(name: String, mode: Mode, dark: Boolean) {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertEquals(Mode.SYSTEM, Mode.of(activity))
        Look.init(activity); assertEquals(!dark, Look.dark)
        Mode.choose(activity, mode); assertEquals(mode, Mode.of(activity))
        draw(name, "lake", settings = true); assertEquals(dark, Look.dark)
    }

    @Test fun states() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get(); Look.init(activity)
        for (p in listOf(null, Problem.NO_PERMISSION, Problem.OFFLINE)) {
            val screen = Screen(activity); activity.setContentView(screen)
            screen.show(null, p ?: Problem.NONE, null, false, now)
            screen.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY)); screen.layout(0, 0, 780, 1688)
            val b = Bitmap.createBitmap(780, 1688, Bitmap.Config.ARGB_8888); screen.draw(Canvas(b))
            File(out, "30-${p ?: "loading"}.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
