package org.henchoz.waenn

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Verdict { TIME, NOW, TOO_SOON, LEFT, CANCELLED }

/** What the open card says at one moment. */
class CardState(
    val dep: Departure, val stopName: String, val walk: Int, val now: Long, val clockOnly: Boolean, val verdict: Verdict,
    val where: String, val side: String, val ticks: List<Long>, val choices: List<Departure>, val merged: Boolean,
) {
    val left = maxOf(0, dep.at - now)
    /** They go the same way but don't all end at the same place, so each says where. */
    val ends = choices.distinctBy { it.terminal }.size > 1
    val spare = left - walk * 60
    val far = clockOnly || left >= CLOCK_AFTER_SECONDS
    val count = if (far) clock(dep.at) else "${left / 60}:${(left % 60).toString().padStart(2, '0')}"
    val status = when {
        verdict == Verdict.CANCELLED -> "cancelled"
        dep.late > 0 -> "${dep.late} min late"
        dep.late < 0 -> "${-dep.late} min early"
        dep.live -> "on time"
        else -> "as scheduled"
    }
    val above: String; val advice: String
    init {
        when (verdict) {
            Verdict.TOO_SOON -> { above = "You need $walk min"; advice = "Too soon" }
            Verdict.NOW -> { above = "No time to lose"; advice = "Leave now" }
            Verdict.LEFT, Verdict.CANCELLED -> { above = ""; advice = "" }
            Verdict.TIME -> if (clockOnly || spare >= 3600) { above = "Leave at"; advice = clock(dep.at - walk * 60) } else { above = "Leave in"; advice = "${spare / 60} min" }
        }
    }
    fun label(d: Departure): String { val t = d.at - now; return if (clockOnly || t >= CLOCK_AFTER_SECONDS) clock(d.at) else if (t < 60) "now" else "${t / 60} min" }
}

