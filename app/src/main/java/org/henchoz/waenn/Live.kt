package org.henchoz.waenn

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.io.File
import java.io.IOException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

enum class Problem { NONE, NO_PERMISSION, LOCATION_OFF, NO_FIX, OFFLINE, NOTHING }

const val FRESH_SECONDS = 120 // a board this young opens straight away
const val REFRESH_SECONDS = 30
const val STALE_SECONDS = 90
const val CLOCK_ONLY_SECONDS = 300
private const val MOVED_METRES = 50.0

/**
 * Location, departures and vehicle runs, kept up to date while the app is visible and never in the background.
 * All state lives on the main thread. Only requests and file writes happen elsewhere.
 */
@SuppressLint("StaticFieldLeak") // the application context
object Live {
    var board: Snapshot? = null; private set
    var problem = Problem.NONE; private set
    var you: DoubleArray? = null; private set
    var approximate = false; private set
    var changed: () -> Unit = {}

    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private val net = ThreadPoolExecutor(6, 6, 20, TimeUnit.SECONDS, LinkedBlockingQueue()).apply { allowCoreThreadTimeOut(true) }
    private val file get() = File(app.filesDir, "board")
    private var visible = false
    private var old: Snapshot? = null // too old to open with, still better than nothing when offline
    private var job: Job? = null
    private var refreshing = false
    private var lastAttempt = 0L
    private var failed = false

