package org.henchoz.waenn

// Where a vehicle is now, worked out from its stop times: a port of reference/position.mjs.
// There is no public GPS feed for these vehicles, so this is always an estimate.

class TripStop(val id: String, val name: String, val lat: Double, val lon: Double, val arrive: Long, val leave: Long, val planned: Long)
class Trip(val stops: List<TripStop>, val cancelled: Boolean)

enum class Going { WAITING, MOVING, STOPPED, GONE }

/** [along] is the place on the route: 3.5 is halfway between the fourth and the fifth stop. */
class Where(val state: Going, val along: Double, val stopsBefore: Int, val text: String)

/** Which of the trip's stops the person is walking to. A round trip passes the same stop twice, so the time decides. */
fun Trip.indexOf(stopId: String, planned: Long): Int {
    val exact = stops.indexOfFirst { it.id == stopId && it.planned == planned }
    return if (exact >= 0) exact else stops.indexOfFirst { it.id == stopId }
}

fun locate(trip: Trip, mine: Int, now: Long): Where {
    val all = trip.stops
    if (now >= all[mine].leave) return Where(Going.GONE, mine.toDouble(), 0, "Just left")
    if (now < all[0].leave) {
        if (mine == 0) return Where(Going.WAITING, 0.0, 0, "Starts here")
        val min = (all[0].leave - now) / 60
        return Where(Going.WAITING, 0.0, mine, "Waiting at ${all[0].name}, ${if (min > 0) "leaves in $min min" else "about to leave"}")
    }
    for (i in mine downTo 1) {
        val to = all[i]; val from = all[i - 1]
        if (now >= to.arrive) return Where(Going.STOPPED, i.toDouble(), mine - i, if (i == mine) "At your stop" else "At ${to.name}")
        if (now >= from.leave) {
            val p = minOf(1.0, (now - from.leave).toDouble() / maxOf(1L, to.arrive - from.leave))
            return Where(Going.MOVING, i - 1 + p, mine - i, "Between ${from.name} and ${to.name}")
        }
    }
    return Where(Going.STOPPED, 0.0, mine, "At ${all[0].name}")
}
