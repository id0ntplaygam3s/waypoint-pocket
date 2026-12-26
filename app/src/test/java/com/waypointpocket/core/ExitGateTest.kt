package com.waypointpocket.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ExitGateTest {

    @Test
    fun firstPressConfirms() {
        // lastBackAt = 0 means no press yet.
        assertEquals(ExitGate.Action.CONFIRM, ExitGate.decide(0, 5_000))
    }

    @Test
    fun secondPressWithinTheWindowExits() {
        assertEquals(
            ExitGate.Action.EXIT,
            ExitGate.decide(1_000, 1_000 + ExitGate.WINDOW_MS - 1)
        )
    }

    @Test
    fun pressAfterTheWindowConfirmsAgain() {
        assertEquals(
            ExitGate.Action.CONFIRM,
            ExitGate.decide(1_000, 1_000 + ExitGate.WINDOW_MS)
        )
    }

    @Test
    fun confirmRefreshesTheWindow() {
        // The activity records lastBackAt on every press; a confirm thus
        // restarts the window from its own timestamp.
        var last = 0L
        assertEquals(ExitGate.Action.CONFIRM, ExitGate.decide(last, 1_000))
        last = 1_000
        // 1.5 s after the confirm: still inside the window -> exit.
        assertEquals(ExitGate.Action.EXIT, ExitGate.decide(last, 2_500))
        // A press long after that confirms again.
        assertEquals(
            ExitGate.Action.CONFIRM,
            ExitGate.decide(2_500, 2_500 + ExitGate.WINDOW_MS + 1)
        )
    }
}