package org.henchoz.waenn

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var screen: Screen
    private val handler = Handler(Looper.getMainLooper())
    private var drawn = false
    private var top = 0; private var bottom = 0
    private var back: Any? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Live.init(this)
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove() } // no fade: the board is ready
        build()
    }

    private fun build() {
        val settings = ::screen.isInitialized && screen.isSettingsOpen
        Look.init(this)
        screen = Screen(this).apply {
            onAllow = ::allow
            onRetry = { Live.reload(); render() }
            onOpen = ::catchBack
            onMode = ::choose
            onAbout = ::about
            board.place.setOnClickListener { if (Live.approximate) allow() else Live.locate(again = true) }
            board.settings.setOnClickListener { openSettings() }
        }
        edges()
        screen.insets(top, bottom)
        setContentView(screen)
        render()
        if (settings) screen.openSettings(slide = false)
        screen.requestApplyInsets()
    }

    private fun choose(m: Mode) {
        Mode.choose(this, m)
        if (Build.VERSION.SDK_INT < 31) build() // newer versions report it as a change of configuration
    }

    @Suppress("DEPRECATION")
    private fun edges() {
        val d = resources.displayMetrics.density
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.decorView.windowInsetsController?.setSystemBarsAppearance(if (Look.dark) 0 else light, light)
        } else {
            val light = if (Look.dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or light
        }
        window.decorView.setBackgroundColor(Look.ground)
        screen.setOnApplyWindowInsetsListener { _, i ->
            val (t, b) = if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()).let { it.top to it.bottom }
                else i.systemWindowInsetTop to i.systemWindowInsetBottom
            top = (t / d).roundToInt(); bottom = (b / d).roundToInt()
            screen.insets(top, bottom)
            if (Build.VERSION.SDK_INT >= 30) screen.setPadding(0, 0, 0, i.getInsets(WindowInsets.Type.ime()).bottom)
            i
        }
    }

    private fun render() {
        screen.show(Live.board, Live.problem, Live.you, Live.approximate, System.currentTimeMillis() / 1000)
        if (!drawn && Live.board != null) {
            drawn = true
            handler.post { reportFullyDrawn() }
            Looper.myQueue().addIdleHandler { // now that the board is up, get ready for a tap
                Thread { Ground.it }.start()
                screen.prepare()
                false
            }
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            Live.tick()
            render()
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000) // on the second
        }
    }

    override fun onStart() {
        super.onStart()
        Live.changed = ::render
        Live.start()
        handler.postDelayed(tick, 1000 - System.currentTimeMillis() % 1000)
    }

    override fun onStop() {
        super.onStop()
        handler.removeCallbacks(tick)
        Live.stop()
        Live.changed = {}
    }

    /** Dark mode or a new window size: draw again in the new colours. */
    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        if (screen.isCardOpen) screen.close()
        build()
    }

    // ---- Location permission ------------------------------------------------------------------------------------

    private fun allow() {
        if (Live.problem == Problem.LOCATION_OFF) { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); return }
        requestPermissions(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION), 1)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        if (results.isEmpty()) return // interrupted
        if (results.none { it == 0 } && !shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION)) // Android won't ask any more
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        Live.locate(again = true)
        render()
    }

    // ---- Closing a card -----------------------------------------------------------------------------------------

    private fun catchBack(open: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        (back as OnBackInvokedCallback?)?.let(onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
        back = if (open) OnBackInvokedCallback { screen.close() }.also { onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, it) } else null
    }

    @Deprecated("For Android 12 and older")
    @Suppress("DEPRECATION")
    override fun onBackPressed() { if (screen.isOpen) screen.close() else super.onBackPressed() }

    override fun onKeyDown(key: Int, e: KeyEvent): Boolean {
        if (key == KeyEvent.KEYCODE_ESCAPE && screen.isOpen) { screen.close(); return true }
        return super.onKeyDown(key, e)
    }

    /** Before Android 12 the system doesn't know which look was chosen, so the dialogs have to be told. */
    private fun dialog() = AlertDialog.Builder(if (Build.VERSION.SDK_INT >= 31) this else ContextThemeWrapper(this, R.style.App).apply {
        applyOverrideConfiguration(Configuration().apply { uiMode = if (Look.dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO })
    })

    private fun about() {
        dialog().setTitle("Wänn")
            .setMessage("Timetable data: opentransportdata.swiss, through transport.opendata.ch.\n\n" +
                "Where a vehicle is on the map is an estimate from its stop times. Boats and funiculars have no live data at all.\n\n" +
                "Walking times are a guess from the straight-line distance. Allow more uphill.\n\n" +
                "Your location, to about 10 metres, and the stops you search for are sent to transport.opendata.ch. Wänn itself collects nothing.\n\n" +
                "Wänn is not an official app of VBZ or ZVV.")
            .setPositiveButton("Close", null)
            .setNeutralButton("Font licence") { _, _ ->
                dialog().setTitle("Archivo").setMessage(assets.open("archivo-license.txt").use { it.reader().readText() }).setPositiveButton("Close", null).show()
            }.show()
    }
}
