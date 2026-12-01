package com.mrpythonist.droiddm.core.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * The only class that talks to [WindowManager]. It adds, moves, and removes
 * the single overlay view, and reports the screen geometry the button may
 * move in (screen size plus display-cutout safe insets).
 *
 * Geometry sources, by API level:
 * - API 30+: [WindowManager.maximumWindowMetrics], the full display bounds
 *   including cutout areas, with the cutout's safe insets from the same
 *   metrics. This is what an overlay needs: it can sit anywhere on the
 *   screen, just not under a cutout.
 * - API 26-29: `defaultDisplay` metrics (usable size) with the status-bar
 *   height as the top inset. An approximation, recorded in the Phase 7
 *   compatibility matrix when real devices are tested.
 */
class OverlayWindowManager(context: Context) {

    private val appContext = context.applicationContext
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    fun currentGeometry(buttonSizePx: Int): OverlayGeometry {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = windowManager.maximumWindowMetrics
            val cutout = metrics.windowInsets.displayCutout
            OverlayGeometry(
                screenWidthPx = metrics.bounds.width(),
                screenHeightPx = metrics.bounds.height(),
                safeLeftPx = cutout?.safeInsetLeft ?: 0,
                safeTopPx = cutout?.safeInsetTop ?: 0,
                safeRightPx = cutout?.safeInsetRight ?: 0,
                safeBottomPx = cutout?.safeInsetBottom ?: 0,
                buttonSizePx = buttonSizePx,
            )
        } else {
            @Suppress("DEPRECATION")
            val displayMetrics = DisplayMetrics().also {
                windowManager.defaultDisplay.getMetrics(it)
            }
            OverlayGeometry(
                screenWidthPx = displayMetrics.widthPixels,
                screenHeightPx = displayMetrics.heightPixels,
                safeLeftPx = 0,
                safeTopPx = statusBarHeightPx(),
                safeRightPx = 0,
                safeBottomPx = 0,
                buttonSizePx = buttonSizePx,
            )
        }
    }

    /**
     * Adds the overlay view. `TYPE_APPLICATION_OVERLAY` is the only type a
     * third-party app may use; `FLAG_NOT_FOCUSABLE` keeps touches outside
     * the button flowing to the app underneath.
     */
    fun addView(view: View, x: Int, y: Int): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.START or Gravity.TOP
            this.x = x
            this.y = y
        }
        windowManager.addView(view, params)
        return params
    }

    fun updateView(view: View, params: WindowManager.LayoutParams, x: Int, y: Int) {
        params.x = x
        params.y = y
        windowManager.updateViewLayout(view, params)
    }

    fun removeView(view: View) {
        windowManager.removeView(view)
    }

    private fun statusBarHeightPx(): Int {
        val resourceId = appContext.resources.getIdentifier(
            "status_bar_height",
            "dimen",
            "android",
        )
        return if (resourceId > 0) {
            appContext.resources.getDimensionPixelSize(resourceId)
        } else {
            0
        }
    }
}