    private fun now() = System.currentTimeMillis() / 1000

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        val s = Snapshot.read(file) ?: return // a few KB, read in about a millisecond
        if (now() - s.updatedAt in 0..FRESH_SECONDS) show(s) else old = s
    }

    private fun show(s: Snapshot) {
        board = s; old = null; problem = Problem.NONE
        if (you == null || s.chosen) you = doubleArrayOf(s.lat, s.lon)
    }

    // ---- Coming and going -------------------------------------------------------------------------------------

    fun start() {
        visible = true
        val b = board
        // Back after a while: the same rule as for a new start.
        if (b != null && now() - b.updatedAt > FRESH_SECONDS) { old = b; board = null }
        if (board == null) anchor = null else if (now() - lastAttempt > 10) lastAttempt = 0
        if ((b ?: old)?.chosen == true) reload() else locate()
        changed()
    }

    fun stop() {
        visible = false
        stopLocating()
    }

    /** Called every second while visible. */
    fun tick() {
        val t = now()
        val b = board
        val wait = if (failed) 10 else if (b != null && b.quiet) 120 else REFRESH_SECONDS
        if (!visible || job != null || refreshing || t - lastAttempt < wait) return
        val a = anchor
        when {
            b == null -> if (problem == Problem.OFFLINE) reload()
            a != null && metres(a[0], a[1], b.lat, b.lon) > MOVED_METRES -> load(a[0], a[1], null, b.chosen) // moved on, but that failed
            b.quiet || t - b.selectedAt > 600 -> load(b.lat, b.lon, b.place, b.chosen, b.candidates)
            else -> refresh(b)
        }
    }

    // ---- Where the person is ----------------------------------------------------------------------------------

    private val manager get() = app.getSystemService(LocationManager::class.java)
    private var locating = false
    private var lastFix: Location? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) = fix(l)
        override fun onProviderDisabled(provider: String) {}
        override fun onProviderEnabled(provider: String) {}
        @Deprecated("Needed on Android 10") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private fun age(l: Location) = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000_000

    private fun granted(p: String) = app.checkSelfPermission(p) == PERMISSION_GRANTED

    /** Finds the location, and again when the place name is tapped. */
    @SuppressLint("MissingPermission")
    fun locate(again: Boolean = false) {
        if (!granted(ACCESS_COARSE_LOCATION) && !granted(ACCESS_FINE_LOCATION)) return trouble(Problem.NO_PERMISSION)
        approximate = !granted(ACCESS_FINE_LOCATION)
        val m = manager
        if (!m.isLocationEnabled) return trouble(Problem.LOCATION_OFF)
        if (problem != Problem.OFFLINE) problem = Problem.NONE
        if (again) { stopLocating(); lastFix = null; anchor = null; if (board?.chosen == true) board = null }

        val providers = m.allProviders
        val last = providers.mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }
            .filter { age(it) < 86400 }.minByOrNull { age(it) + it.accuracy / 10 }
        if (last != null && !again && age(last) < 120 && last.accuracy < 150) fix(last)
        else {
            // Most likely they are where they were. Asking now also opens the connection while the location is found.
            val (y, x) = last?.let { it.latitude to it.longitude } ?: (board ?: old)?.let { it.lat to it.lon } ?: (47.3768 to 8.5439)
            prefetch(y, x)
        }
        if (!locating) {
            locating = true
            val fused = Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in providers
            val use = if (fused) listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                else listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            for (p in use) if (p in providers) runCatching { m.requestLocationUpdates(p, 5000L, 10f, listener, Looper.getMainLooper()) }
        }
        main.removeCallbacks(giveUp)
        main.postDelayed({ // rather roughly right than nothing
            if (visible && lastFix == null && last != null && age(last) < 1800) fix(last)
        }, 4000)
        main.postDelayed(giveUp, 12000)
    }

    private val giveUp = Runnable { if (visible && lastFix == null && board?.chosen != true && job == null) trouble(Problem.NO_FIX) }

    private fun stopLocating() {
        if (locating) manager.removeUpdates(listener)
        locating = false
        main.removeCallbacks(giveUp)
    }

    private fun fix(l: Location) {
        if (board?.chosen == true || job?.chosen == true) return
        val b = lastFix
        if (b != null && l.accuracy > 60 && l.accuracy > b.accuracy * 1.5 && age(b) < 60) return // a worse guess
        lastFix = l
        you = doubleArrayOf(l.latitude, l.longitude)
        val a = anchor
        if (a == null || metres(a[0], a[1], l.latitude, l.longitude) > maxOf(MOVED_METRES, minOf(l.accuracy.toDouble(), 500.0))) load(l.latitude, l.longitude, null, false)
        else changed()
    }

    private fun trouble(p: Problem) {
        problem = p
        if (p != Problem.NOTHING && p != Problem.NO_PERMISSION) old?.let { o ->
            // The last board, clearly marked as old, unless the person is somewhere else by now.
            val y = lastFix
            if (now() - o.updatedAt < LOOK_AHEAD_SECONDS && (y == null || metres(o.lat, o.lon, y.latitude, y.longitude) < 300)) { show(o); problem = p }
        }
        changed()
    }

    // ---- Choosing the stops -----------------------------------------------------------------------------------

    private class Job(val lat: Double, val lon: Double, var place: String?, val chosen: Boolean) {
        var candidates: List<Candidate>? = null
        val asked = HashSet<String>()
        val got = HashMap<String, List<Departure>?>()
        var wanted = 6
        var unanswered = false
    }

    private var anchor: DoubleArray? = null
    private val recent = HashMap<String, Pair<Long, List<Departure>>>()

    fun choose(c: Candidate) {
        stopLocating()
        board = null; old = null; problem = Problem.NONE
        load(c.lat, c.lon, shortName(c.raw), true)
        changed()
    }

    fun search(text: String, done: (List<Candidate>) -> Unit) {
        net.execute {
            val r = try { Api.search(text).filter { it.usable } } catch (_: IOException) { emptyList() }
            main.post { done(r) }
        }
    }

    fun reload() {
        val b = board ?: old
        val a = anchor
        when {
            b != null && b.chosen -> load(b.lat, b.lon, b.place, true)
            a != null -> load(a[0], a[1], null, false)
            else -> locate(true)
        }
    }

    private fun prefetch(lat: Double, lon: Double) = net.execute {
        val list = Data.near(lat, lon).filter { it.usable }.take(4)
        for (c in list) net.execute { runCatching { Api.departures(c.id, c.icon == "ship") }.onSuccess { d -> main.post { recent[c.id] = now() to d } } }
    }

    private fun load(lat: Double, lon: Double, place: String?, chosen: Boolean, known: List<Candidate>? = null) {
        val j = Job(lat, lon, place, chosen)
        job = j; anchor = doubleArrayOf(lat, lon); lastAttempt = now()
        if (problem != Problem.OFFLINE) problem = Problem.NONE
        val same = (board ?: old)?.takeIf { it.chosen == chosen && metres(it.lat, it.lon, lat, lon) < MOVED_METRES && now() - it.selectedAt < 6 * 3600 }
        val list = known ?: same?.candidates
        if (list != null) { // been here before: straight to the departures
            j.candidates = list
            if (j.place == null) j.place = same?.place
            advance(j)
        } else {
            net.execute {
                // The stops that are probably nearby, asked for at the same time as what is nearby. Saves a round trip.
                val guess = Data.near(lat, lon)
                main.post { if (job === j && j.candidates == null) guess.filter { it.usable }.take(5).forEach { ask(j, it) } }
                val r = try { Api.nearby(lat, lon) } catch (_: IOException) { null }
                main.post {
                    if (job === j) {
                        if (j.place == null) j.place = r?.place
                        j.unanswered = r == null
                        j.candidates = r?.stops?.takeIf { it.isNotEmpty() } ?: guess
                        advance(j)
                    }
                }
            }
        }
        // On a slow connection show the last board after a moment, marked as old.
        main.postDelayed({ if (job === j && board == null && old != null) trouble(problem) }, 3000)
    }

    private fun ask(j: Job, c: Candidate) {
        if (!j.asked.add(c.id)) return
        val r = recent[c.id]
        if (r != null && now() - r.first < 20) { j.got[c.id] = r.second; return }
        net.execute {
            val d = fetch(c.id, c.icon == "ship")
            main.post { if (d != null) recent[c.id] = now() to d; if (job === j) { j.got[c.id] = d; advance(j) } }
        }
    }

    private fun fetch(id: String, boat: Boolean): List<Departure>? {
        repeat(2) { try { return Api.departures(id, boat) } catch (_: IOException) {} }
        return null
    }

    private fun advance(j: Job) {
        val usable = (j.candidates ?: return).filter { it.usable }
        val slice = usable.take(j.wanted)
        slice.forEach { ask(j, it) }
        // As soon as the closest ones settle it, there is no need to wait for the others.
        val ready = slice.takeWhile { it.id in j.got }
        val known = ready.mapNotNull { c -> j.got[c.id]?.let { c to it } }
        val t = now()
        val stops = selectStops(known, t)
        if (stops.size < 3) {
            if (ready.size < slice.size) return
            if (j.wanted < usable.size) { j.wanted += 4; return advance(j) }
        }
        job = null
        failed = ready.any { j.got[it.id] == null }
        if (stops.isEmpty() && (failed || j.unanswered)) { failed = true; return trouble(Problem.OFFLINE) }
        val quiet = stops.isEmpty()
        val shown = if (!quiet) stops else known.firstNotNullOfOrNull { (c, all) ->
            all.filter { !it.cancelled && it.at > t && it.at - t < LOOK_AHEAD_SECONDS }.minByOrNull { it.at }
                ?.let { listOf(Stop(c.id, shortName(c.raw), c.metres, c.lat, c.lon, listOf(it))) }
        } ?: run { board = null; old = null; return trouble(Problem.NOTHING) }
        publish(Snapshot(j.place ?: shown[0].name, j.lat, j.lon, t, t, shown, j.candidates!!, quiet, j.chosen))
        if (recent.size > 60) recent.entries.removeAll { t - it.value.first > 60 }
    }

    private fun refresh(b: Snapshot) {
        refreshing = true; lastAttempt = now()
        val got = arrayOfNulls<List<Departure>>(b.stops.size)
        var left = got.size
        b.stops.forEachIndexed { i, s ->
            net.execute {
                val d = fetch(s.id, s.departures.any { it.type == Type.BOAT })
                main.post {
                    got[i] = d
                    if (--left == 0) {
                        refreshing = false
                        failed = got.any { it == null }
                        if (board?.stops === b.stops && got.any { it != null }) {
                            publish(b.with(b.stops.mapIndexed { n, old -> got[n]?.let(old::with) ?: old }, if (failed) b.updatedAt else now()))
                        }
                    }
                }
            }
        }
    }

    private fun publish(s: Snapshot) {
        show(s)
        net.execute { synchronized(this) { runCatching { s.write(file) } } }
        changed()
    }

    // ---- One vehicle's run ------------------------------------------------------------------------------------

    /** [trip] is null while loading, and stays null when [missing]. */
    class Run { var trip: Trip? = null; var missing = false; var failed = false; var asked = 0L; var busy = false }

    private val runs = HashMap<String, Run>()

    fun run(d: Departure): Run {
        val id = d.trip ?: return Run().apply { missing = true }
        if (runs.size > 24) runs.entries.removeAll { now() - it.value.asked > 120 }
        val r = runs.getOrPut(id) { Run() }
        val wait = if (r.trip == null && !r.missing) 10 else REFRESH_SECONDS
        if (!r.busy && now() - r.asked >= wait) {
            r.busy = true; r.asked = now()
            net.execute {
                val got = try { Result.success(Api.trip(id, d.date)) } catch (e: IOException) { Result.failure(e) }
                main.post {
                    r.busy = false; r.failed = got.isFailure
                    got.onSuccess { r.trip = it ?: r.trip; r.missing = r.trip == null }
                    changed()
                }
            }
        }
        return r
    }
}