/** The live card. It follows one vehicle, and moves on to the next when that one has left. */
class Sheet(context: Context) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Float) = (v * d).roundToInt()

    var onClose: () -> Unit = {}
    var runOf: (Departure) -> Live.Run = Live::run
    var bottomInset = 24
    val isOpen get() = visibility == VISIBLE

    private val head = Head(context); private val close = CloseButton(context); private val count = Count(context)
    private val map = MapView(context); private val where = WhereView(context); private val lanes = Lanes(context)
    private val choices = List(3) { Choice(context) }

    private var stop: Stop? = null; private var way = ""
    private var dep: Departure? = null
    private var leftAt = 0L
    private var verdict: Verdict? = null
    private var whereLines = 1; private var showMap = true

    init {
        setWillNotDraw(false)
        visibility = GONE
        isClickable = true
        for (v in listOf(head, close, count, map, where, lanes) + choices) addView(v)
        map.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS // the line under it says the same
        close.setOnClickListener { onClose() }
        for (c in choices) c.setOnClickListener { c.dep?.let { d -> follow(d); redo() } }
    }

    private var redo: () -> Unit = {}

    fun open(s: Stop, row: Row, first: Departure, again: () -> Unit) {
        stop = s; way = row.way; redo = again
        whereLines = 1; verdict = null
        accessibilityPaneTitle = "${row.type.word} to ${row.terminal}"
        follow(first)
        visibility = VISIBLE
        again()
        animate().cancel()
        if (ValueAnimator.areAnimatorsEnabled()) {
            translationY = 64 * d
            animate().translationY(0f).setDuration(280).setInterpolator(PathInterpolator(.2f, .8f, .2f, 1f)).start()
        } else translationY = 0f
        post { head.requestFocus(); head.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null) }
    }

    fun hide() { visibility = GONE; map.rest(); stop = null; dep = null }

    private fun follow(d: Departure) { dep = d; leftAt = 0; verdict = null }

    /** Every second, and whenever new data comes in. */
    fun update(snapshot: Snapshot?, you: DoubleArray?, now: Long, clockOnly: Boolean) {
        val s = snapshot?.stops?.firstOrNull { it.id == stop?.id }?.also { stop = it } ?: stop ?: return
        var f = dep ?: return
        val mineNow = s.departures.firstOrNull { it.key == f.key && it.terminal == f.terminal }?.let(s::way) ?: s.ways.firstOrNull { it.key == way }
        val all = mineNow?.departures.orEmpty()
        if (mineNow != null) way = mineNow.key
        all.firstOrNull { it.key == f.key }?.let { f = it; dep = it }
        val ahead = all.soon(now)

        if (now >= f.at && !f.cancelled) {
            if (leftAt == 0L) leftAt = now
            if (now - leftAt >= 4) { // "Just left" has been up long enough
                val next = ahead.firstOrNull { it.at - now >= s.walk * 60 } ?: ahead.firstOrNull() ?: return onClose()
                follow(next); f = next
            }
        } else leftAt = 0L

        val run = runOf(f)
        val trip = run.trip
        val mine = trip?.indexOf(s.id, f.planned) ?: -1
        val at = if (trip != null && mine >= 0) locate(trip, mine, now) else null
        val spare = f.at - now - s.walk * 60
        val v = when {
            f.cancelled || trip?.cancelled == true -> Verdict.CANCELLED
            now >= f.at -> Verdict.LEFT
            spare < 0 -> Verdict.TOO_SOON
            spare < LEAVE_NOW_SECONDS && !clockOnly -> Verdict.NOW
            else -> Verdict.TIME
        }
        val words = when {
            v == Verdict.CANCELLED -> if (ahead.isEmpty()) "This one is cancelled" else "This one is cancelled. Choose another below"
            v == Verdict.LEFT -> "Just left"
            at != null -> if (at.state == Going.GONE) "At your stop" else if (f.type == Type.BOAT && at.text == "Starts here") "Starts here at the pier" else at.text
            run.missing || trip != null -> "No position for this one"
            run.failed -> "No connection, so no position"
            else -> "Finding it"
        }
        val side = when {
            v == Verdict.CANCELLED || v == Verdict.LEFT -> ""
            !f.live || f.type == Type.BOAT || f.type == Type.FUNICULAR -> "From the timetable"
            at == null -> ""
            at.stopsBefore > 0 -> if (at.stopsBefore == 1) "1 stop before yours" else "${at.stopsBefore} stops before yours"
            else -> "Live"
        }
        val list = (listOfNotNull(ahead.lastOrNull { it.at - now < s.walk * 60 }) + ahead.filter { it.at - now >= s.walk * 60 }).take(3).toMutableList()
        if (list.none { it.key == f.key }) { if (list.size == 3) list[2] = f else list.add(f); list.sortBy { it.at } }
        val ticks = if (at != null) (0 until mine).map { trip!!.stops[mine].leave - trip.stops[it].leave } else emptyList()
        val state = CardState(f, s.name, s.walk, now, clockOnly, v, words, side, ticks, list, (ahead + f).distinctBy { it.line }.size > 1 && f.type != Type.BOAT)

        head.set(f.line, f.type, f.terminal, s.name)
        count.set(state); where.set(state); lanes.set(state)
        choices.forEachIndexed { i, c -> c.set(list.getOrNull(i), state) }
        val hasMap = at != null || !run.missing && trip == null
        if (hasMap) map.set(f.key, f.line, f.type, trip.takeIf { at != null }, mine, at?.along ?: 0.0, spot(s.lat, s.lon), s.name, you?.let { spot(it[0], it[1]) } ?: spot(s.lat, s.lon))
        // The card may grow by a line of text, but doesn't jump back and forth.
        val n = maxOf(whereLines, where.lines(resources.displayMetrics.widthPixels / d - 24))
        if (n != whereLines || hasMap != showMap) { whereLines = n; showMap = hasMap; map.visibility = if (hasMap) VISIBLE else GONE; requestLayout() }

        val before = verdict
        verdict = v
        if (before != null && before != v && v != Verdict.TIME) say(if (v == Verdict.LEFT || v == Verdict.CANCELLED) words else state.advice)
    }

    @Suppress("DEPRECATION") // still the only polite one-off announcement on every version we support
    private fun say(s: String) = announceForAccessibility(s)

    override fun onMeasure(ws: Int, hs: Int) {
        val fixed = 14f + 48 + 12 + 71.7f + 9 + whereLines * 16.8f + 12 + 84 + 12 + 46 + bottomInset + 12
        val room = MeasureSpec.getSize(hs) / d - 8
        mapHeight = if (showMap) minOf(226f, room - fixed).coerceAtLeast(90f) else 0f
        setMeasuredDimension(MeasureSpec.getSize(ws), px(fixed + mapHeight))
    }
    private var mapHeight = 226f

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = (r - l) / d
        var y = 14f
        fun put(v: View, x0: Float, x1: Float, top: Float, h: Float) {
            v.measure(MeasureSpec.makeMeasureSpec(px(x1) - px(x0), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(px(h), MeasureSpec.EXACTLY))
            v.layout(px(x0), px(top), px(x1), px(top) + px(h))
        }
        put(head, 12f, w - 12 - 44 - 8, y, 48f); put(close, w - 56, w - 12, y + 2, 44f); y += 60
        put(count, 12f, w - 12, y, 71.7f); y += 83.7f
        put(map, 12f, w - 12, y, mapHeight); y += mapHeight + 9
        put(where, 12f, w - 12, y, whereLines * 16.8f); y += whereLines * 16.8f + 12
        put(lanes, 12f, w - 12, y, 84f); y += 96
        val cw = (w - 24 - 16) / 3
        choices.forEachIndexed { i, c -> put(c, 12 + i * (cw + 8), 12 + i * (cw + 8) + cw, y, 46f) }
    }

    override fun onDraw(c: Canvas) { c.drawRoundRect(0f, 0f, width.toFloat(), height + 26 * d, 26 * d, 26 * d, Look.fill(Look.panel)) }

    // ---- Swipe down to close ------------------------------------------------------------------------------------

    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f; private var downY = 0f
    private var speed: VelocityTracker? = null

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) { downX = e.rawX; downY = e.rawY }
        return e.actionMasked == MotionEvent.ACTION_MOVE && e.rawY - downY > slop && e.rawY - downY > abs(e.rawX - downX)
    }

    @Suppress("ClickableViewAccessibility") // there is a close button
    override fun onTouchEvent(e: MotionEvent): Boolean {
        // Raw positions, because the card itself moves under the finger.
        val raw = MotionEvent.obtain(e).apply { setLocation(e.rawX, e.rawY) }
        val v = speed ?: VelocityTracker.obtain().also { speed = it }
        v.addMovement(raw); raw.recycle()
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> { animate().cancel(); translationY = maxOf(0f, e.rawY - downY - slop) }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.computeCurrentVelocity(1000)
                val fast = v.yVelocity > 900 * d && translationY > 10 * d
                v.recycle(); speed = null
                if (e.actionMasked == MotionEvent.ACTION_UP && (fast || translationY > 110 * d)) onClose()
                else animate().translationY(0f).setDuration(200).start()
            }
        }
        return true
    }
}

