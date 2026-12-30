package org.henchoz.waenn

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** A place in metres around the middle of Zürich, y down. Small numbers, so floats are exact enough. */
class Spot(val x: Float, val y: Float)
fun spot(lat: Double, lon: Double) = Spot(((lon - 8.54) * 75280).toFloat(), ((47.37 - lat) * 111200).toFloat())

/** Lake, rivers and the grey network, built once and off the main thread. */
class Ground private constructor() {
    val lake = path(points(Raw.LAKE)).apply { close() }
    val limmat = path(points(Raw.LIMMAT))
    val sihl = path(points(Raw.SIHL))
    private val routes = Data.routes.mapValues { (_, names) -> path(names.mapNotNull { Data.stops[it]?.let { p -> spot(p[0], p[1]) } }) }
    fun network(without: String) = Path().apply { routes.forEach { (line, p) -> if (line != without) addPath(p) } }

    private fun points(raw: String) = raw.split(' ').map { val (a, b) = it.split(','); spot(a.toDouble(), b.toDouble()) }

    companion object {
        val it by lazy { Ground() }
        fun path(p: List<Spot>) = Path().apply { p.forEachIndexed { i, s -> if (i == 0) moveTo(s.x, s.y) else lineTo(s.x, s.y) } }
    }
}

/** How a line is drawn on the map and in the lanes. The plate itself never changes. */
class Stroke(line: String, type: Type) {
    private val back = Look.of(line, type).back
    private val r = back shr 16 and 255; private val g = back shr 8 and 255; private val b = back and 255
    private val light = (r * .3f + g * .59f + b * .11f) / 255
    private val mix = if (!Look.dark) 0f else if (light < .15f) .72f else if (light < .45f) .38f else 0f
    val color = (255 shl 24) or (up(r) shl 16) or (up(g) shl 8) or up(b)
    val pale = !Look.dark && light > .6f
    private fun up(v: Int) = (v + (255 - v) * mix).roundToInt()
}

/** The vehicle as a small plate on the map and in the lanes. */
fun marker(c: Canvas, line: String, type: Type, x: Float, y: Float, h: Float, edge: Int, size: Float) {
    val ink = Look.of(line, type)
    val w = if (type == Type.BOAT) 30f else if (line.length > 2) 40f else 28f
    val r = if (type == Type.BUS) 14f else if (type == Type.FUNICULAR) 2f else 5f
    c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, r, r, Look.fill(ink.back))
    c.drawRoundRect(x - w / 2, y - h / 2, x + w / 2, y + h / 2, r, r, Look.stroke(edge, 2.5f))
    if (type == Type.BOAT) Look.ship(c, x, y, 1f)
    else { val p = Look.text(size, 700, ink.text); c.drawText(line, x - p.measureText(line) / 2, y + 5.5f, p) }
}

