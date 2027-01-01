package org.henchoz.waenn

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.animation.PathInterpolator
import kotlin.math.abs
import kotlin.math.roundToInt

/** A card that slides up over the board, and closes with a swipe down. */
abstract class Drawer(context: Context) : ViewGroup(context) {
    protected val d = resources.displayMetrics.density
    protected fun px(v: Float) = (v * d).roundToInt()

    var onClose: () -> Unit = {}
    var bottomInset = 24
    val isOpen get() = visibility == VISIBLE

    init {
        setWillNotDraw(false)
        visibility = GONE
        isClickable = true
    }

    protected fun show(slide: Boolean, focus: View) {
        visibility = VISIBLE
        animate().cancel()
        if (slide && ValueAnimator.areAnimatorsEnabled()) {
            translationY = 64 * d
            animate().translationY(0f).setDuration(280).setInterpolator(PathInterpolator(.2f, .8f, .2f, 1f)).start()
        } else translationY = 0f
        post { focus.requestFocus(); focus.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null) }
    }

    open fun hide() { visibility = GONE }

    /** Places [v], in dp. */
    protected fun put(v: View, x0: Float, x1: Float, top: Float, h: Float) {
        v.measure(MeasureSpec.makeMeasureSpec(px(x1) - px(x0), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(px(h), MeasureSpec.EXACTLY))
        v.layout(px(x0), px(top), px(x1), px(top) + px(h))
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