private class Head(context: Context) : DpView(context) {
    private var line = ""; private var type = Type.TRAM; private var to = ""; private var from = ""
    init { isFocusable = true; defaultFocusHighlightEnabled = false; isAccessibilityHeading = true }
    fun set(l: String, t: Type, a: String, b: String) { if (l != line || t != type || a != to || b != from) { line = l; type = t; to = a; from = b; invalidate() } }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.text = "${type.word}${if (type == Type.BOAT) "" else " $line"} to $to, from $from"
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        Look.plate(c, line, type, 4f, 0f, 48f)
        val p = Look.narrow(to, 22f, 700, Look.ink, w - 64, 94, -.015f)
        c.drawText(Look.cut(to, p, w - 64), 64f, Look.base(3.3f, 22f, 1.1f), p)
        val q = Look.text(14f, 500, Look.mute); c.drawText(Look.cut("from $from", q, w - 64), 64f, Look.base(29.5f, 14f), q)
    }
}

private class CloseButton(context: Context) : TapView(context) {
    override fun says() = "Close"
    override fun draw(c: Canvas, w: Float, h: Float) {
        c.drawCircle(w / 2, h / 2, w / 2, Look.fill(if (isPressed) Look.line else Look.ground))
        val p = Look.stroke(Look.ink, 2.2f); val m = w / 2
        c.drawLine(m - 5.5f, m - 5.5f, m + 5.5f, m + 5.5f, p); c.drawLine(m + 5.5f, m - 5.5f, m - 5.5f, m + 5.5f, p)
        focused(c, 22f)
    }
}

