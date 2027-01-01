package org.henchoz.waenn

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** The one screen: the board, the live card over it, or a plain message when there is no board to show. */
@SuppressLint("ViewConstructor")
class Screen(context: Context) : FrameLayout(context) {
    private val d = resources.displayMetrics.density
    val board = BoardView(context)
    private val scroll = ScrollView(context).apply { isFillViewport = true; isVerticalScrollBarEnabled = false; addView(board) }
    private var scrim: View? = null
    private var sheetView: Sheet? = null
    private var settings: SettingsSheet? = null
    private var message: Message? = null
    private var opened: RowView? = null
    private var openedAt = "" to ""

    var onAllow: () -> Unit = {}
    var onRetry: () -> Unit = {}
    var runOf: (Departure) -> Live.Run = Live::run

    private var snapshot: Snapshot? = null; private var you: DoubleArray? = null
    private var now = 0L; private var clockOnly = false
    private var shown: List<StopBoard>? = null
    private var shownFor: Snapshot? = null; private var shownAt = 0L; private var shownClockOnly = false

    init {
        setBackgroundColor(Look.ground)
        addView(scroll)
        board.onRow = { s, r, v -> open(s, r, v) }
        board.onPress = { s, r -> first(s, r)?.let { runOf(it) } }
    }

    val isCardOpen get() = sheetView?.isOpen == true
    val isSettingsOpen get() = settings?.isOpen == true
    val isOpen get() = isCardOpen || isSettingsOpen

    fun insets(top: Int, bottom: Int) {
        board.safeTop = maxOf(40, top); board.safeBottom = maxOf(22, bottom)
        for (v in listOfNotNull(sheetView, settings)) { v.bottomInset = maxOf(24, bottom); v.requestLayout() }
        board.requestLayout(); message?.requestLayout()
        message?.setPadding(0, ((board.safeTop + 52) * d).roundToInt(), 0, 0)
    }

    override fun onMeasure(ws: Int, hs: Int) {
        board.screen = MeasureSpec.getSize(hs)
        super.onMeasure(ws, hs)
    }

    /** Cheap to call every second: it only works out the board again when a minute has passed somewhere on it. */
    fun show(s: Snapshot?, problem: Problem, you: DoubleArray?, approximate: Boolean, now: Long) {
        snapshot = s; this.you = you; this.now = now
        val age = if (s == null) 0 else maxOf(0, now - s.updatedAt)
        clockOnly = age >= CLOCK_ONLY_SECONDS
        // Labels change on the full minute, and one second after it: exactly two minutes away is still "2".
        val minute = now / 60 * 2 + if (now % 60 > 0) 1 else 0
        if (s !== shownFor || minute != shownAt || clockOnly != shownClockOnly) {
            shown = s?.let { buildBoard(it.stops, now, clockOnly) }
            shownFor = s; shownAt = minute; shownClockOnly = clockOnly
        }
        val b = shown
        val empty = b != null && b.all { it.rows.isEmpty() }
        val status = when {
            s == null -> null
            age >= 3600 -> "Updated at ${clock(s.updatedAt)}"
            age >= STALE_SECONDS -> "Updated ${(age + 30) / 60} min ago"
            nothingSoon(s.stops, now) -> "Nothing nearby in the next hour"
            approximate && !s.chosen -> "Approximate location"
            else -> null
        }
        board.header(s?.place ?: "", status, clock(now))
        val trouble = if (empty) (if (age >= STALE_SECONDS) Problem.OFFLINE else Problem.NOTHING) else if (s == null) problem else Problem.NONE
        if (trouble == Problem.NONE) {
            message?.let { removeView(it); message = null; scroll.visibility = VISIBLE }
            board.show(b)
        } else {
            board.show(emptyList())
            val m = message ?: Message(context, this).also { message = it; addView(it, 1); cover(isOpen) }
            m.setPadding(0, ((board.safeTop + 52) * d).roundToInt(), 0, 0)
            m.set(trouble)
        }
        if (isCardOpen) sheetView!!.update(s, you, now, clockOnly)
    }

    private fun first(s: StopBoard, r: Row): Departure? = snapshot?.stops?.firstOrNull { it.id == s.id }?.let { stop ->
        stop.ways.firstOrNull { it.key == r.way }?.departures?.filter { !it.cancelled && it.at - now >= stop.walk * 60 }?.minByOrNull { it.at }
    }

