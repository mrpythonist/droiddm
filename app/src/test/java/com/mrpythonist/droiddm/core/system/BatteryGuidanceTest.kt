package com.mrpythonist.droiddm.core.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [BatteryOptimization.manufacturerGuidance].
 * The guidance is text, not verified behaviour: these tests pin the
 * wording and the manufacturer matching, nothing more.
 */
class BatteryGuidanceTest {

    @Test
    fun `known restrictive manufacturers get guidance`() {
        assertTrue(
            BatteryOptimization.manufacturerGuidance("samsung")!!
                .contains("Samsung"),
        )
        assertTrue(
            BatteryOptimization.manufacturerGuidance("Xiaomi")!!
                .contains("MIUI"),
        )
        assertTrue(
            BatteryOptimization.manufacturerGuidance("HUAWEI")!!
                .contains("Huawei"),
        )
        assertTrue(
            BatteryOptimization.manufacturerGuidance("OnePlus")!!
                .contains("OnePlus"),
        )
        assertTrue(
            BatteryOptimization.manufacturerGuidance("vivo")!!
                .contains("Vivo"),
        )
    }

    @Test
    fun `matching is case-insensitive and trims whitespace`() {
        assertEquals(
            BatteryOptimization.manufacturerGuidance("samsung"),
            BatteryOptimization.manufacturerGuidance("  Samsung  "),
        )
    }

    @Test
    fun `unknown manufacturers get no guidance`() {
        assertNull(BatteryOptimization.manufacturerGuidance("Google"))
        assertNull(BatteryOptimization.manufacturerGuidance("motorola"))
        assertNull(BatteryOptimization.manufacturerGuidance(""))
    }
}
