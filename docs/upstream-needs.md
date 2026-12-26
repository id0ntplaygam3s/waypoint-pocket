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
previous tab.

Ask: use `history.pushState` per tab switch (or a hash route per tab) so
embedded hosts get a walkable history. Pocket-side workaround (0.1.1):
the app records every URL fragment the dashboard switches to
(`WebViewClient.doUpdateVisitedHistory`) and back walks that trail, so
back returns to the previous tab with no JS involved (D10). A
dashboard without hash tabs degrades to plain WebView history.
