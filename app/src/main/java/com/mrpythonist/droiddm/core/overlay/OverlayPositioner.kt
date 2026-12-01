package com.mrpythonist.droiddm.core.overlay

/**
 * Pure position math for the floating button. No Android classes, so this
 * is unit-testable on the JVM.
 *
 * Positions are stored as fractions of the usable travel range (0 = the
 * safe edge, 1 = the opposite safe edge) rather than raw pixels. A fraction
 * survives rotation and screen-size changes: the button is restored to the
 * same relative spot instead of landing off-screen or under a cutout.
 *
 * The usable range is the screen minus the display-cutout safe insets and
 * the button itself: x runs from [safeLeft, screenWidth - safeRight -
 * buttonSize], y from [safeTop, screenHeight - safeBottom - buttonSize].
 */
data class OverlayGeometry(
    val screenWidthPx: Int,
    val screenHeightPx: Int,
    val safeLeftPx: Int,
    val safeTopPx: Int,
    val safeRightPx: Int,
    val safeBottomPx: Int,
    val buttonSizePx: Int,
) {
    /** Rightmost x the button's top-left corner may sit at. */
    val maxXPx: Int
        get() = (screenWidthPx - safeRightPx - buttonSizePx).coerceAtLeast(safeLeftPx)

    /** Lowest y the button's top-left corner may sit at. */
    val maxYPx: Int
        get() = (screenHeightPx - safeBottomPx - buttonSizePx).coerceAtLeast(safeTopPx)
}

object OverlayPositioner {

    /** Default position: right edge, vertically centered. */
    const val DEFAULT_X_FRACTION = 1f
    const val DEFAULT_Y_FRACTION = 0.5f

    fun clampX(x: Int, geometry: OverlayGeometry): Int =
        x.coerceIn(geometry.safeLeftPx, geometry.maxXPx)

    fun clampY(y: Int, geometry: OverlayGeometry): Int =
        y.coerceIn(geometry.safeTopPx, geometry.maxYPx)

    /** Keeps a point inside the usable area, on both axes. */
    fun clamp(x: Int, y: Int, geometry: OverlayGeometry): Pair<Int, Int> =
        clampX(x, geometry) to clampY(y, geometry)

    /**
     * Snaps to the nearest horizontal edge, keeping y. The button's center
     * decides the side; a tie goes right, matching the default position.
     */
    fun snapX(x: Int, geometry: OverlayGeometry): Int {
        val centerX = x + geometry.buttonSizePx / 2
        return if (centerX < geometry.screenWidthPx / 2) {
            geometry.safeLeftPx
        } else {
            geometry.maxXPx
        }
    }

    /** Converts a pixel position to fractions of the usable travel range. */
    fun fractions(x: Int, y: Int, geometry: OverlayGeometry): Pair<Float, Float> {
        val xRange = geometry.maxXPx - geometry.safeLeftPx
        val yRange = geometry.maxYPx - geometry.safeTopPx
        val xFraction = if (xRange <= 0) {
            0.5f
        } else {
            (x - geometry.safeLeftPx).toFloat() / xRange
        }
        val yFraction = if (yRange <= 0) {
            0.5f
        } else {
            (y - geometry.safeTopPx).toFloat() / yRange
        }
        return xFraction.coerceIn(0f, 1f) to yFraction.coerceIn(0f, 1f)
    }

    /** Converts saved fractions back to a pixel position, clamped to the geometry. */
    fun fromFractions(
        xFraction: Float,
        yFraction: Float,
        geometry: OverlayGeometry,
    ): Pair<Int, Int> {
        val x = geometry.safeLeftPx +
            ((geometry.maxXPx - geometry.safeLeftPx) * xFraction.coerceIn(0f, 1f)).toInt()
        val y = geometry.safeTopPx +
            ((geometry.maxYPx - geometry.safeTopPx) * yFraction.coerceIn(0f, 1f)).toInt()
        return clamp(x, y, geometry)
    }
}
