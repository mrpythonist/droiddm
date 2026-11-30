package com.mrpythonist.droiddm.ui.navigation

/** All destinations in the Phase 1 app shell. */
sealed class Destination(val route: String) {
    data object Onboarding : Destination("onboarding")
    data object Home : Destination("home")
    data object Permissions : Destination("permissions")
}
