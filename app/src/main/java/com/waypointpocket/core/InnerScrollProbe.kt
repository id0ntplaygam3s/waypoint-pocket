package com.waypointpocket.core

/**
 * The page-side half of the refresh gate (D13). The dashboard scrolls
 * its tables inside the WebView, invisible to native scroll listeners;
 * this read-only capture-phase probe records, on every touch and scroll,
 * whether the scroller at the last touch point - or any of its
 * ancestors - is scrolled away from its top, and exposes the answer as
 * `window.__wpInnerUp` for the native side to read with
 * `evaluateJavascript`. It never changes the page: dashboard state stays
 * owned by the page (the no-bridge invariant, scoped by D13).
 */
object InnerScrollProbe {

    /** Idempotent install script; safe to run on every page load. */
    val INSTALL = """
        (function () {
          if (window.__wpInnerGate) return;
          window.__wpInnerGate = true;
          var pt = null;
          function isScroller(el) {
            var s = getComputedStyle(el);
            return (s.overflowY === "auto" || s.overflowY === "scroll") &&
              el.scrollHeight > el.clientHeight + 1;
          }
          function probe() {
            if (!pt) return false;
            var el = document.elementFromPoint(pt.x, pt.y);
            while (el && el !== document.documentElement) {
              if (isScroller(el) && el.scrollTop > 0) return true;
              el = el.parentElement;
            }
            return false;
          }
          function track(e) {
            var t = e.touches && e.touches[0];
            if (t) pt = { x: t.clientX, y: t.clientY };
            window.__wpInnerUp = probe();
          }
          document.addEventListener("touchstart", track, true);
          document.addEventListener("touchmove", track, true);
          document.addEventListener("scroll", function () {
            window.__wpInnerUp = probe();
          }, true);
          window.__wpInnerUp = false;
        })();
    """.trimIndent()

    /**
     * Reads the probed state. `evaluateJavascript` reports a boolean as
     * the string "true" or "false".
     */
    const val QUERY = "window.__wpInnerUp === true"
}