class MapView(context: Context) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private val base = Base(context)
    private val pulse = object : DpView(context) { override fun draw(c: Canvas, w: Float, h: Float) = c.drawCircle(w / 2, h / 2, 17f, Look.fill(Look.of(line, type).back)) }
    private val vehicle = object : DpView(context) { override fun draw(c: Canvas, w: Float, h: Float) = marker(c, line, type, w / 2, h / 2, 28f, -1, 16f) }

    private var line = ""; private var type = Type.TRAM
    private var trip: Trip? = null
    private var route: List<Spot> = emptyList()
    private var mine = 0
    private var stop = Spot(0f, 0f); private var you = Spot(0f, 0f); private var stopName = ""
    private var key = ""
    private var along = -1.0
    private var slide: ValueAnimator? = null
    private var beat: ObjectAnimator? = null
    private val motion get() = ValueAnimator.areAnimatorsEnabled()

    init {
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, 16 * d) }
        addView(base); addView(pulse); addView(vehicle)
        pulse.alpha = 0f
    }

    /** Called every second. The vehicle slides to its new place, and holds still rather than move backwards. */
    fun set(key: String, line: String, type: Type, trip: Trip?, mine: Int, target: Double, stop: Spot, stopName: String, you: Spot) {
        val other = key != this.key
        if (other) { this.key = key; along = -1.0; slide?.cancel(); if (line != this.line || base.net == null) base.net = null }
        this.line = line; this.type = type; this.stop = stop; this.stopName = stopName; this.you = you; this.mine = mine
        if (trip !== this.trip || other) {
            val first = this.trip == null || other
            this.trip = trip
            route = trip?.stops?.map { spot(it.lat, it.lon) } ?: emptyList()
            base.path = Ground.path(route)
            vehicle.visibility = if (trip == null) INVISIBLE else VISIBLE
            pulse.visibility = vehicle.visibility
            vehicle.invalidate(); pulse.invalidate()
            if (first) along = -1.0
        }
        if (trip != null) {
            if (along < 0 || !motion) { slide?.cancel(); along = maxOf(along, target); base.labels = null; place(true) }
            else if (target > along) {
                slide?.cancel()
                val from = along
                base.labels = null
                slide = ValueAnimator.ofFloat(0f, 1f).apply {
                    duration = 1000; interpolator = LinearInterpolator()
                    addUpdateListener { along = from + (target - from) * it.animatedFraction; place(false) }
                    start()
                }
            } else place(true)
        } else place(true)
        if (trip != null && beat == null && motion && isAttachedToWindow) beat = ObjectAnimator.ofPropertyValuesHolder(pulse,
            PropertyValuesHolder.ofFloat(SCALE_X, .7f, 1.9f), PropertyValuesHolder.ofFloat(SCALE_Y, .7f, 1.9f), PropertyValuesHolder.ofFloat(ALPHA, .55f, 0f)).apply {
            duration = 1800; repeatCount = ValueAnimator.INFINITE; interpolator = DecelerateInterpolator(); start()
        }
    }

    fun rest() { slide?.cancel(); slide = null; beat?.cancel(); beat = null; pulse.alpha = 0f; key = ""; trip = null; base.net = null }

    private fun at(a: Double): Spot {
        val i = a.toInt().coerceIn(0, route.size - 1); val p = route[i]; val q = route.getOrElse(i + 1) { p }; val f = (a - i).toFloat()
        return Spot(p.x + (q.x - p.x) * f, p.y + (q.y - p.y) * f)
    }

    // The camera: middle and dp per metre. Everything that matters stays in view, so it zooms in as the vehicle gets closer.
    private var cx = 0f; private var cy = 0f; private var k = .3f
    private var drawnX = 0f; private var drawnY = 0f; private var drawnK = 0f
    private var pos = Spot(0f, 0f)
    private fun sx(p: Spot) = width / d / 2 + (p.x - cx) * k
    private fun sy(p: Spot) = height / d / 2 + (p.y - cy) * k

    private fun place(always: Boolean) {
        if (width == 0) return
        pos = if (route.isEmpty()) stop else at(along)
        val x0 = minOf(pos.x, stop.x, you.x); val x1 = maxOf(pos.x, stop.x, you.x)
        val y0 = minOf(pos.y, stop.y, you.y); val y1 = maxOf(pos.y, stop.y, you.y)
        val w = width / d; val h = height / d
        k = minOf(.3f, (w - 110) / maxOf(1f, x1 - x0), (h - 84) / maxOf(1f, y1 - y0))
        cx = (x0 + x1) / 2; cy = (y0 + y1) / 2
        // Below a third of a dp nobody sees it move, so don't draw the map again for it.
        if (!always && abs(pos.x - drawnX) * k < .33f && abs(pos.y - drawnY) * k < .33f && abs(k / drawnK - 1) < .002f) return
        drawnX = pos.x; drawnY = pos.y; drawnK = k
        for (v in arrayOf(vehicle, pulse)) { v.translationX = sx(pos) * d - v.width / 2f; v.translationY = sy(pos) * d - v.height / 2f }
        base.invalidate()
    }

    override fun onMeasure(ws: Int, hs: Int) {
        setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs))
    }
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        fun put(v: View, w: Int, h: Int) { v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)); v.layout(0, 0, w, h) }
        put(base, r - l, b - t); put(vehicle, (46 * d).roundToInt(), (34 * d).roundToInt()); put(pulse, (36 * d).roundToInt(), (36 * d).roundToInt())
        if (changed) base.labels = null
        place(true)
    }

    private class Label(val text: String, val at: Spot, val dx: Float, val mine: Boolean)

    private inner class Base(context: Context) : DpView(context) {
        var net: Path? = null
        var path = Path()
        var labels: List<Label>? = null
        private val ahead = Path()
        private val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 3f; pathEffect = DashPathEffect(floatArrayOf(.1f, 6f), 0f) }
        private val halo = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun draw(c: Canvas, w: Float, h: Float) {
            c.drawColor(Look.land)
            val g = Ground.it; val s = Stroke(line, type)
            val n = net ?: g.network(line).also { net = it }
            c.save()
            c.translate(w / 2 - cx * k, h / 2 - cy * k); c.scale(k, k)
            c.drawPath(g.lake, Look.fill(Look.water))
            c.drawPath(g.limmat, Look.stroke(Look.water, maxOf(4 / k, 62f)))
            c.drawPath(g.sihl, Look.stroke(Look.water, maxOf(2.5f / k, 30f)))
            c.drawPath(n, Look.stroke(Look.net, 2 / k))
            if (route.isNotEmpty()) {
                c.drawPath(path, Look.stroke(s.color and 0xFFFFFF or (107 shl 24), 5 / k))
                ahead.rewind(); ahead.moveTo(pos.x, pos.y)
                for (i in ceil(along).toInt()..mine) ahead.lineTo(route[i].x, route[i].y)
                c.drawPath(ahead, Look.stroke(if (s.pale) Look.ink else Look.panel, (if (s.pale) 8.5f else 10f) / k))
                c.drawPath(ahead, Look.stroke(s.color, 6 / k))
            }
            c.restore()
            dots.color = Look.ink
            c.drawLine(sx(you), sy(you), sx(stop), sy(stop), dots)
            val ring = if (s.pale) Look.ink else s.color
            val next = ceil(along).toInt()
            route.forEachIndexed { i, p -> if (i != mine) dot(c, p, if (i in next until mine) 4f else 2.8f, 2.2f, ring) }
            dot(c, stop, 7.5f, 4f, Look.ink)
            c.drawCircle(sx(you), sy(you), 7f, Look.fill(Look.ink)); c.drawCircle(sx(you), sy(you), 7f, Look.stroke(Look.panel, 3f))
            for (l in labels ?: arrange(w, h).also { labels = it }) {
                val p = Look.text(13f, if (l.mine) 700 else 500, if (l.mine) Look.ink else Look.mute, 90)
                halo.set(p); halo.style = Paint.Style.STROKE; halo.strokeWidth = 4f; halo.strokeJoin = Paint.Join.ROUND; halo.color = Look.land
                val x = sx(l.at) + l.dx - if (l.dx < 0) p.measureText(l.text) else 0f
                c.drawText(l.text, x, sy(l.at) + 4.5f, halo); c.drawText(l.text, x, sy(l.at) + 4.5f, p)
            }
        }

        private fun dot(c: Canvas, p: Spot, r: Float, w: Float, color: Int) {
            val x = sx(p); val y = sy(p)
            if (x < -9 || y < -9 || x > this.w + 9 || y > this.h + 9) return
            c.drawCircle(x, y, r, Look.fill(Look.panel)); c.drawCircle(x, y, r, Look.stroke(color, w))
        }

        /** The person's stop, "You", then the stops around the vehicle, as long as there is room. */
        private fun arrange(w: Float, h: Float): List<Label> {
            val boxes = ArrayList<FloatArray>(); val out = ArrayList<Label>()
            if (route.isNotEmpty()) boxes.add(floatArrayOf(sx(pos) - 20, sy(pos) - 18, sx(pos) + 20, sy(pos) + 18))
            boxes.add(floatArrayOf(sx(you) - 9, sy(you) - 9, sx(you) + 9, sy(you) + 9))
            fun put(text: String, p: Spot, mine: Boolean) {
                val x = sx(p); val y = sy(p)
                if (x < 6 || x > w - 6 || y < 14 || y > h - 8) return
                val tw = Look.text(13f, if (mine) 700 else 500, Look.ink, 90).measureText(text) + 1
                for (dx in floatArrayOf(13f, -13f)) {
                    val l = if (dx > 0) x + dx else x + dx - tw
                    if (l < 4 || l + tw > w - 4 || boxes.any { it[0] < l + tw && it[2] > l && it[1] < y + 9 && it[3] > y - 9 }) continue
                    boxes.add(floatArrayOf(l, y - 9, l + tw, y + 9)); out.add(Label(text, p, dx, mine)); return
                }
            }
            put(stopName.removeSuffix(" pier"), stop, true); put("You", you, true)
            trip?.let { t ->
                val next = ceil(along).toInt()
                val order = listOf(next, next - 1) + (mine - 1 downTo 0)
                for (i in order.distinct()) if (i in 0 until mine) put(t.stops[i].name, route[i], false)
            }
            return out
        }
    }
}
