# Upstream needs

Dashboard problems Waypoint Pocket can only work around locally (layout
fixes live in the app). Anything that ideally belongs in the Waypoint repo
itself is listed here, newest first.

## Dashboard tab switches do not push history entries

Switching Overview / Routing / Backends / Learned stats / Settings calls
`history.replaceState` (`wp/dashboard/index.html`, tab switch), which
replaces the current entry instead of adding one. A hosting app's back
button therefore has nothing to walk: `WebView.canGoBack()` stays false
and the first back press exits the app instead of returning to the
previous tab. Waypoint Pocket currently mirrors the dashboard's own
history and exits.

Ask: use `history.pushState` per tab switch (or a hash route per tab) so
embedded hosts get a walkable history. Pocket-side workaround: none -
the app must not drive the page's tabs through JS (no bridge by spec).
