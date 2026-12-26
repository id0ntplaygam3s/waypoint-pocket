package com.waypointpocket

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import android.view.ViewConfiguration
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.waypointpocket.core.DragArmTick

/**
 * SwipeRefreshLayout with the haptic tick (D15): when a pull-to-refresh
 * drag crosses the distance at which releasing would refresh - the
 * spinner is then fully out and the gesture is committed - the device
 * ticks once. The tick marks the commitment moment, not the spinner
 * appearing (which happens at the touch slop, on gestures that may
 * still snap back).
 *
 * SwipeRefreshLayout keeps its drag state private, so the tick decision
 * lives in [DragArmTick] and is fed from the public surface: the touch
 * stream (this class sees every event of a gesture through
 * onInterceptTouchEvent/onTouchEvent) plus [canChildScrollUp] and
 * [isRefreshing], which are exactly the states that keep the gesture
 * from being a refresh.
 */
class HapticSwipeRefreshLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SwipeRefreshLayout(context, attrs) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val triggerDistance =
        DragArmTick.triggerDistance(touchSlop, progressViewEndOffset)

    /** Y of the current gesture's ACTION_DOWN (0 = none in flight). */
    private var downY = 0f

    /** Whether the current gesture already ticked. */
    private var ticked = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val result = super.onInterceptTouchEvent(ev)
        trackDrag(ev)
        return result
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val result = super.onTouchEvent(ev)
        trackDrag(ev)
        return result
    }

    private fun trackDrag(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = ev.y
                ticked = false
            }
            MotionEvent.ACTION_MOVE -> {
                val blocked = canChildScrollUp() || isRefreshing
                if (DragArmTick.shouldTick(ev.y - downY, triggerDistance, ticked, blocked)) {
                    ticked = true
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                }
            }
            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> ticked = false
        }
    }
}
