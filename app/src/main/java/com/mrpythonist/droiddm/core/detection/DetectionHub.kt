package com.mrpythonist.droiddm.core.detection

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One diagnostics entry: a timestamped, human-readable record of what
 * detection saw. The log is capped ([MAX_EVENTS]) and lives only in
 * memory; nothing is written to disk and nothing leaves the device.
 */
data class DetectionEvent(
    /** Wall-clock time in milliseconds, for display only. */
    val timeMs: Long,
    val message: String,
)

/** Counts and the recent event log, as shown on the diagnostics surface. */
data class DetectionDiagnostics(
    val sessionsObserved: Int = 0,
    val transitions: Int = 0,
    val unsupportedSessions: Int = 0,
    val accessibilityHints: Int = 0,
    val events: List<DetectionEvent> = emptyList(),
)

/** Everything the overlay and the Home screen need to know, in one snapshot. */
data class DetectionSnapshot(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val info: PlaybackInfo? = null,
    val policy: AppDetectionPolicy? = null,
    /** Human-readable detection failure, or null when detection is healthy. */
    val error: String? = null,
    val diagnostics: DetectionDiagnostics = DetectionDiagnostics(),
)

/**
 * The detection engine: the state machine plus diagnostics, with no
 * Android classes and no global state, so unit tests can drive it
 * directly. [DetectionHub] owns the single app-wide instance and
 * publishes it as a [StateFlow].
 */
class DetectionEngine {

    private val machine = PlaybackStateMachine()
    private var diagnostics = DetectionDiagnostics()

    var snapshot: DetectionSnapshot = DetectionSnapshot()
        private set

    /**
     * Feeds the current session list (already filtered to live sessions).
     * [enabledPackages] is null when every supported app is enabled;
     * otherwise sessions from other apps are dropped before the state
     * machine ever sees them, so a disabled app can neither show as
     * playing nor change the snapshot.
     */
    fun applySessions(infos: List<PlaybackInfo>, enabledPackages: Set<String>? = null) {
        val visible = if (enabledPackages == null) {
            infos
        } else {
            infos.filter { it.packageName in enabledPackages }
        }
        val active = PlaybackStateMachine.selectActive(visible)
        val transitions = machine.update(active)
        val info = machine.current
        val policy = info?.let { DetectionPolicy.policyFor(it.packageName) }
        var updated = diagnostics
        if (visible.isNotEmpty()) {
            updated = updated.copy(sessionsObserved = updated.sessionsObserved + 1)
        }
        if (transitions.isNotEmpty()) {
            updated = updated.copy(transitions = updated.transitions + transitions.size)
        }
        if (info != null && policy == null) {
            updated = updated.copy(unsupportedSessions = updated.unsupportedSessions + 1)
        }
        for (transition in transitions) {
            updated = addEvent(updated, describe(transition))
        }
        diagnostics = updated
        snapshot = DetectionSnapshot(
            status = machine.status,
            info = info,
            policy = policy,
            error = null,
            diagnostics = diagnostics,
        )
    }

    /** Records a detection failure (listener not enabled, SecurityException). */
    fun reportError(message: String) {
        diagnostics = addEvent(diagnostics, "Detection error: $message")
        snapshot = snapshot.copy(error = message, diagnostics = diagnostics)
    }

    /** Records a filtered accessibility hint. Hints never change playback state. */
    fun reportAccessibilityHint(packageName: String, eventType: Int) {
        diagnostics = diagnostics.copy(
            accessibilityHints = diagnostics.accessibilityHints + 1,
        )
        diagnostics = addEvent(
            diagnostics,
            "Accessibility hint: ${DetectionPolicy.displayNameFor(packageName)} " +
                "(event $eventType)",
        )
        snapshot = snapshot.copy(diagnostics = diagnostics)
    }

    private fun addEvent(
        diagnostics: DetectionDiagnostics,
        message: String,
    ): DetectionDiagnostics {
        val events = (diagnostics.events + DetectionEvent(System.currentTimeMillis(), message))
            .takeLast(MAX_EVENTS)
        return diagnostics.copy(events = events)
    }

    private fun describe(transition: PlaybackTransition): String = when (transition) {
        is PlaybackTransition.Started ->
            "Started: ${transition.info.title ?: "untitled"} " +
            "in ${DetectionPolicy.displayNameFor(transition.info.packageName)}"
        is PlaybackTransition.Resumed ->
            "Resumed in ${DetectionPolicy.displayNameFor(transition.info.packageName)}"
        is PlaybackTransition.Paused ->
            "Paused in ${DetectionPolicy.displayNameFor(transition.info.packageName)}"
        is PlaybackTransition.Stopped ->
            "Stopped in ${DetectionPolicy.displayNameFor(transition.packageName)}"
        is PlaybackTransition.MetadataChanged ->
            "Metadata changed: ${transition.info.title ?: "untitled"}"
    }

    companion object {
        const val MAX_EVENTS = 50
    }
}

/**
 * The app-wide detection state. The [PlaybackDetectionService] feeds it
 * through [reportSessions]; the overlay service and Home collect
 * [snapshot]. Detection never starts a download on its own.
 */
object DetectionHub {

    private var engine = DetectionEngine()
    private val _snapshot = MutableStateFlow(engine.snapshot)
    val snapshot: StateFlow<DetectionSnapshot> = _snapshot.asStateFlow()

    /**
     * The apps detection listens to, or null when every supported app is
     * enabled. The application sets this from the user's Settings
     * choice; until then it is null and nothing is filtered.
     */
    @Volatile
    private var enabledPackages: Set<String>? = null

    /** Applies the user's per-app detection choice. */
    fun setEnabledApps(packages: Set<String>) {
        enabledPackages = packages
    }

    fun reportSessions(infos: List<PlaybackInfo>) {
        engine.applySessions(infos, enabledPackages)
        _snapshot.value = engine.snapshot
    }

    fun reportListenerError(message: String) {
        engine.reportError(message)
        _snapshot.value = engine.snapshot
    }

    fun reportAccessibilityHint(packageName: String, eventType: Int) {
        // A hint from an app the user disabled in Settings is dropped
        // here, the same as its media sessions are.
        if (enabledPackages != null && packageName !in enabledPackages!!) return
        engine.reportAccessibilityHint(packageName, eventType)
        _snapshot.value = engine.snapshot
    }

    /** Test-only: resets the hub to its initial snapshot. */
    fun resetForTests() {
        engine = DetectionEngine()
        _snapshot.value = engine.snapshot
    }
}
