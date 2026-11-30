package com.mrpythonist.droiddm.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingStateTest {

    @Test
    fun `three onboarding pages exist`() {
        assertEquals(3, ONBOARDING_PAGES.size)
    }

    @Test
    fun `last page detection`() {
        assertFalse(isLastPage(0, 3))
        assertFalse(isLastPage(1, 3))
        assertTrue(isLastPage(2, 3))
    }

    @Test
    fun `next page advances and clamps at the last page`() {
        assertEquals(1, nextPage(0, 3))
        assertEquals(2, nextPage(1, 3))
        assertEquals(2, nextPage(2, 3))
    }
}
