package com.waypointpocket.core

/**
 * The exit confirmation (docs/decisions.md D10): the first back press at
 * the top of the app shows a toast; a second press within [WINDOW_MS]
 * exits. Pure so the timing rule is unit-testable.
 */
object ExitGate {

    const val WINDOW_MS = 2000L

    enum class Action { CONFIRM, EXIT }

    /** [lastBackAt] is [SystemClock.uptimeMillis] of the previous press
     *  (0 = none recorded yet); [now] the current one. */
    fun decide(lastBackAt: Long, now: Long): Action {
        if (lastBackAt == 0L) return Action.CONFIRM
        return if (now - lastBackAt < WINDOW_MS) Action.EXIT else Action.CONFIRM
    }
}