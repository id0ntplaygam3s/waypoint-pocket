package com.waypointpocket.core

/**
 * The page-side half of the refresh gate (D13). The dashboard scrolls
 * its tables inside the WebView, invisible to native scroll listeners;
 * this read-only capture-phase probe answers one question - is any
 * inner scroller on the page scrolled away from its top - and exposes
 * it as `window.__wpInnerUp` for the native side to read with
 * `evaluateJavascript`.
 *
 * Scrollers are found as they scroll (the capture-phase scroll listener
 * sees every scroller, wherever the touch was) and remembered; the
 * answer is then the OR over all remembered scrollers, pruned of
 * detached nodes. That is deliberately NOT "the scroller under the
 * touch": a pull starting on the sticky header must not arm the refresh
 * while a table elsewhere on the page is still scrolled (the 0.1.2 gate
 * felt arbitrary exactly there). It never changes the page: dashboard
 * state stays owned by the page (the no-bridge invariant, scoped by
 * D13).
 */
object InnerScrollProbe {

    /** Idempotent install script; safe to run on every page load. */
    val INSTALL = """
        (function () {
          if (window.__wpInnerGate) return;
          window.__wpInnerGate = true;
          var scrollers = [];
          function isScroller(el) {
            if (!el || el.nodeType !== 1) return false;
            var s = getComputedStyle(el);
            return (s.overflowY === "auto" || s.overflowY === "scroll") &&
              el.scrollHeight > el.clientHeight + 1;
          }
          function remember(el) {
            if (isScroller(el) && scrollers.indexOf(el) < 0) {
              scrollers.push(el);
            }
          }
          function probe() {
            for (var i = scrollers.length - 1; i >= 0; i--) {
              var el = scrollers[i];
              if (!el.isConnected) { scrollers.splice(i, 1); continue; }
              if (el.scrollTop > 0) return true;
            }
            return false;
          }
          function track(e) {
            if (e.target && e.target.nodeType === 1) remember(e.target);
            window.__wpInnerUp = probe();
          }
          document.addEventListener("touchstart", track, true);
          document.addEventListener("touchmove", track, true);
          document.addEventListener("scroll", track, true);
          window.__wpInnerUp = false;
        })();
    """.trimIndent()

    /**
     * Reads the probed state. `evaluateJavascript` reports a boolean as
     * the string "true" or "false".
     */
    const val QUERY = "window.__wpInnerUp === true"
}
