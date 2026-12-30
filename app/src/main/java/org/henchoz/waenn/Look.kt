package org.henchoz.waenn

import android.content.Context
import android.content.res.AssetManager
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import kotlin.math.roundToInt

/** Colours, type and plates, from design/tokens.css. Views draw in dp: each scales its canvas once. */
object Look {
    var dark = false; private set
    var ground = 0; var panel = 0; var ink = 0; var onInk = 0; var mute = 0; var line = 0; var late = 0
    var land = 0; var water = 0; var net = 0; var ring = 0
    const val SCRIM = 0x80060C18.toInt()

    private lateinit var assets: AssetManager

    fun init(c: Context) {
        assets = c.applicationContext.assets
        val night = c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        if (ground != 0 && night == dark) return
        dark = night
        paints.clear()
        if (!night) {
            ground = c(0xE4E9F0); panel = c(0xFFFFFF); ink = c(0x0C1A30); onInk = c(0xFFFFFF); mute = c(0x56647B); line = c(0xE1E6ED); late = c(0xBF1328)
            land = c(0xEDF0F4); water = c(0xBCD6EA); net = c(0xCBD3DE); ring = 0
        } else {
            ground = c(0x060B14); panel = c(0x111A29); ink = c(0xF3F6FB); onInk = c(0x0B1322); mute = c(0x9CABC2); line = c(0x202C40); late = c(0xFF8573)
            land = c(0x18212F); water = c(0x0C304B); net = c(0x37455B); ring = 0x4DFFFFFF
        }
    }

    private fun c(rgb: Int) = rgb or (0xFF shl 24)

    // ---- Type ---------------------------------------------------------------------------------------------------

    private val faces = HashMap<Int, Typeface>()
    private val paints = HashMap<Long, TextPaint>()

    private fun face(weight: Int, stretch: Int): Typeface = faces.getOrPut(weight * 1000 + stretch) {
        Typeface.Builder(assets, "archivo.ttf").setFontVariationSettings("'wght' $weight, 'wdth' $stretch").build() ?: Typeface.DEFAULT
    }