/** The countdown, and what to do about it. */
private class Count(context: Context) : DpView(context) {
    private var s: CardState? = null
    init { isFocusable = true; defaultFocusHighlightEnabled = false }
    fun set(n: CardState) { s = n; invalidate() }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        val s = s ?: return // read when asked, so the ticking is never announced
        val time = if (s.far) "at ${s.count}" else if (s.left < 60) "in less than a minute" else "in ${s.left / 60} ${if (s.left / 60 == 1L) "minute" else "minutes"}"
        info.text = listOf("Leaves $time", s.status, if (s.verdict == Verdict.TOO_SOON) "Too soon, you need ${s.walk} minutes" else if (s.verdict == Verdict.TIME) "${s.above} ${s.advice}" else s.advice)
            .filter { it.isNotEmpty() }.joinToString(". ")
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val s = s ?: return
        val off = s.verdict == Verdict.CANCELLED
        val p = Look.text(54f, 700, if (off) Look.mute else Look.ink, spacing = -.035f)
        c.drawText(s.count, 4f, 41.25f, p)
        if (off) Look.strike(c, 4f, 41.25f, p.measureText(s.count), p)
        var x = 4f; val base = 68.8f
        val q = Look.text(14f, 500, Look.mute)
        if (s.dep.late != 0) { val t = clock(s.dep.planned); val tw = q.measureText(t); c.drawText(t, x, base, q); Look.strike(c, x, base, tw, q); x += tw + 6 }
        val b = Look.text(14f, 600, Look.ink); val t = clock(s.dep.at); c.drawText(t, x, base, b); x += b.measureText(t) + 6
        c.drawText(s.status, x, base, if (s.dep.late > 0 && !off) Look.text(14f, 700, Look.late) else if (off) b else q)

        if (s.advice.isEmpty()) return
        val now = s.verdict == Verdict.NOW; val soon = s.verdict == Verdict.TOO_SOON
        val size = if (now) 22f else if (soon) 20f else 30f; val bh = if (now) 40f else if (soon) 36f else 32f
        val color = if (now) Look.onInk else if (soon) Look.mute else Look.ink
        val a = Look.text(size, 700, color, spacing = -.015f); val aw = a.measureText(s.advice)
        val iw = if (s.verdict == Verdict.TIME) 19f else 16f; val ih = if (s.verdict == Verdict.TIME) 24f else 20f
        val right = if (now) 13f else if (soon) 10f else 0f; val left = if (now || soon) 10f else 0f
        val bottom = 71.7f; val tx = w - 4 - right - aw; val box = tx - 6 - iw - left; val cy = bottom - bh / 2
        if (now) c.drawRoundRect(box, bottom - bh, w - 4, bottom, 10f, 10f, Look.fill(Look.ink))
        if (soon) c.drawRoundRect(box, bottom - bh, w - 4, bottom, 9f, 9f, Look.fill(Look.ground))
        Look.walker(c, tx - 6 - iw, cy - ih / 2, iw, ih, color, 1.9f)
        c.drawText(s.advice, tx, Look.mid(cy, size), a)
        if (soon) Look.strike(c, tx, Look.mid(cy, size), aw, a)
        c.drawText(s.above, w - 4 - q.measureText(s.above), Look.base(bottom - bh - 6 - 15.2f, 14f), q)
    }
}

private class WhereView(context: Context) : DpView(context) {
    private var s: CardState? = null
    init { isFocusable = true; defaultFocusHighlightEnabled = false }
    fun set(n: CardState) { val o = s; s = n; if (o == null || o.where != n.where || o.side != n.side) invalidate() }
    private fun split(w: Float): List<String> {
        val side = Look.text(14f, 500, Look.mute).measureText(s!!.side)
        return wrap(s!!.where, Look.text(14f, 600, Look.ink), w - 8 - (if (side > 0) side + 12 else 0f), 2)
    }
    fun lines(w: Float) = split(w).size
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info); s?.let { info.text = listOf(it.where, it.side).filter(String::isNotEmpty).joinToString(", ") }
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val s = s ?: return
        split(w).forEachIndexed { i, t -> c.drawText(t, 4f, Look.base(i * 16.8f, 14f, 1.2f), Look.text(14f, 600, Look.ink)) }
        val q = Look.text(14f, 500, Look.mute)
        c.drawText(s.side, w - 4 - q.measureText(s.side), Look.base(0f, 14f, 1.2f), q)
    }
}