    /** Built before it is needed, when there is nothing else to do, so that the first tap is quick too. */
    fun prepare(): Sheet = sheetView ?: Sheet(context).also { v ->
        val dim = View(context).apply { setBackgroundColor(Look.SCRIM); visibility = GONE; isClickable = true; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO; setOnClickListener { close() } }
        scrim = dim; sheetView = v
        v.onClose = ::close
        v.runOf = { runOf(it) }
        v.bottomInset = maxOf(24, board.safeBottom)
        addView(dim); addView(v, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
    }

    fun open(s: StopBoard, r: Row, from: RowView?, which: Departure? = null) {
        val stop = snapshot?.stops?.firstOrNull { it.id == s.id } ?: return
        val dep = which ?: first(s, r) ?: return
        val v = prepare()
        opened = from; openedAt = s.id to r.way
        cover(true)
        v.open(stop, r, dep) { v.update(snapshot, you, now, clockOnly) }
        onOpen(true)
    }

    fun openSettings(slide: Boolean = true) {
        if (isOpen) return
        prepare() // the dimming
        val v = settings ?: SettingsSheet(context).also {
            settings = it
            it.onClose = ::close; it.onMode = { m -> onMode(m) }; it.onAbout = { onAbout() }
            it.bottomInset = maxOf(24, board.safeBottom)
            addView(it, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        }
        cover(true)
        v.open(slide)
        onOpen(true)
    }

    /** Dims what is behind an open card, and keeps focus and screen readers out of it. */
    private fun cover(on: Boolean) {
        scrim?.visibility = if (on) VISIBLE else GONE
        for (v in listOfNotNull(scroll, message)) {
            v.importantForAccessibility = if (on) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else IMPORTANT_FOR_ACCESSIBILITY_AUTO
            v.descendantFocusability = if (on) FOCUS_BLOCK_DESCENDANTS else FOCUS_BEFORE_DESCENDANTS
        }
    }

    var onOpen: (Boolean) -> Unit = {}
    var onMode: (Mode) -> Unit = {}
    var onAbout: () -> Unit = {}

    fun close() {
        if (!isOpen) return
        val from = if (isSettingsOpen) board.settings else board.row(openedAt.first, openedAt.second) ?: opened
        if (isSettingsOpen) settings!!.hide() else sheetView!!.hide()
        cover(false)
        from?.let {
            it.requestFocus(); it.post { it.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null) }
        }
        opened = null
        onOpen(false)
    }
}

/** No location, no connection, nothing nearby. Plain, in the style of the stop cards. */
@SuppressLint("ViewConstructor", "SetTextI18n")
class Message(context: Context, private val screen: Screen) : FrameLayout(context) {
    private val d = resources.displayMetrics.density
    private fun px(v: Int) = (v * d).roundToInt()
    private var problem = Problem.NONE
    private fun box(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = r * d }

    private fun words(size: Float, weight: Int, color: Int): TextView = TextView(context).apply {
        typeface = Look.text(size, weight, color).typeface; textSize = size; setTextColor(color); setLineSpacing(0f, 1.1f)
    }
    private val title: TextView = words(19f, 700, Look.ink).apply { isAccessibilityHeading = true }
    private val body: TextView = words(15f, 500, Look.mute).apply { setPadding(0, px(6), 0, 0) }
    // Not black: a black pill means "leave now" and nothing else.
    private val button: TextView = words(16f, 700, Look.ink).apply {
        gravity = Gravity.CENTER; minHeight = px(48); isFocusable = true
        background = box(Look.ground, 12).apply { setStroke(px(2), Look.ink) }
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(v: View, i: AccessibilityNodeInfo) { super.onInitializeAccessibilityNodeInfo(v, i); i.className = "android.widget.Button" }
        }
    }
    private val field = EditText(context).apply {
        typeface = Look.text(16f, 600, Look.ink).typeface; textSize = 16f
        setTextColor(Look.ink); setHintTextColor(Look.mute); hint = "Or search for a stop"
        background = box(Look.ground, 12); setPadding(px(14), 0, px(14), 0); minHeight = px(48)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS; imeOptions = EditorInfo.IME_ACTION_SEARCH
    }
    private val results = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var found = emptyList<Candidate>()

    init {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; background = box(Look.panel, 14); setPadding(px(16), px(16), px(16), px(16))
            addView(title); addView(body)
            val wide = { top: Int -> LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = px(top) } }
            addView(button, wide(16)); addView(field, wide(8).apply { height = px(48) }); addView(results, wide(4))
        }
        addView(ScrollView(context).apply { addView(card) }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = px(10); rightMargin = px(10) })
        val ask = Runnable {
            val q = field.text.toString().trim()
            if (q.length >= 3) Live.search(q) { more -> if (q == field.text.toString().trim()) list((Data.search(q) + more).distinctBy { it.id }) }
        }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable) { list(Data.search(s.toString())); removeCallbacks(ask); postDelayed(ask, 400) } // known stops at once
        })
        field.setOnEditorActionListener { _, _, _ -> found.firstOrNull()?.let(::pick); true }
    }

    private fun list(stops: List<Candidate>) {
        found = stops
        results.removeAllViews()
        for (s in stops.take(12)) results.addView(words(16f, 600, Look.ink).apply {
            text = shortName(s.raw); gravity = Gravity.CENTER_VERTICAL; minHeight = px(48); setPadding(px(14), 0, px(14), 0); isFocusable = true
            setOnClickListener { pick(s) }
        })
    }

    private fun pick(s: Candidate) {
        context.getSystemService(android.view.inputmethod.InputMethodManager::class.java).hideSoftInputFromWindow(windowToken, 0)
        Live.choose(s)
    }

    fun set(p: Problem) {
        if (p == problem) return
        problem = p
        val (a, b, c) = when (p) {
            Problem.NO_PERMISSION -> Triple("Where are you?", "Wänn shows what you can catch at the three closest stops, so it needs your location. It is used to find stops and departures, and only while the app is open.", "Allow location")
            Problem.LOCATION_OFF -> Triple("Location is turned off", "Turn it on to see the three closest stops.", "Open settings")
            Problem.NO_FIX -> Triple("Can’t find you", "There is no location yet. It may work better closer to a window or outside.", "Try again")
            Problem.OFFLINE -> Triple("No connection", "The timetable can’t be reached. Wänn keeps trying.", "Try again")
            else -> Triple("Nothing nearby", "No tram, bus, funicular or boat leaves near you in the next ten hours.", "Try again")
        }
        title.text = a; body.text = b; button.text = c
        button.setOnClickListener { if (p == Problem.NO_PERMISSION || p == Problem.LOCATION_OFF) screen.onAllow() else screen.onRetry() }
        field.visibility = if (p == Problem.OFFLINE) GONE else VISIBLE; results.visibility = field.visibility
    }
}
