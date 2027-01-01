package org.henchoz.waenn

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.text.TextPaint
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import kotlin.math.floor
import kotlin.math.roundToInt

private const val SIDE = 10
private const val GAP = 8
private const val HEADER = 44

/** The whole board. Its rows are real views, so touch, focus and screen readers work, but each draws itself in one go. */
class BoardView(context: Context) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Int) = (v * d).roundToInt()

    val place = PlaceView(context)
    val about = AboutButton(context)
    private val time = TimeView(context)
    private val cards = ArrayList<StopCard>()
    private var board: List<StopBoard>? = null
    private var fit = Fit(1, 66, "large", false)
    var screen = 0 // height to fit in, px
    var safeTop = 40; var safeBottom = 22 // dp, or the safe areas where they are larger
    var onRow: (StopBoard, Row, RowView) -> Unit = { _, _, _ -> }
    var onPress: (StopBoard, Row) -> Unit = { _, _ -> }

    init { addView(place); addView(about); addView(time) }

    fun header(name: String, status: String?, clock: String) { place.set(name, status); time.set(clock) }

    /** Null shows grey placeholders. */
    fun show(b: List<StopBoard>?) {
        if (b == board && cards.isNotEmpty()) return
        board = b
        val n = b?.size ?: 3
        while (cards.size > n) removeView(cards.removeAt(cards.size - 1))
        while (cards.size < n) addView(StopCard(context, this).also(cards::add))
        refit()
        cards.forEachIndexed { i, c -> c.bind(b?.get(i), fit) }
    }

    private fun refit(): Boolean {
        val b = board ?: return false
        if (screen == 0) return false
        val f = fit(b, floor(screen / d).toInt() - (safeTop - 40) - (safeBottom - 22))
        return (f != fit).also { fit = f }
    }

    fun row(stop: String, way: String): RowView? = cards.firstOrNull { it.stop?.id == stop }?.rows?.firstOrNull { it.row.way == way }

    override fun onMeasure(ws: Int, hs: Int) {
        if (refit()) cards.forEachIndexed { i, c -> c.bind(board?.get(i), fit) }
        val w = MeasureSpec.getSize(ws)
        val exact = { v: Int -> MeasureSpec.makeMeasureSpec(v, MeasureSpec.EXACTLY) }
        time.measure(exact(px(62)), exact(px(HEADER)))
        about.measure(exact(px(44)), exact(px(HEADER)))
        place.measure(exact(w - px(2 * SIDE + 2 + 62 + 44)), exact(px(HEADER)))
        var h = px(safeTop) + px(HEADER)
        for (c in cards) { c.measure(exact(w - 2 * px(SIDE)), 0); h += px(GAP) + c.measuredHeight }
        setMeasuredDimension(w, h + px(safeBottom))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l; val y = px(safeTop)
        place.layout(px(SIDE + 2), y, px(SIDE + 2) + place.measuredWidth, y + place.measuredHeight)
        time.layout(w - px(SIDE) - time.measuredWidth, y, w - px(SIDE), y + time.measuredHeight)
        about.layout(time.left - about.measuredWidth, y, time.left, y + about.measuredHeight)
        var top = y + px(HEADER) + px(GAP)
        for (c in cards) { c.layout(px(SIDE), top, w - px(SIDE), top + c.measuredHeight); top += c.measuredHeight + px(GAP) }
    }
}

/** Anything that can be tapped: shows a press and keyboard focus the same way. */
abstract class TapView(context: Context) : DpView(context) {
    init { isClickable = true; isFocusable = true; defaultFocusHighlightEnabled = false }
    override fun drawableStateChanged() { super.drawableStateChanged(); invalidate() }
    protected fun pressed(c: Canvas, r: Float = 0f) { if (isPressed) c.drawRoundRect(0f, 0f, w, h, r, r, Look.fill(Look.line)) }
    protected fun focused(c: Canvas, r: Float = 0f) { if (isFocused) c.drawRoundRect(1.5f, 1.5f, w - 1.5f, h - 1.5f, r, r, Look.stroke(Look.ink, 3f)) }
    abstract fun says(): String
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = Button::class.java.name
        info.contentDescription = says()
    }
}

