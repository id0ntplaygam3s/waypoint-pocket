package com.waypointpocket.core

/**
 * The pure decision behind the haptic tick (D15): when a pull-to-refresh
 * drag crosses the distance at which releasing would refresh, the app
 * ticks once. SwipeRefreshLayout's own trigger math is private, so it is
 * reproduced here from its public pieces: the drag overscroll is
 * `(y - downY - touchSlop) * DRAG_RATE` with DRAG_RATE 0.5, and the
 * release refreshes past `mTotalDragDistance`, which equals
 * [androidx.swiperefreshlayout.widget.SwipeRefreshLayout.getProgressViewEndOffset].
 * Solving for the raw finger distance gives
 * `touchSlop + 2 * endOffset`.
 */
object DragArmTick {

    /** Raw finger travel (px) at which the release would refresh. */
    fun triggerDistance(touchSlopPx: Int, endOffsetPx: Int): Int =
        touchSlopPx + endOffsetPx * 2

    /**
     * @param dragPx travel below the ACTION_DOWN point, in px.
     * @param triggerDistance from [triggerDistance].
     * @param alreadyTicked this gesture already ticked (one tick per
     *   gesture, never per MOVE event).
     * @param gestureBlocked the refresh is not on this gesture: the
     *   child can still scroll up (D13 gate), or a refresh is already
     *   running.
     */
    fun shouldTick(
        dragPx: Float,
        triggerDistance: Int,
        alreadyTicked: Boolean,
        gestureBlocked: Boolean
    ): Boolean =
        !alreadyTicked && !gestureBlocked && dragPx > triggerDistance
}
