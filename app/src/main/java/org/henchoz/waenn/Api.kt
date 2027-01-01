package org.henchoz.waenn

import android.util.JsonReader
import android.util.JsonToken
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** The three calls to transport.opendata.ch, read as a stream. docs/DATA.md has the details and the traps. */
object Api {
    private const val BASE = "https://transport.opendata.ch/v1/"
    private const val FIELDS = "&showCancelled=1&fields[]=stationboard/category&fields[]=stationboard/number&fields[]=stationboard/to" +
        "&fields[]=stationboard/trip&fields[]=stationboard/stop/departure&fields[]=stationboard/stop/delay&fields[]=stationboard/cancelled" +
        "&fields[]=stationboard/passList/station/name"

    class Nearby(val place: String?, val stops: List<Candidate>)

    fun nearby(lat: Double, lon: Double): Nearby = get("locations?x=${round(lat)}&y=${round(lon)}", ::readNearby)

    fun search(text: String): List<Candidate> = get("locations?type=station&query=" + enc(text), ::readNearby).stops

    /**
     * The API leaves out a vehicle once its planned time has passed, even if it is late and still to come.
     * So ask from [LATEST_SECONDS] back, and drop what has really left. The limit covers those extra minutes too.
     */
    fun departures(id: String, boat: Boolean, now: Long = System.currentTimeMillis() / 1000): List<Departure> = stillToCome(get(
        "stationboard?id=${enc(id)}&datetime=${enc(dateAndTime(now - LATEST_SECONDS))}&limit=${if (boat) 40 else 180}$FIELDS", ::readDepartures), now)

    /** Keeps the last minute, for the vehicle that is standing at the stop. */
    fun stillToCome(all: List<Departure>, now: Long) = all.filter { it.at > now - 60 }

    /** Vehicles later than this are missed. */
    private const val LATEST_SECONDS = 20 * 60L

    fun trip(id: String, date: String?): Trip? = get("trip?id=${enc(id)}" + if (date != null) "&date=$date" else "", ::readTrip)

    /** About 10 m: enough to find stops, and no more than the service needs to know. */
    private fun round(v: Double) = (Math.round(v * 1e4) / 1e4).toString()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun <T> get(path: String, read: (JsonReader) -> T): T {
        val c = URL(BASE + path.replace("[]", "%5B%5D")).openConnection() as HttpURLConnection
        c.connectTimeout = 6000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Waenn")
        try {
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            // Read to the end and closed, not disconnected, so the connection is reused.
            c.inputStream.use { s ->
                val bytes = s.readBytes()
                return read(JsonReader(bytes.inputStream().reader()))
            }
        } catch (e: IOException) {
            c.errorStream?.use { it.readBytes() }
            throw e
        } catch (e: RuntimeException) { // not the shape we know
            throw IOException(e)
        }
    }

    private inline fun JsonReader.obj(field: (String) -> Unit) {
        if (peek() != JsonToken.BEGIN_OBJECT) { skipValue(); return }
        beginObject(); while (hasNext()) field(nextName()); endObject()
    }
    private inline fun JsonReader.list(item: () -> Unit) {
        if (peek() != JsonToken.BEGIN_ARRAY) { skipValue(); return }
        beginArray(); while (hasNext()) item(); endArray()
    }
    private fun JsonReader.text(): String? = if (peek() == JsonToken.NULL) { nextNull(); null } else nextString()
    private fun JsonReader.real(): Double? = if (peek() == JsonToken.NULL) { nextNull(); null } else nextDouble()
    private fun JsonReader.yes(): Boolean = if (peek() == JsonToken.BOOLEAN) nextBoolean() else { skipValue(); false }

    fun readNearby(r: JsonReader): Nearby {
        var place: String? = null
        val stops = ArrayList<Candidate>()
        r.obj { top ->
            if (top != "stations") r.skipValue() else r.list {
                var id: String? = null; var name: String? = null; var far = 0.0; var icon: String? = null; var lat = 0.0; var lon = 0.0
                r.obj {
                    when (it) {
                        "id" -> id = r.text()
                        "name" -> name = r.text()
                        "distance" -> far = r.real() ?: 0.0
                        "icon" -> icon = r.text()
                        "coordinate" -> r.obj { c -> when (c) { "x" -> lat = r.real() ?: 0.0; "y" -> lon = r.real() ?: 0.0; else -> r.skipValue() } }
                        else -> r.skipValue()
                    }
                }
                val n = name
                if (id == null) { if (place == null && n != null) place = street(n) } else if (n != null) stops.add(Candidate(id!!, n, far, lat, lon, icon))
            }
        }
        return Nearby(place, stops)
    }