    /** A shared paint. Never change one after getting it. [size] in dp, [stretch] in percent, [spacing] in em. */
    fun text(size: Float, weight: Int, color: Int, stretch: Int = 100, spacing: Float = 0f): TextPaint {
        val key = ((((size * 4).toLong() shl 10 or weight.toLong()) shl 7 or stretch.toLong()) shl 7 or (-spacing * 1000).toLong()) shl 32 or (color.toLong() and 0xFFFFFFFFL)
        return paints.getOrPut(key) {
            TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
                textSize = size
                typeface = face(weight, stretch)
                fontFeatureSettings = "'tnum'"
                letterSpacing = spacing
                this.color = color
            }
        }
    }

    const val ASCENT = .878f
    const val HEIGHT = 1.088f
    /** Baseline of text centred on [cy]. */
    fun mid(cy: Float, size: Float) = cy + .334f * size
    /** Baseline of a line box that starts at [top]. */
    fun base(top: Float, size: Float, lineHeight: Float = HEIGHT) = top + (lineHeight - HEIGHT) / 2 * size + ASCENT * size

    fun strike(c: Canvas, x: Float, baseline: Float, w: Float, p: TextPaint) = c.drawRect(x, baseline - .27f * p.textSize - .75f, x + w, baseline - .27f * p.textSize + .75f, fill(p.color))

    fun cut(s: String, p: TextPaint, w: Float): String = if (p.measureText(s) <= w) s else TextUtils.ellipsize(s, p, w, TextUtils.TruncateAt.END).toString()

    /** The widest the name can be set in [w], from [from] down to 62 percent. */
    fun narrow(s: String, size: Float, weight: Int, color: Int, w: Float, from: Int, spacing: Float = 0f): TextPaint {
        var stretch = from
        while (true) {
            val p = text(size, weight, color, stretch, spacing)
            if (stretch <= 62 || p.measureText(s) <= w) return p
            stretch = maxOf(62, stretch - 4)
        }
    }

    // ---- Shapes -------------------------------------------------------------------------------------------------

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    /** Shared, so use it at once. */
    fun fill(color: Int) = fill.also { it.color = color }
    fun stroke(color: Int, w: Float) = pen.also { it.color = color; it.strokeWidth = w }

    private val walker = Path().apply {
        moveTo(6.3f, 5.3f); lineTo(7f, 9.7f); rLineTo(3f, 1.7f); rLineTo(.8f, 3.4f)
        moveTo(7f, 9.7f); rLineTo(-1.3f, 2.3f); lineTo(3f, 14.8f)
        moveTo(6.3f, 5.3f); lineTo(3.3f, 7f); rLineTo(-.5f, 2.3f)
        moveTo(6.6f, 5.5f); rLineTo(2f, 2f); rLineTo(2.2f, .5f)
    }

    /** The walking figure in a box [w] by [h], keeping its 13 to 16 shape. */
    fun walker(c: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int, width: Float) {
        val s = minOf(w / 13, h / 16)
        c.save(); c.translate(x + (w - 13 * s) / 2, y + (h - 16 * s) / 2); c.scale(s, s)
        c.drawCircle(6.8f, 2f, 1.5f, fill(color)); c.drawPath(walker, stroke(color, width))
        c.restore()
    }

    private val ship = Path().apply {
        moveTo(1.5f, 10f); rLineTo(19f, 0f); rLineTo(-3f, 5.5f); lineTo(4.5f, 15.5f); close()
        moveTo(5f, 8.8f); lineTo(6.2f, 5f); lineTo(14f, 5f); rLineTo(2.6f, 3.8f); close()
        moveTo(9f, 4f); lineTo(9f, 1f); rLineTo(2.6f, 0f); rLineTo(0f, 3f); close()
    }

    fun ship(c: Canvas, cx: Float, cy: Float, s: Float) {
        c.save(); c.translate(cx - 11 * s, cy - 9 * s); c.scale(s, s); c.drawPath(ship, fill(-1)); c.restore()
    }

    class Ink(val back: Int, val text: Int)

    private val lineInks: Map<String, Ink> by lazy { inks(Raw.LINES) }
    private val typeInks: Map<String, Ink> by lazy { inks(Raw.DEFAULTS) }
    private fun inks(raw: String) = raw.split('\n').associate { val p = it.split('\t'); p[0] to Ink(c(p[1].toInt(16)), c(p[2].toInt(16))) }

    fun of(line: String, type: Type): Ink = (if (type == Type.TRAM || type == Type.BUS) lineInks[line] else null) ?: typeInks[type.name.lowercase()]!!

    private val shape = Path()

    /** Tram square, bus round, funicular slanted, boat like a hull. */
    fun plate(c: Canvas, line: String, type: Type, x: Float, y: Float, w: Float, h: Float = w) {
        val ink = of(line, type)
        val r = if (type == Type.BUS) h / 2 else maxOf(3f, (w * .17f).roundToInt().toFloat())
        val p = fill(ink.back)
        when (type) {
            Type.FUNICULAR -> {
                shape.rewind(); shape.moveTo(x + w * .2f, y); shape.lineTo(x + w, y); shape.lineTo(x + w * .8f, y + h); shape.lineTo(x, y + h); shape.close()
                c.drawPath(shape, p)
            }
            Type.BOAT -> {
                val b = w * .42f
                shape.rewind(); shape.addRoundRect(x, y, x + w, y + h, floatArrayOf(r, r, r, r, b, b, b, b), Path.Direction.CW)
                c.drawPath(shape, p)
                ship(c, x + w / 2, y + h / 2, if (w >= 48) 32 / 22f else if (w < 28) w / 28 else 1f)
                return
            }
            else -> {
                c.drawRoundRect(x, y, x + w, y + h, r, r, p)
                if (ring != 0) c.drawRoundRect(x + .5f, y + .5f, x + w - .5f, y + h - .5f, r - .5f, r - .5f, stroke(ring, 1f))
            }
        }
        val long = line.length > 2
        val size = (minOf(h * .74f, w * .6f) * (if (long) .76f else 1f)).roundToInt().toFloat()
        val t = text(size, 700, ink.text, if (long) 80 else 95, -.02f)
        c.drawText(line, x + (w - t.measureText(line)) / 2, mid(y + h / 2, size), t)
    }
}

/** A view that draws in dp and is redrawn only when told to. */
abstract class DpView(context: Context) : View(context) {
    protected val d = resources.displayMetrics.density
    protected val w get() = width / d
    protected val h get() = height / d
    final override fun onDraw(c: Canvas) { c.scale(d, d); draw(c, w, h) }
    abstract fun draw(c: Canvas, w: Float, h: Float)
}