/** Vehicle above, person below, on the same time scale. Whoever's dot is closer to the line gets there first. */
private class Lanes(context: Context) : DpView(context) {
    private var s: CardState? = null
    private val dots = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeWidth = 3f; pathEffect = DashPathEffect(floatArrayOf(.1f, 7f), 0f) }
    init { isFocusable = true; defaultFocusHighlightEnabled = false }
    fun set(n: CardState) { s = n; invalidate() }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        s?.let { info.text = "${it.dep.type.word} ${it.left / 60} min from the stop, you ${it.walk} min" }
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val s = s ?: return
        val end = w - 60; val length = end - 92
        val range = maxOf(s.left, s.walk * 60L, 300L) * 1.08f
        fun x(t: Long) = end - minOf(1f, t / range) * length
        val st = Stroke(s.dep.line, s.dep.type)
        val name = Look.text(14f, 600, Look.ink, 90); val p = Look.text(14f, 600, Look.ink)
        c.drawLine(end + 4, 4f, end + 4, 80f, Look.stroke(Look.ink, 3f))
        c.drawText(s.dep.type.word, 4f, 27f, name); c.drawText("You", 4f, 68f, p)
        if (st.pale) c.drawLine(78f, 22f, end, 22f, Look.stroke(Look.ink, 8.5f))
        c.drawLine(78f, 22f, end, 22f, Look.stroke(st.color, 6f))
        for (t in s.ticks) if (t < range) { c.drawCircle(x(t), 22f, 3.5f, Look.fill(Look.panel)); c.drawCircle(x(t), 22f, 3.5f, Look.stroke(if (st.pale) Look.ink else st.color, 2f)) }
        val you = x(s.walk * 60L)
        dots.color = Look.net; c.drawLine(78f, 63f, end, 63f, dots)
        dots.color = Look.ink; c.drawLine(you, 63f, end, 63f, dots)
        c.drawCircle(you, 63f, 8f, Look.fill(Look.ink)); c.drawCircle(you, 63f, 8f, Look.stroke(Look.panel, 3f))
        marker(c, s.dep.line, s.dep.type, x(s.left), 22f, 26f, Look.panel, 15f)
        c.drawText(if (s.clockOnly) clock(s.dep.at) else if (s.left >= 3600) "1 h +" else "${s.left / 60} min", w - 45, 27f, p)
        c.drawText("${s.walk} min", w - 45, 68f, p)
    }
}

private class Choice(context: Context) : TapView(context) {
    var dep: Departure? = null; private set
    private var s: CardState? = null
    fun set(n: Departure?, state: CardState) {
        dep = n; s = state; isSelected = n != null && n.key == state.dep.key
        visibility = if (n == null) INVISIBLE else VISIBLE
        invalidate()
    }
    override fun says(): String {
        val n = dep ?: return ""; val t = s!!.label(n)
        return "Follow ${if (s!!.merged) "the ${n.line} " else "the one "}${if (s!!.ends) "to ${n.terminal} " else ""}" + (if (t.contains(':')) "at $t" else if (t == "now") "leaving now" else "in " + t.replace("min", if (t == "1 min") "minute" else "minutes"))
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val n = dep ?: return; val s = s ?: return
        val dead = n.at - s.now < s.walk * 60 || n.cancelled
        c.drawRoundRect(0f, 0f, w, h, 12f, 12f, Look.fill(if (isPressed) Look.line else if (isSelected) Look.panel else Look.ground))
        if (isSelected) c.drawRoundRect(1.25f, 1.25f, w - 1.25f, h - 1.25f, 10.75f, 10.75f, Look.stroke(Look.ink, 2.5f))
        val p = Look.text(16f, if (isSelected) 700 else 600, if (dead) Look.mute else Look.ink)
        val q = Look.text(13f, 700, Look.late)
        val t = s.label(n); val late = if (n.late > 0) "+${n.late}" else ""
        val tw = p.measureText(t); val plate = if (s.merged) 29f else 0f; val lw = if (late.isEmpty()) 0f else 7 + q.measureText(late)
        var x = (w - plate - tw - lw) / 2
        val cy = if (s.ends) 16f else h / 2
        if (s.merged) { Look.plate(c, n.line, n.type, x, cy - 11, 22f); x += 29 }
        if (s.ends) {
            val e = Look.narrow(n.terminal, 12.5f, 500, Look.mute, w - 12, 92); val end = Look.cut(n.terminal, e, w - 12)
            c.drawText(end, (w - e.measureText(end)) / 2, Look.mid(34f, 12.5f), e)
        }
        val base = Look.mid(cy, 16f)
        c.drawText(t, x, base, p); if (dead) Look.strike(c, x, base, tw, p)
        if (late.isNotEmpty()) { c.drawText(late, x + tw + 7, Look.mid(cy, 13f), q); if (dead) Look.strike(c, x + tw + 7, Look.mid(cy, 13f), lw - 7, q) }
        if (isFocused && !isInTouchMode) focused(c, 11f)
    }
}
