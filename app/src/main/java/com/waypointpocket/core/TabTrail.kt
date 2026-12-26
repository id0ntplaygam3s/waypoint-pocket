package com.waypointpocket.core

/**
 * The app's own fragment history.
 *
 * The dashboard switches tabs with `history.replaceState`, so tab changes
 * never enter the WebView history and its back button could not walk
 * them. The trail records URL fragments as they are observed
 * (WebChromeClient.doUpdateVisitedHistory) and lets back walk through
 * previously visited ones (docs/decisions.md D10).
 *
 * Deliberately dashboard-agnostic: a fragment is just a visited URL
 * state. Nothing inspects the page, injects script or assumes what a
 * fragment means, so any future dashboard works - one that stops using
 * fragments simply produces an empty trail, and back falls through to
 * the WebView history and then the exit gate.
 */
class TabTrail(private val max: Int = DEFAULT_MAX) {

    private val hashes = mutableListOf<String>()

    /** Number of distinct fragments recorded (0 before the first one). */
    val size: Int get() = hashes.size

    /**
     * Record a visited fragment (e.g. "#routing"). Null and empty are
     * ignored, and so is a fragment equal to the current top: loading a
     * seeded state fires the same observation the seed just recorded.
     */
    fun observe(fragment: String?) {
        if (fragment.isNullOrEmpty() || fragment == hashes.lastOrNull()) return
        hashes.add(fragment)
        while (hashes.size > max) hashes.removeAt(0)
    }

    /**
     * Drop the current fragment and return the previous one, or null
     * when there is nothing to walk back to (the trail keeps its last
     * entry so repeated backs do not empty it).
     */
    fun back(): String? {
        if (hashes.size <= 1) return null
        hashes.removeAt(hashes.lastIndex)
        return hashes.last()
    }

    /**
     * Start over (fresh load, new server, or a real page navigation
     * without a fragment): the trail reflects only states visited from
     * now on. A null or empty [fragment] starts empty.
     */
    fun seed(fragment: String?) {
        hashes.clear()
        if (!fragment.isNullOrEmpty()) hashes.add(fragment)
    }

    companion object {
        const val DEFAULT_MAX = 16
    }
}