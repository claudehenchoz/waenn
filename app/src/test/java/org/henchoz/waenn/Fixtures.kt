package org.henchoz.waenn

import android.util.JsonReader
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

val root = File(System.getProperty("waenn.root")!!)
fun load(name: String) = JSONObject(File(root, name).readText())
fun departures(response: JSONObject) = Api.readDepartures(JsonReader(response.toString().reader()))
fun JSONArray.objects() = (0 until length()).map(::getJSONObject)

fun fixture(place: String): Snapshot {
    val f = load("fixtures/$place.json"); val you = f.getJSONArray("you"); val now = seconds(f.getString("now"))
    val stops = f.getJSONArray("stops").objects().map {
        val name = it.getString("name"); val at = Data.stops[name] ?: doubleArrayOf(you.getDouble(0), you.getDouble(1))
        Stop(it.optString("id", name).ifEmpty { name }, name, it.getDouble("metres"), at[0], at[1], departures(it.getJSONObject("response")))
    }
    return Snapshot(f.getString("place"), you.getDouble(0), you.getDouble(1), now, now, stops, emptyList(), quiet = false, chosen = false)
}
fun JSONArray.strings() = (0 until length()).map(::getString)