class PlaceView(context: Context) : TapView(context) {
    private var name = ""; private var status: String? = null
    private val arrow = Path().apply { moveTo(15f, 1f); lineTo(1f, 6.6f); rLineTo(6f, 2.4f); rLineTo(2.4f, 6f); close() }
    fun set(n: String, s: String?) { if (n != name || s != status) { name = n; status = s; invalidate() } }
    override fun says() = listOfNotNull(if (name.isEmpty()) "Finding where you are" else "Near $name", status, "Find my location again").joinToString(". ")
    override fun draw(c: Canvas, w: Float, h: Float) {
        pressed(c, 10f)
        c.save(); c.translate(8f, 14f); c.drawPath(arrow, Look.fill(Look.ink)); c.restore()
        val s = status
        val p = Look.narrow(name, 18f, 700, Look.ink, w - 36, 100, -.01f)
        c.drawText(Look.cut(name, p, w - 36), 32f, Look.mid(if (s == null) 22f else 15.5f, 18f), p)
        if (s != null) { val q = Look.text(12.5f, 500, Look.mute, 90); c.drawText(Look.cut(s, q, w - 36), 32f, Look.mid(33f, 12.5f), q) }
        focused(c, 10f)
    }
}

class AboutButton(context: Context) : TapView(context) {
    override fun says() = "About this app"
    override fun draw(c: Canvas, w: Float, h: Float) {
        pressed(c, 22f)
        c.drawCircle(w / 2, h / 2, 8f, Look.stroke(Look.mute, 1.7f))
        c.drawCircle(w / 2, h / 2 - 3.6f, 1.15f, Look.fill(Look.mute))
        c.drawLine(w / 2, h / 2 - .3f, w / 2, h / 2 + 3.8f, Look.stroke(Look.mute, 1.8f))
        focused(c, 22f)
    }
}

class TimeView(context: Context) : DpView(context) {
    private var text = ""
    fun set(s: String) { if (s != text) { text = s; invalidate() } }
    init { isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(info); info.text = text }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val p = Look.text(18f, 700, Look.ink)
        c.drawText(text, w - 6 - p.measureText(text), Look.mid(22f, 18f), p)
    }
}

