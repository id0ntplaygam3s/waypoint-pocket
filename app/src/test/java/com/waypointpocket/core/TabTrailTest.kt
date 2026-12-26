package com.waypointpocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabTrailTest {

    @Test
    fun emptyTrailHasNothingToWalk() {
        val trail = TabTrail()
        assertEquals(0, trail.size)
        assertNull(trail.back())
    }

    @Test
    fun observeIgnoresNullAndEmpty() {
        val trail = TabTrail()
        trail.observe(null)
        trail.observe("")
        assertEquals(0, trail.size)
    }

    @Test
    fun observePushesDistinctFragments() {
        val trail = TabTrail()
        trail.observe("#overview")
        trail.observe("#routing")
        assertEquals(2, trail.size)
        // Back pops the current one and returns the previous.
        assertEquals("#overview", trail.back())
        assertEquals(1, trail.size)
    }

    @Test
    fun observeDedupesTheTop() {
        val trail = TabTrail()
        trail.observe("#routing")
        // Loading a seeded state re-fires the same observation.
        trail.observe("#routing")
        assertEquals(1, trail.size)
    }

    @Test
    fun singleEntryNeverPops() {
        val trail = TabTrail()
        trail.observe("#routing")
        assertNull(trail.back())
        assertEquals(1, trail.size)
    }

    @Test
    fun observeCapsAtMax() {
        val trail = TabTrail(max = 3)
        trail.observe("#a")
        trail.observe("#b")
        trail.observe("#c")
        trail.observe("#d")
        assertEquals(3, trail.size)
        // The oldest ("#a") was dropped: back returns "#c" then "#b".
        assertEquals("#c", trail.back())
        assertEquals("#b", trail.back())
        assertNull(trail.back())
    }

    @Test
    fun seedReplacesEverything() {
        val trail = TabTrail()
        trail.observe("#a")
        trail.observe("#b")
        trail.seed("#c")
        assertEquals(1, trail.size)
        assertNull(trail.back())
        // Observations continue from the seed.
        trail.observe("#d")
        assertEquals("#c", trail.back())
    }

    @Test
    fun seedWithNullStartsAtTheBareUrl() {
        // The bare load URL is a seeded state: back from the first
        // tapped tab must return to it, not fall through to the gate.
        val trail = TabTrail()
        trail.observe("#a")
        trail.seed(null)
        assertEquals(1, trail.size)
        assertNull(trail.back())
        trail.observe("#b")
        assertEquals("", trail.back())
        assertEquals(1, trail.size)
    }
}