    /** "Hirschengraben 84, Zürich" to "Hirschengraben". */
    fun street(address: String) = address.substringBefore(',').replace(Regex(" \\d+\\s?\\w?$"), "").trim()

    fun readDepartures(r: JsonReader): List<Departure> {
        val out = ArrayList<Departure>()
        val short = HashMap<String, String>(); val runs = HashMap<List<String>, List<String>>() // the same few runs, over and over
        r.obj { top ->
            if (top != "stationboard") r.skipValue() else r.list {
                var type: Type? = null; var line = ""; var to = ""; var trip: String? = null; var date: String? = null
                var at: String? = null; var delay: Double? = null; var cancelled = false; var pass: ArrayList<String>? = null
                r.obj {
                    when (it) {
                        "category" -> type = Type.of(r.text())
                        "number" -> line = r.text() ?: ""
                        "to" -> to = r.text() ?: ""
                        "cancelled" -> cancelled = r.yes()
                        "trip" -> r.obj { t -> when (t) { "id" -> trip = r.text(); "date" -> date = r.text(); else -> r.skipValue() } }
                        "stop" -> r.obj { s -> when (s) { "departure" -> at = r.text(); "delay" -> delay = r.real(); else -> r.skipValue() } }
                        "passList" -> r.list {
                            r.obj { p -> if (p == "station") r.obj { s -> if (s == "name") (pass ?: ArrayList<String>().also { l -> pass = l }).add(r.text() ?: "") else r.skipValue() } else r.skipValue() }
                        }
                        else -> r.skipValue()
                    }
                }
                val t = type; val time = at; val p = pass
                if (t != null && time != null) {
                    // A boat that ends where it starts is a round trip: name it after the stop in the middle.
                    val loop = p != null && p.size > 2 && p.first() == p.last()
                    out.add(Departure(line, t, trip, date, if (loop) shortName(p!![p.size / 2]) + " round trip" else shortName(to),
                        seconds(time), delay?.toInt() ?: 0, delay != null, cancelled,
                        if (p == null || t == Type.BOAT) emptyList() else p.drop(1).map { short.getOrPut(it) { shortName(it) } }.let { runs.getOrPut(it) { it } }))
                }
            }
        }
        return out
    }

    /** Null when the service doesn't know the trip, which happens with replacement buses. */
    fun readTrip(r: JsonReader): Trip? {
        var trip: Trip? = null
        r.obj { top ->
            if (top != "trips") r.skipValue() else r.list {
                val stops = ArrayList<TripStop>(); var cancelled = false; var last = Long.MIN_VALUE
                r.obj {
                    when (it) {
                        "cancelled" -> cancelled = r.yes()
                        "passList" -> r.list {
                            var id = ""; var name = ""; var lat = 0.0; var lon = 0.0
                            var arr: String? = null; var dep: String? = null; var arr2: String? = null; var dep2: String? = null
                            r.obj { f ->
                                when (f) {
                                    "station" -> r.obj { s ->
                                        when (s) {
                                            "id" -> id = r.text() ?: ""
                                            "name" -> name = shortName(r.text() ?: "")
                                            "coordinate" -> r.obj { c -> when (c) { "x" -> lat = r.real() ?: 0.0; "y" -> lon = r.real() ?: 0.0; else -> r.skipValue() } }
                                            else -> r.skipValue()
                                        }
                                    }
                                    "arrival" -> arr = r.text()
                                    "departure" -> dep = r.text()
                                    "prognosis" -> r.obj { p -> when (p) { "arrival" -> arr2 = r.text(); "departure" -> dep2 = r.text(); else -> r.skipValue() } }
                                    else -> r.skipValue()
                                }
                            }
                            val a = arr2 ?: arr; val d = dep2 ?: dep
                            if ((a ?: d) != null) {
                                // Predictions can contradict each other. Time only runs forward.
                                val arrive = maxOf(seconds((a ?: d)!!), last)
                                last = maxOf(seconds((d ?: a)!!), arrive)
                                stops.add(TripStop(id, name, lat, lon, arrive, last, seconds((dep ?: arr ?: d ?: a)!!)))
                            }
                        }
                        else -> r.skipValue()
                    }
                }
                if (trip == null && stops.isNotEmpty()) trip = Trip(stops, cancelled)
            }
        }
        return trip
    }
}