class StopCard(context: Context, private val board: BoardView) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Int) = (v * d).roundToInt()
    var stop: StopBoard? = null; private set
    val rows = ArrayList<RowView>()
    private val head = StopHead(context)
    private var note: NoteView? = null
    private var fit = Fit(1, 66, "large", false)

    init {
        setWillNotDraw(false)
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, 14 * d)
        }
        addView(head)
    }

    fun bind(s: StopBoard?, f: Fit) {
        val shape = f != fit || s?.rows?.size != stop?.rows?.size || (s?.note == null) != (stop?.note == null)
        stop = s; fit = f
        head.set(s?.name, s?.walk ?: 0)
        val n = s?.rows?.size ?: 0
        while (rows.size > n) removeView(rows.removeAt(rows.size - 1))
        while (rows.size < n) {
            val v = RowView(context)
            v.setOnClickListener { stop?.let { s -> board.onRow(s, v.row, v) } }
            v.onDown = { stop?.let { s -> board.onPress(s, v.row) } }
            rows.add(v); addView(v)
        }
        s?.rows?.forEachIndexed { i, r -> rows[i].set(r, f) }
        val t = s?.note
        if (t == null) { note?.let(::removeView); note = null }
        else (note ?: NoteView(context).also { note = it; addView(it) }).set(t)
        if (shape) requestLayout()
        invalidate()
    }

    private val half get() = fit.columns == 2 && rows.size % 2 == 1 && note != null // the note fills the empty half

    override fun onMeasure(ws: Int, hs: Int) {
        val w = MeasureSpec.getSize(ws)
        val lines = (rows.size + fit.columns - 1) / fit.columns
        val h = if (stop == null) px(33 + 2 * 80) else px(33) + lines * px(fit.rowHeight) + if (note != null && !half) px(42) else 0
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l; val rh = px(fit.rowHeight); val top = px(33)
        fun put(v: View, x0: Int, y0: Int, x1: Int, y1: Int) {
            v.measure(MeasureSpec.makeMeasureSpec(x1 - x0, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(y1 - y0, MeasureSpec.EXACTLY)); v.layout(x0, y0, x1, y1)
        }
        put(head, 0, 0, w, px(32))
        rows.forEachIndexed { i, v ->
            val y = top + i / fit.columns * rh; val left = i % fit.columns == 0
            val wide = fit.columns == 1 || (i == rows.size - 1 && left && !half)
            put(v, if (left) 0 else w / 2, y, if (left && !wide) w / 2 else w, y + rh)
        }
        note?.let {
            if (half) put(it, w / 2, top + rows.size / 2 * rh, w, top + rows.size / 2 * rh + rh)
            else { val y = top + (rows.size + fit.columns - 1) / fit.columns * rh; put(it, 0, y, w, y + px(42)) }
        }
    }

    override fun onDraw(c: Canvas) = c.drawColor(Look.panel)

    /** Hairlines, on top of the rows so a pressed row keeps them. */
    override fun dispatchDraw(c: Canvas) {
        super.dispatchDraw(c)
        val p = Look.fill(Look.line); val w = width.toFloat()
        c.drawRect(0f, 32 * d, w, 33 * d, p)
        val s = stop
        if (s == null) { // placeholder rows
            c.drawRoundRect(11 * d, 10 * d, 120 * d, 22 * d, 4 * d, 4 * d, p)
            for (i in 0..3) {
                val x = if (i % 2 == 0) 0f else w / 2; val y = (33 + i / 2 * 80) * d
                c.drawRoundRect(x + 11 * d, y + 22 * d, x + 47 * d, y + 58 * d, 6 * d, 6 * d, p)
                c.drawRoundRect(x + 56 * d, y + 27 * d, x + 122 * d, y + 38 * d, 4 * d, 4 * d, p)
                c.drawRoundRect(x + 56 * d, y + 45 * d, x + 96 * d, y + 54 * d, 4 * d, 4 * d, p)
            }
            return
        }
        for (v in rows) {
            if (v.bottom < height) c.drawRect(v.left.toFloat(), v.bottom - .0f, v.right.toFloat(), v.bottom + d, p)
            if (v.right < width) c.drawRect(v.right.toFloat(), v.top.toFloat(), v.right + d, v.bottom.toFloat(), p)
        }
    }
}

class StopHead(context: Context) : DpView(context) {
    private var name: String? = null; private var walk = 0
    init { isAccessibilityHeading = true; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    fun set(n: String?, w: Int) { if (n != name || w != walk) { name = n; walk = w; invalidate() } }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info); info.text = name?.let { "$it, $walk minute walk" } ?: "Loading"
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val n = name ?: return
        val q = Look.text(14f, 600, Look.ink)
        val t = "$walk min walk"; val x = w - 12 - q.measureText(t)
        c.drawText(t, x, Look.mid(16f, 14f), q)
        Look.walker(c, x - 18, 8f, 13f, 16f, Look.ink, 1.7f)
        val p = Look.narrow(n, 15f, 700, Look.ink, x - 18 - 8 - 11, 100, -.005f)
        c.drawText(Look.cut(n, p, x - 37), 11f, Look.mid(16f, 15f), p)
    }
}

class NoteView(context: Context) : DpView(context) {
    private var note: Note? = null
    fun set(n: Note) { if (n != note) { note = n; invalidate() } }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        note?.let { n -> info.text = if (n.types.all { it == Type.BOAT }) n.text else "${if (n.lines.size == 1) "Line" else "Lines"} ${n.lines.joinToString(", ")}: ${n.text}" }
    }
    override fun draw(c: Canvas, w: Float, h: Float) {
        val n = note ?: return
        var x = 11f; var boat = false
        val room = w - 11 - 60 // leave space for words, however many lines there are
        for ((i, l) in n.lines.withIndex()) {
            val t = n.types[i]
            if (t == Type.BOAT) { if (boat) continue; boat = true }
            if (x + 22 > room) break
            Look.plate(c, l, t, x, h / 2 - 11, 22f); x += 26
        }
        x += 5
        val p = Look.text(13f, 500, Look.mute, 90)
        val lines = wrap(n.text, p, w - 11 - x, 2)
        lines.forEachIndexed { i, s -> c.drawText(s, x, Look.mid(h / 2 + (i - (lines.size - 1) / 2f) * 15, 13f), p) }
    }
}

