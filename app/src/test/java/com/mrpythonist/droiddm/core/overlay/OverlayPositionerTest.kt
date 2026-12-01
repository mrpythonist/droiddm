package com.mrpythonist.droiddm.core.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-logic tests for [OverlayPositioner]. The Android-dependent parts
 * (WindowManager, the service, the drag listener) are covered by on-device
 * checks, not here.
 *
 * Geometry used in most tests: a 1080x2400 phone, 56px button, no cutout.
 * Usable x range is [0, 1024], usable y range is [0, 2344].
 */
class OverlayPositionerTest {

    private val geometry = OverlayGeometry(
        screenWidthPx = 1080,
        screenHeightPx = 2400,
        safeLeftPx = 0,
        safeTopPx = 0,
        safeRightPx = 0,
        safeBottomPx = 0,
        buttonSizePx = 56,
    )

    private val cutoutGeometry = OverlayGeometry(
        screenWidthPx = 1080,
        screenHeightPx = 2400,
        safeLeftPx = 0,
        safeTopPx = 100,
        safeRightPx = 0,
        safeBottomPx = 0,
        buttonSizePx = 56,
    )

    @Test
    fun `clamp leaves an in-bounds point unchanged`() {
        assertEquals(500 to 1200, OverlayPositioner.clamp(500, 1200, geometry))
    }

    @Test
    fun `clamp keeps the button off the right and bottom edges`() {
        assertEquals(1024 to 2344, OverlayPositioner.clamp(2000, 3000, geometry))
    }

    @Test
    fun `clamp keeps the button off the left and top edges`() {
        assertEquals(0 to 0, OverlayPositioner.clamp(-50, -80, geometry))
    }

    @Test
    fun `clamp respects the cutout top inset`() {
        assertEquals(100, OverlayPositioner.clampY(20, cutoutGeometry))
        // x is unaffected by the top inset; y is pushed below it.
        assertEquals(50 to 100, OverlayPositioner.clamp(50, 20, cutoutGeometry))
    }

    @Test
    fun `snap goes left when the button center is left of screen center`() {
        assertEquals(0, OverlayPositioner.snapX(100, geometry))
        assertEquals(0, OverlayPositioner.snapX(400, geometry))
    }

    @Test
    fun `snap goes right when the button center is right of screen center`() {
        assertEquals(1024, OverlayPositioner.snapX(900, geometry))
        assertEquals(1024, OverlayPositioner.snapX(600, geometry))
    }

    @Test
    fun `snap at the exact center goes right, matching the default position`() {
        // Button center at 540 (screen center) means x = 512.
        assertEquals(1024, OverlayPositioner.snapX(512, geometry))
    }

    @Test
    fun `fractions round-trip through fromFractions`() {
        val (xFraction, yFraction) = OverlayPositioner.fractions(512, 1172, geometry)
        assertEquals(512 to 1172, OverlayPositioner.fromFractions(xFraction, yFraction, geometry))
    }

    @Test
    fun `default fractions restore to the right edge, vertically centered`() {
        val (x, y) = OverlayPositioner.fromFractions(
            OverlayPositioner.DEFAULT_X_FRACTION,
            OverlayPositioner.DEFAULT_Y_FRACTION,
            geometry,
        )
        assertEquals(1024, x)
        assertEquals(1172, y)
    }

    @Test
    fun `fractions from a smaller screen restore clamped on a larger one`() {
        // Saved on a 720x1280 screen at the bottom-right corner.
        val small = geometry.copy(screenWidthPx = 720, screenHeightPx = 1280)
        val (xFraction, yFraction) = OverlayPositioner.fractions(664, 1224, small)
        // Restored on the 1080x2400 screen: same relative spot, in bounds.
        val (x, y) = OverlayPositioner.fromFractions(xFraction, yFraction, geometry)
        assertEquals(1024, x)
        assertEquals(2344, y)
    }

    @Test
    fun `out-of-range fractions are clamped, not trusted`() {
        assertEquals(0 to 0, OverlayPositioner.fromFractions(-2f, -0.5f, geometry))
        assertEquals(1024 to 2344, OverlayPositioner.fromFractions(3f, 9f, geometry))
    }

    @Test
    fun `degenerate geometry with a button wider than the screen does not crash`() {
        val tiny = geometry.copy(screenWidthPx = 40, screenHeightPx = 40)
        assertEquals(0 to 0, OverlayPositioner.clamp(500, 500, tiny))
        assertEquals(0, OverlayPositioner.snapX(500, tiny))
        assertEquals(0.5f to 0.5f, OverlayPositioner.fractions(0, 0, tiny))
        assertEquals(0 to 0, OverlayPositioner.fromFractions(1f, 1f, tiny))
    }
}
