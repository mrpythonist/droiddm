package com.mrpythonist.droiddm.core.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageButton
import androidx.core.content.ContextCompat
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.settings.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Owns the floating button view: creates it, drags it, snaps it to an edge,
 * and persists its position. The service owns the lifecycle; this class owns
 * the view and the gestures.
 *
 * The button is a classic Android view, not a Compose view: a Service has no
 * lifecycle owner for Compose, and the button is one icon in a circle.
 * Phase 5 replaces the tap action (open the app) with the contextual
 * download action panel; until then the tap honestly opens DroidDM and
 * offers no download.
 *
 * Drag rules: a touch that moves past the system touch slop is a drag and
 * moves the button, clamped to the cutout-safe area. A touch that does not
 * move is a tap. On release after a drag the button snaps to the nearest
 * horizontal edge and the new position is saved.
 */
class FloatingButtonController(
    private val context: Context,
    private val windowManager: OverlayWindowManager,
    private val appPreferences: AppPreferences,
    private val scope: CoroutineScope,
    private val onTap: () -> Unit,
) {

    private val buttonSizePx: Int =
        context.resources.getDimensionPixelSize(R.dimen.overlay_button_size)

    private var buttonView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var geometry: OverlayGeometry? = null

    /** True while the detection engine reports playback. See [setPlaybackDetected]. */
    private var playbackDetected = false

    val isShowing: Boolean get() = buttonView != null

    /** Adds the button at the saved position. No-op if it is already showing. */
    fun show(xFraction: Float, yFraction: Float) {
        if (buttonView != null) return
        val geo = windowManager.currentGeometry(buttonSizePx)
        geometry = geo
        val (x, y) = OverlayPositioner.fromFractions(xFraction, yFraction, geo)
        val view = createButtonView()
        layoutParams = windowManager.addView(view, x, y)
        buttonView = view
    }

    /** Removes the button. No-op if it is not showing. */
    fun hide() {
        val view = buttonView ?: return
        windowManager.removeView(view)
        buttonView = null
        layoutParams = null
        geometry = null
    }

    /**
     * Called by the service when the detection state changes. While
     * playback is detected the button's icon turns green, so the user
     * can tell at a glance that DroidDM sees something playing. The
     * tap action is unchanged (Phase 5 replaces it with the download
     * action panel); the colour is only an indicator, never a promise
     * that a download is available.
     */
    fun setPlaybackDetected(detected: Boolean) {
        if (playbackDetected == detected) return
        playbackDetected = detected
        applyPlaybackIndicator()
    }

    private fun applyPlaybackIndicator() {
        val view = buttonView as? ImageButton ?: return
        view.imageTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                context,
                if (playbackDetected) R.color.overlay_button_detected_icon
                else R.color.overlay_button_icon,
            ),
        )
        view.contentDescription = context.getString(
            if (playbackDetected) R.string.overlay_button_playing_description
            else R.string.overlay_button_description,
        )
    }

    /**
     * Re-clamps the button to the new screen size after a rotation or other
     * configuration change, and persists the corrected position so the next
     * start restores it.
     */
    fun onConfigurationChanged() {
        val view = buttonView ?: return
        val params = layoutParams ?: return
        val geo = windowManager.currentGeometry(buttonSizePx)
        geometry = geo
        val (x, y) = OverlayPositioner.clamp(params.x, params.y, geo)
        windowManager.updateView(view, params, x, y)
        persist(params.x, params.y, geo)
    }

    private fun createButtonView(): View {
        val button = ImageButton(context).apply {
            setImageResource(R.drawable.ic_download_24)
            imageTintList = ColorStateList.valueOf(
                ContextCompat.getColor(
                    context,
                    if (playbackDetected) R.color.overlay_button_detected_icon
                    else R.color.overlay_button_icon,
                ),
            )
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    ContextCompat.getColor(context, R.color.overlay_button_background),
                )
            }
            contentDescription = context.getString(
                if (playbackDetected) R.string.overlay_button_playing_description
                else R.string.overlay_button_description,
            )
            // The button is the window's root view, so its measured size is
            // what the window wraps: pin it to the button size explicitly.
            minimumWidth = buttonSizePx
            minimumHeight = buttonSizePx
            elevation = dpToPx(6f).toFloat()
            val padding = dpToPx(14f)
            setPadding(padding, padding, padding, padding)
        }
        button.setOnTouchListener(DragTouchListener(button))
        return button
    }

    private fun persist(x: Int, y: Int, geo: OverlayGeometry) {
        val (xFraction, yFraction) = OverlayPositioner.fractions(x, y, geo)
        scope.launch {
            appPreferences.setOverlayPosition(xFraction, yFraction)
        }
    }

    private fun dpToPx(dp: Float): Int =
        (dp * context.resources.displayMetrics.density).toInt()

    private inner class DragTouchListener(private val view: View) : View.OnTouchListener {

        private var downRawX = 0f
        private var downRawY = 0f
        private var downX = 0
        private var downY = 0
        private var dragging = false
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            val params = layoutParams ?: return false
            val geo = geometry ?: return false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    downX = params.x
                    downY = params.y
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        dragging = true
                    }
                    if (dragging) {
                        val (x, y) = OverlayPositioner.clamp(downX + dx, downY + dy, geo)
                        windowManager.updateView(view, params, x, y)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        val snappedX = OverlayPositioner.snapX(params.x, geo)
                        windowManager.updateView(view, params, snappedX, params.y)
                        persist(params.x, params.y, geo)
                    } else {
                        onTap()
                    }
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val (x, y) = OverlayPositioner.clamp(params.x, params.y, geo)
                        windowManager.updateView(view, params, x, y)
                    }
                    dragging = false
                    return true
                }
            }
            return false
        }
    }
}
