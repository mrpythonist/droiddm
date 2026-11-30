package com.mrpythonist.droiddm.ui.onboarding

import androidx.annotation.StringRes
import com.mrpythonist.droiddm.R

/**
 * One onboarding page. Text lives in resources; this file only orders the
 * pages and owns the pure paging logic, which is unit-tested.
 */
data class OnboardingPage(
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int,
)

val ONBOARDING_PAGES = listOf(
    OnboardingPage(
        titleRes = R.string.onboarding_page1_title,
        bodyRes = R.string.onboarding_page1_body,
    ),
    OnboardingPage(
        titleRes = R.string.onboarding_page2_title,
        bodyRes = R.string.onboarding_page2_body,
    ),
    OnboardingPage(
        titleRes = R.string.onboarding_page3_title,
        bodyRes = R.string.onboarding_page3_body,
    ),
)

/** Pure paging helpers, unit-tested in OnboardingStateTest. */
fun isLastPage(page: Int, totalPages: Int): Boolean = page >= totalPages - 1

fun nextPage(page: Int, totalPages: Int): Int = (page + 1).coerceAtMost(totalPages - 1)
