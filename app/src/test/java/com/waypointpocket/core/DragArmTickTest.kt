package com.waypointpocket.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DragArmTickTest {

    // touchSlop 24px, spinner end offset 64px -> trigger at 24 + 128 = 152.
    private val slop = 24
    private val endOffset = 64
    private val trigger = DragArmTick.triggerDistance(slop, endOffset)

    @Test
    fun triggerDistanceSolvesTheDragRateMath() {
        // overscroll = (drag - slop) * 0.5 must exceed endOffset:
        // drag > slop + 2 * endOffset.
        assertTrue(trigger == 152)
    }

    @Test
    fun ticksOncePastTheTrigger() {
        assertTrue(DragArmTick.shouldTick(153f, trigger, alreadyTicked = false, gestureBlocked = false))
        assertFalse(DragArmTick.shouldTick(151f, trigger, alreadyTicked = false, gestureBlocked = false))
    }

    @Test
    fun ticksOnlyOncePerGesture() {
        assertFalse(DragArmTick.shouldTick(200f, trigger, alreadyTicked = true, gestureBlocked = false))
    }

    @Test
    fun noTickWhileTheGateBlocksTheGesture() {
        // Child can still scroll up (D13) or a refresh runs: the pull is
        // not committing to a refresh, so nothing to tick for.
        assertFalse(DragArmTick.shouldTick(400f, trigger, alreadyTicked = false, gestureBlocked = true))
    }

    @Test
    fun noTickOnUpwardOrZeroDrag() {
        assertFalse(DragArmTick.shouldTick(0f, trigger, alreadyTicked = false, gestureBlocked = false))
        assertFalse(DragArmTick.shouldTick(-50f, trigger, alreadyTicked = false, gestureBlocked = false))
    }
}
