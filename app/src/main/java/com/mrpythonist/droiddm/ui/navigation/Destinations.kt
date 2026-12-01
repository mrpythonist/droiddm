package com.mrpythonist.droiddm.ui.navigation

/** All destinations in the app shell (Phase 6 adds Downloads, Details, Settings). */
sealed class Destination(val route: String) {
    data object Onboarding : Destination("onboarding")
    data object Home : Destination("home")
    data object Permissions : Destination("permissions")
    data object Downloads : Destination("downloads")
    data object Settings : Destination("settings")
    data object Privacy : Destination("privacy")

    /** One download's details, by task or history id. */
    data class Details(val taskId: String) : Destination("details/$taskId") {
        companion object {
            const val ROUTE = "details/{taskId}"
            const val ARG_TASK_ID = "taskId"
        }
    }
}
