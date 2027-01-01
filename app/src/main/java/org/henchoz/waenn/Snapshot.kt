package org.henchoz.waenn

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/** Everything the board needs, kept on disk so the next start opens with it in the first frame. */
class Snapshot(
    val place: String, val lat: Double, val lon: Double,
    val updatedAt: Long, val selectedAt: Long,
    val stops: List<Stop>, val candidates: List<Candidate>,
    val quiet: Boolean, // nothing leaves nearby in the next hour, this is the next departure after that
    val chosen: Boolean, // the person picked this stop by name, so don't follow their location
) {
    fun with(stops: List<Stop>, updatedAt: Long) = Snapshot(place, lat, lon, updatedAt, selectedAt, stops, candidates, quiet, chosen)

    fun write(file: File) {
        val bytes = ByteArrayOutputStream(16384)
        DataOutputStream(bytes).run {
            writeInt(VERSION); writeUTF(place); writeDouble(lat); writeDouble(lon); writeLong(updatedAt); writeLong(selectedAt)
            writeBoolean(quiet); writeBoolean(chosen)
            val runs = stops.flatMap { s -> s.departures.map { it.stops } }.distinct() // most departures share a few
            val index = runs.withIndex().associate { it.value to it.index }
            writeInt(runs.size); for (r in runs) { writeInt(r.size); r.forEach(::writeUTF) }
            writeInt(stops.size)
            for (s in stops) {
                writeUTF(s.id); writeUTF(s.name); writeDouble(s.metres); writeDouble(s.lat); writeDouble(s.lon); writeInt(s.departures.size)
                for (d in s.departures) {
                    writeUTF(d.line); writeByte(d.type.ordinal); writeUTF(d.trip ?: ""); writeUTF(d.date ?: ""); writeUTF(d.terminal)
                    writeLong(d.planned); writeInt(d.late); writeBoolean(d.live); writeBoolean(d.cancelled); writeInt(index.getValue(d.stops))
                }
            }
            writeInt(candidates.size)
            for (c in candidates) { writeUTF(c.id); writeUTF(c.raw); writeDouble(c.metres); writeDouble(c.lat); writeDouble(c.lon); writeUTF(c.icon ?: "") }
        }
        val temp = File(file.path + ".new")
        temp.writeBytes(bytes.toByteArray())
        temp.renameTo(file) // never a half-written file
    }

    companion object {
        private const val VERSION = 2

        fun read(file: File): Snapshot? = try {
            DataInputStream(file.readBytes().inputStream()).run {
                if (readInt() != VERSION) return null
                val place = readUTF(); val lat = readDouble(); val lon = readDouble(); val updated = readLong(); val selected = readLong()
                val quiet = readBoolean(); val chosen = readBoolean()
                val types = Type.entries
                val runs = List(readInt()) { List(readInt()) { readUTF() } }
                val stops = List(readInt()) {
                    val id = readUTF(); val name = readUTF(); val m = readDouble(); val y = readDouble(); val x = readDouble()
                    Stop(id, name, m, y, x, List(readInt()) {
                        Departure(readUTF(), types[readByte().toInt()], readUTF().ifEmpty { null }, readUTF().ifEmpty { null }, readUTF(),
                            readLong(), readInt(), readBoolean(), readBoolean(), runs[readInt()])
                    })
                }
                val candidates = List(readInt()) { Candidate(readUTF(), readUTF(), readDouble(), readDouble(), readDouble(), readUTF().ifEmpty { null }) }
                Snapshot(place, lat, lon, updated, selected, stops, candidates, quiet, chosen)
            }
        } catch (_: Exception) { null } // missing or damaged: start without it
    }
}
