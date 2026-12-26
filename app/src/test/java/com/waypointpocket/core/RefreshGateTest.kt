package com.waypointpocket.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshGateTest {

    @Test
    fun armsWhenEverythingIsAtTheTop() {
        val gate = RefreshGate()
        assertFalse(gate.childCanScrollUp(windowScrolledUp = false))
    }

    @Test
    fun doesNotArmWhileAnInnerScrollerIsScrolled() {
        // Regression: the window-only gate armed the refresh whenever
        // scrollY == 0, so a pull on a scrolled table refreshed the page
        // instead of scrolling the table back to its top.
        val gate = RefreshGate()
        gate.innerScrolledUp = true
        assertTrue(gate.childCanScrollUp(windowScrolledUp = false))
    }

    @Test
    fun doesNotArmWhileTheWindowIsScrolled() {
        val gate = RefreshGate()
        assertTrue(gate.childCanScrollUp(windowScrolledUp = true))
        gate.innerScrolledUp = true
        assertTrue(gate.childCanScrollUp(windowScrolledUp = true))
    }

    @Test
    fun armsAgainOnceTheInnerScrollerReachesItsTop() {
        val gate = RefreshGate()
        gate.innerScrolledUp = true
        assertTrue(gate.childCanScrollUp(windowScrolledUp = false))
        gate.innerScrolledUp = false
        assertFalse(gate.childCanScrollUp(windowScrolledUp = false))
    }
}
