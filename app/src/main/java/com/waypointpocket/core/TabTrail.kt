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
 * fragments simply produces a bare-only trail, and back falls through
 * to the WebView history and then the exit gate.
 *
 * Entries are fragments ("#routing") or the empty string for the bare
 * load URL a session was seeded with.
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
     * Drop the current entry and return the previous one, or null
     * when there is nothing to walk back to (the trail keeps its last
     * entry so repeated backs do not empty it). The empty string is a
     * legal return: it means "the bare load URL".
     */
    fun back(): String? {
        if (hashes.size <= 1) return null
        hashes.removeAt(hashes.lastIndex)
        return hashes.last()
    }

    /**
     * Start over (fresh load, new server, or a returning session): the
     * trail reflects only states visited from now on, seeded with the
     * state being loaded. A null or empty [fragment] seeds the bare
     * load URL - the dashboard's initial state carries no fragment of
     * its own (it normalises in JS without writing the hash), so back
     * from the first tapped tab must still have somewhere to go.
     */
    fun seed(fragment: String?) {
        hashes.clear()
        hashes.add(fragment ?: "")
    }

    companion object {
        const val DEFAULT_MAX = 16
    }
}