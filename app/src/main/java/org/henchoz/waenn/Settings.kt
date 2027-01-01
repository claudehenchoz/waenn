package org.henchoz.waenn

import android.annotation.SuppressLint
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.RadioButton

/** Light or dark: as the phone has it, or what the person has chosen. */
enum class Mode(val word: String) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark");

    fun isDark(c: Configuration) = when (this) {
        SYSTEM -> c.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        LIGHT -> false
        DARK -> true
    }

    companion object {
        private fun prefs(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)

        fun of(c: Context): Mode = prefs(c).getString("look", null).let { s -> entries.firstOrNull { it.name == s } } ?: SYSTEM

        fun choose(c: Context, m: Mode) {
            prefs(c).edit().putString("look", m.name).apply()
            // Lets the system draw the launch screen and dialogs in the chosen look as well.
            if (Build.VERSION.SDK_INT >= 31) c.getSystemService(UiModeManager::class.java).setApplicationNightMode(when (m) {
                SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                LIGHT -> UiModeManager.MODE_NIGHT_NO
                DARK -> UiModeManager.MODE_NIGHT_YES
            })
        }
    }
}

/** Opens over the board like the live card. */
class SettingsSheet(context: Context) : Drawer(context) {
    var onMode: (Mode) -> Unit = {}
    var onAbout: () -> Unit = {}

    private val title = Heading(context, "Settings", 22f, 700)
    private val close = CloseButton(context)
    private val label = Heading(context, "Appearance", 15f, 700)
    private val options = Mode.entries.map { ModeButton(context, it) }
    private val about = WideButton(context, "About Wänn")

    init {
        for (v in listOf(title, close, label) + options + about) addView(v)
        accessibilityPaneTitle = "Settings"
        close.setOnClickListener { onClose() }
        about.setOnClickListener { onAbout() }
        for (o in options) o.setOnClickListener { mark(o.mode); onMode(o.mode) }
    }

    private fun mark(m: Mode) = options.forEach { it.isSelected = it.mode == m; it.invalidate() }

    /** Without [slide] it was open already, and only the colours have changed. */
    fun open(slide: Boolean) {
        mark(Mode.of(context))
        show(slide, if (slide) title else options.first { it.isSelected })
    }

    override fun onMeasure(ws: Int, hs: Int) = setMeasuredDimension(MeasureSpec.getSize(ws), px(14f + 48 + 12 + 20 + 8 + 48 + 12 + 48 + bottomInset))

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = (r - l) / d
        put(title, 12f, w - 64, 14f, 48f); put(close, w - 56, w - 12, 16f, 44f)
        put(label, 12f, w - 12, 74f, 20f)
        val cw = (w - 24 - 16) / 3
        options.forEachIndexed { i, o -> put(o, 12 + i * (cw + 8), 12 + i * (cw + 8) + cw, 102f, 48f) }
        put(about, 12f, w - 12, 162f, 48f)
    }
}

@SuppressLint("ViewConstructor")
private class Heading(context: Context, private val text: String, private val size: Float, private val weight: Int) : DpView(context) {
    init { isFocusable = true; defaultFocusHighlightEnabled = false; isAccessibilityHeading = true }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(info); info.text = text }
    override fun draw(c: Canvas, w: Float, h: Float) = c.drawText(text, 4f, Look.mid(h / 2, size), Look.text(size, weight, Look.ink, spacing = -.01f))
}

/** Looks like the departures to choose from on the live card. */
@SuppressLint("ViewConstructor")
private open class WideButton(context: Context, private val text: String) : TapView(context) {
    override fun says() = text
    override fun draw(c: Canvas, w: Float, h: Float) {
        c.drawRoundRect(0f, 0f, w, h, 12f, 12f, Look.fill(if (isPressed) Look.line else if (isSelected) Look.panel else Look.ground))
        if (isSelected) c.drawRoundRect(1.25f, 1.25f, w - 1.25f, h - 1.25f, 10.75f, 10.75f, Look.stroke(Look.ink, 2.5f))
        val p = Look.text(16f, if (isSelected) 700 else 600, Look.ink)
        c.drawText(text, (w - p.measureText(text)) / 2, Look.mid(h / 2, 16f), p)
        if (isFocused && !isInTouchMode) focused(c, 11f)
    }
}

@SuppressLint("ViewConstructor")
private class ModeButton(context: Context, val mode: Mode) : WideButton(context, mode.word) {
    @Suppress("DEPRECATION") // the replacement needs Android 16
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = RadioButton::class.java.name
        info.isCheckable = true; info.isChecked = isSelected; info.isSelected = false
    }
}

class SettingsButton(context: Context) : TapView(context) {
    override fun says() = "Settings"
    override fun draw(c: Canvas, w: Float, h: Float) {
        pressed(c, 22f)
        c.save(); c.translate(w / 2 - 10, h / 2 - 10); c.scale(20 / 24f, 20 / 24f); c.drawPath(gear, Look.fill(Look.mute)); c.restore()
        focused(c, 22f)
    }

    /** In a box of 24 by 24. */
    private val gear = Path().apply {
        fillType = Path.FillType.EVEN_ODD
        val p = floatArrayOf(
            10f, 4.7f, 10.1f, 1.4f, 13.9f, 1.4f, 14f, 4.7f, 15.8f, 5.4f, 18.2f, 3.2f, 20.8f, 5.8f, 18.6f, 8.2f,
            19.3f, 10f, 22.6f, 10.1f, 22.6f, 13.9f, 19.3f, 14f, 18.6f, 15.8f, 20.8f, 18.2f, 18.2f, 20.8f, 15.8f, 18.6f,
            14f, 19.3f, 13.9f, 22.6f, 10.1f, 22.6f, 10f, 19.3f, 8.2f, 18.6f, 5.8f, 20.8f, 3.2f, 18.2f, 5.4f, 15.8f,
            4.7f, 14f, 1.4f, 13.9f, 1.4f, 10.1f, 4.7f, 10f, 5.4f, 8.2f, 3.2f, 5.8f, 5.8f, 3.2f, 8.2f, 5.4f,
        )
        moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close()
        addCircle(12f, 12f, 3.6f, Path.Direction.CW)
    }
}