/** Breaks at spaces. What doesn't fit in [max] lines is cut with dots. */
fun wrap(s: String, p: TextPaint, w: Float, max: Int): List<String> {
    val out = ArrayList<String>()
    var line = ""
    for (word in s.split(' ')) {
        val longer = if (line.isEmpty()) word else "$line $word"
        if (line.isEmpty() || out.size == max - 1 || p.measureText(longer) <= w) line = longer else { out.add(line); line = word }
    }
    out.add(line)
    return out.map { Look.cut(it, p, w) }
}

class RowView(context: Context) : TapView(context) {
    lateinit var row: Row; private set
    private var fit = Fit(1, 66, "large", false)
    var onDown: () -> Unit = {}

    fun set(r: Row, f: Fit) {
        val same = ::row.isInitialized && r == row && f == fit
        row = r; fit = f
        if (!same) invalidate()
    }

    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) onDown() // the vehicle is on its way before the finger is up
        return super.onTouchEvent(e)
    }

    override fun says(): String = with(row) {
        val number = if (type == Type.BOAT) "" else " " + next.line
        val time = if (next.text.contains(':')) "at ${next.text}" else if (next.text == "1") "in 1 minute" else "in ${next.text} minutes"
        "${type.word}$number to $terminal, $time" +
            (if (next.late > 0) ", ${next.late} ${if (next.late == 1) "minute" else "minutes"} late" else "") + if (leaveNow) ", leave now" else ""
    }

    override fun draw(c: Canvas, w: Float, h: Float) {
        pressed(c)
        val two = fit.columns == 2; val large = fit.size == "large"; val dense = fit.size == "dense"
        var name = if (large) 19f else if (dense) 13.5f else 15f
        val sub = if (large) 15.5f else if (dense) 13f else 14.5f
        val bigSize = if (large) 38f else if (dense) 26f else 32f
        val plate = if (large) 38f else if (dense) 28f else 36f
        val gap = if (large) 10f else if (dense) 7f else 8f
        val wi = if (large) 16f else if (dense) 12f else 14f
        val wh = if (large) 20f else if (dense) 15f else 17f
        val r = row; val cy = h / 2

        // Plates. Lines that share the row stack up, the next one on top.
        if (r.lines.size > 1 && r.type != Type.BOAT) {
            val n = minOf(r.lines.size, maxOf(2, ((h - 4) / 16).toInt()))
            val ph = minOf(floor(plate * .64f), (h - 4 - (n - 1) * 2) / n)
            var y = cy - (n * ph + (n - 1) * 2) / 2
            for (i in 0 until n) { Look.plate(c, r.lines[i], r.types[i], 11f, y, plate, ph); y += ph + 2 }
        } else Look.plate(c, r.lines[0], r.type, 11f, cy - plate / 2, plate)

        // The big number, right to left.
        val clock = r.next.text.contains(':')
        val size = if (clock) (bigSize * .68f).roundToInt().toFloat() else bigSize
        val color = if (r.leaveNow) Look.onInk else Look.ink
        val big = Look.text(size, 700, color, spacing = -.02f); val prime = Look.text(size, 500, color, spacing = -.02f)
        val bw = big.measureText(r.next.text); val pw = if (clock) 0f else prime.measureText("’") - .07f * size
        var x = w - 9 - bw - pw
        val base = Look.mid(cy, size)
        if (r.leaveNow) {
            x -= 4
            val left = x - wi - 3 - 5
            c.drawRoundRect(left, cy - size / 2 - 4, w - 9, cy + size / 2 + 4, 8f, 8f, Look.fill(Look.ink))
            Look.walker(c, x - wi - 3, cy - wh / 2, wi, wh, color, 1.9f)
            c.drawText(r.next.text, x, base, big); c.drawText("’", x + bw - .04f * size, base, prime)
            x = left
        } else { c.drawText(r.next.text, x, base, big); if (!clock) c.drawText("’", x + bw - .04f * size, base, prime) }
        if (r.next.late > 0) {
            val p = Look.text(sub, 700, Look.late, 90); val t = "+${r.next.late}"
            x -= 3 + p.measureText(t); c.drawText(t, x, base, p)
        }

        // Terminal. Long names narrow first, and are cut only when that isn't enough.
        val tx = 11 + plate + 9; val room = x - 9 - tx
        val words = if (two && !dense) r.terminal.split(' ') else listOf(r.terminal)
        val from = if (!two) 100 else {
            val right = if (clock) bigSize * 1.85f else (r.next.text.length * .58f + .27f) * bigSize + (if (r.leaveNow) wi + 14 else 0f) + if (r.next.late > 0) 20 else 0
            (floor((w.coerceAtMost(half()) - 38 - plate - right) / (words.maxOf { it.length } * name * .575f) * 25) * 4).toInt().coerceIn(62, 92)
        }
        val later = r.tooSoon != null || r.then.isNotEmpty()
        val sh = if (later) sub * 1.15f else 0f
        // Narrower first, then a little smaller. Next to a delay and "leave now" that still beats a name that is cut.
        var stretch = from
        var np: TextPaint; var lh: Float; var lines: List<String>
        while (true) {
            np = Look.text(name, 600, Look.ink, stretch); lh = name * 1.12f
            lines = wrap(r.terminal, np, room, if (words.size > 1) maxOf(1, ((h - 4 - sh) / lh).toInt()) else 1)
            if (lines.none { it.endsWith('…') }) break
            if (stretch > 62) stretch = maxOf(62, stretch - 4) else if (name > 11.5f) name -= .5f else break
        }
        var y = cy - (lines.size * lh + 2 + sh) / 2
        for (l in lines) { c.drawText(l, tx, Look.base(y, name, 1.12f), np); y += lh }
        if (later) later(c, tx, y + 2, x - 3, sub, gap, two)
        focused(c)
    }

    /** Half a card: a row that fills the whole width keeps the type of its neighbours. */
    private fun half() = if (fit.columns == 2) (resources.displayMetrics.widthPixels / d - 20) / 2 else Float.MAX_VALUE

    /** Drawn as designed when there is room, tighter when not. A time is dropped only when nothing else helps. */
    private fun later(c: Canvas, x0: Float, y: Float, end: Float, size: Float, gap: Float, two: Boolean) {
        val room = end - x0
        when {
            later(null, x0, y, size, gap, 90, two, room) <= room -> later(c, x0, y, size, gap, 90, two, room)
            later(null, x0, y, size, gap - 2, 76, two, room) <= room -> later(c, x0, y, size, gap - 2, 76, two, room)
            else -> later(c, x0, y, size, 4f, 62, two, room)
        }
    }

    /** The width it takes. Only measures when [c] is null. */
    private fun later(c: Canvas?, x0: Float, y: Float, size: Float, gap: Float, stretch: Int, two: Boolean, room: Float): Float {
        var x = x0; val base = Look.base(y, size, 1.15f)
        row.tooSoon?.let {
            val clock = it.text.contains(':') && two
            val p = Look.text(size, 500, Look.mute, if (clock) minOf(70, stretch) else stretch, if (clock) -.02f else 0f); val tw = p.measureText(it.text)
            if (c != null) {
                c.drawRoundRect(x, y, x + tw + 10, y + size * 1.15f, 4f, 4f, Look.fill(Look.ground))
                c.drawText(it.text, x + 5, base, p); Look.strike(c, x + 5, base, tw, p)
            }
            x += tw + 10 + gap
        }
        for (t in row.then) {
            val clock = t.text.contains(':')
            val p = if (clock && two) Look.text(size, 500, Look.mute, minOf(70, stretch), -.02f) else Look.text(size, 500, Look.mute, stretch)
            val lp = Look.text(size, 700, Look.late, stretch); val late = if (t.late > 0 && !clock) "+${t.late}" else ""
            val tw = p.measureText(t.text); val lw = if (late.isEmpty()) 0f else 1 + lp.measureText(late)
            if (c != null) {
                if (x + tw + lw > x0 + room) break // never into the big number
                c.drawText(t.text, x, base, p)
                if (late.isNotEmpty()) c.drawText(late, x + tw + 1, base, lp)
            }
            x += tw + lw + gap
        }
        return x - gap - x0
    }
}
