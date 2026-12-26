package com.waypointpocket.core

/**
 * Decides when the pull-to-refresh gesture may arm (D13). The dashboard
 * scrolls its tables inside the WebView, which no native scroll listener
 * sees, so the window scroll position alone is not enough: a pull while
 * any inner scroller is still scrolled must scroll that scroller, not
 * refresh. The inner state is probed from the page by [InnerScrollProbe]
 * and written to [innerScrolledUp] on every touch.
 */
class RefreshGate {

    /** True while any inner scroller on the page is scrolled (D13). */
    @Volatile
    var innerScrolledUp: Boolean = false

    /**
     * @return true when the content under the gesture can still scroll
     *   up - the window itself or an inner scroller. While true,
     *   SwipeRefreshLayout leaves the pull to the child.
     */
    fun childCanScrollUp(windowScrolledUp: Boolean): Boolean =
        windowScrolledUp || innerScrolledUp
}
