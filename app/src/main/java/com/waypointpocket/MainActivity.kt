package com.waypointpocket

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.waypointpocket.core.AuthFlow
import com.waypointpocket.core.ExitGate
import com.waypointpocket.core.InnerScrollProbe
import com.waypointpocket.core.Prefs
import com.waypointpocket.core.RefreshGate
import com.waypointpocket.core.SecretStore
import com.waypointpocket.core.TabTrail
import com.waypointpocket.core.UrlUtil
import com.waypointpocket.core.WaypointClient
import org.json.JSONObject

/**
 * The main screen: a full-screen WebView loading the live Waypoint
 * dashboard (the product invariant - AGENTS.md). Native extras: the auto
 * sign-in flow (D2/D3), an offline/error panel with Retry and Settings,
 * pull-to-refresh at the very top only - the window and any inner
 * scroller must be at their top (D13) - and the back button walking the
 * recorded tab trail, then the WebView history, then a
 * confirm-then-exit gate (D10).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var secrets: SecretStore
    private lateinit var client: WaypointClient

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var web: WebView
    private lateinit var errorPanel: View
    private lateinit var errorText: TextView

    /** The app's own fragment history for the back button (D10). */
    private val tabTrail = TabTrail()

    /** True once the dashboard has produced any URL fragment. Sticky
     *  for the session: while false, back walks the WebView's own
     *  history instead of the trail (D10 future-compat rule). */
    private var sawFragments = false

    /** Uptime of the previous exit-gate press (0 = none yet). */
    private var lastBackAt = 0L

    /** Origin of the URL the WebView last loaded, to tell a returning
     *  session from a server change when restoring the tab (D10). */
    private var loadedOrigin: String? = null

    /** csrf token from a fresh login, waiting to be written into localStorage. */
    private var pendingCsrf: String? = null

    /** Whether a pull may arm the refresh: window and inner scrollers (D13). */
    private val refreshGate = RefreshGate()

    /** Set when the main frame failed; keeps the error panel up through
     *  the built-in error page's onPageFinished. */
    private var lastMainFrameError = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        secrets = SecretStore(this)
        client = WaypointClient()

        setContentView(R.layout.activity_main)
        swipe = findViewById(R.id.swipe)
        web = findViewById(R.id.web)
        errorPanel = findViewById(R.id.error_panel)
        errorText = findViewById(R.id.error_text)

        // Overflow menu: the app-settings entry point while online (D9).
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayShowTitleEnabled(false)

        setupWebView()

        swipe.setOnRefreshListener { beginLoad(reload = true) }
        findViewById<Button>(R.id.btn_retry).setOnClickListener { beginLoad(reload = true) }
        findViewById<Button>(R.id.btn_error_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Back walks the recorded tab trail first, then the WebView's
        // own history (only while the dashboard has produced no
        // fragments), then confirms once and exits (D10).
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val previous = tabTrail.back()
                if (previous != null) {
                    val origin = prefs.serverUrl
                    if (origin != null) {
                        web.loadUrl(dashboardUrl(origin, previous))
                        return
                    }
                }
                if (!sawFragments && web.isVisible && web.canGoBack()) {
                    web.goBack()
                    return
                }
                val now = SystemClock.uptimeMillis()
                if (ExitGate.decide(lastBackAt, now) == ExitGate.Action.EXIT) {
                    finish()
                } else {
                    lastBackAt = now
                    Toast.makeText(
                        this@MainActivity, R.string.back_exit_hint, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        val url = prefs.serverUrl
        if (url == null) {
            // First run (or all data cleared): the setup wizard owns the
            // screen. Finish this instance so back-from-setup exits the
            // app; SetupActivity launches a fresh MainActivity on save.
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }
        // Covers first load, retry after offline, and returning from
        // Settings with a changed server.
        beginLoad()
    }

    override fun onPause() {
        super.onPause()
        // Belt and braces: doUpdateVisitedHistory persists every tab
        // change (D10); this catches a fragment the page set without a
        // visited-history update. A bare URL (no fragment) keeps
        // whatever was stored before.
        val origin = prefs.serverUrl
        if (origin != null) {
            UrlUtil.fragmentOf(web.url)?.let { prefs.setLastTab(origin, it) }
        }
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == R.id.action_settings) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true   // the dashboard keeps csrf in localStorage
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            // The dashboard switches tabs with history.replaceState, so
            // tab changes never enter the WebView history. This fires on
            // every URL state change - the trail records them (D10). No
            // JS is injected and nothing is assumed about what a
            // fragment means: a dashboard without fragments simply never
            // feeds the trail.
            //
            // The visited tab is persisted here too, not only in
            // onPause (D10): a process death that skips pause (swiped
            // from recents, low-memory kill) used to lose the current
            // tab. Only fragments are recorded; a bare URL keeps
            // whatever was stored before.
            override fun doUpdateVisitedHistory(
                view: WebView,
                url: String?,
                isReload: Boolean
            ) {
                val fragment = UrlUtil.fragmentOf(url)
                if (fragment != null) {
                    tabTrail.observe(fragment)
                    sawFragments = true
                    prefs.serverUrl?.let { prefs.setLastTab(it, fragment) }
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val url = request.url
                val scheme = url.scheme
                if (scheme != "http" && scheme != "https") {
                    openExternal(url)
                    return true
                }
                // Same-origin navigation stays in the app; anything else
                // (another host or port) opens in the phone browser.
                if (originOf(url) != prefs.serverUrl) {
                    openExternal(url)
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView, url: String) {
                swipe.isRefreshing = false
                if (!lastMainFrameError) {
                    errorPanel.isVisible = false
                    web.isVisible = true
                }
                lastMainFrameError = false
                // Fresh document: reset the gate and reinstall the
                // inner-scroll probe (idempotent; D13).
                refreshGate.innerScrolledUp = false
                view.evaluateJavascript(InnerScrollProbe.INSTALL, null)
                // Install the fresh csrf token into the dashboard's own
                // localStorage key, then reload once so the page picks it up.
                val csrf = pendingCsrf
                if (csrf != null) {
                    pendingCsrf = null
                    view.evaluateJavascript(
                        "localStorage.setItem('wp.admin_csrf', ${JSONObject.quote(csrf)})",
                        null
                    )
                    view.reload()
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) {
                    lastMainFrameError = true
                    showError(error)
                }
            }
        }

        // Pull to refresh arms only at the very top: the window and any
        // inner scroller on the page must be at their top (D13). The
        // dashboard scrolls its tables inside the page, invisible to
        // native scroll listeners, so the page probe feeds the gate.
        swipe.setOnChildScrollUpCallback { _, _ ->
            refreshGate.childCanScrollUp(web.canScrollVertically(-1))
        }
        web.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_DOWN ||
                ev.actionMasked == MotionEvent.ACTION_MOVE
            ) {
                web.evaluateJavascript(InnerScrollProbe.QUERY) { result ->
                    refreshGate.innerScrolledUp = result == "true"
                }
            }
            false
        }
    }

    // ---- load / auth flow ----

    /**
     * @param reload true when the user asked for a refresh (swipe or
     *   Retry): the loaded document reloads in place, keeping the
     *   current tab. The automatic path keeps the fragment-first
     *   loadUrl semantics (D10, D13).
     */
    private fun beginLoad(reload: Boolean = false) {
        val origin = prefs.serverUrl ?: return
        lastMainFrameError = false
        refreshGate.innerScrolledUp = false
        swipe.isRefreshing = true
        Thread {
            val outcome = resolveAuth(origin)
            runOnUiThread { applyOutcome(origin, outcome, reload) }
        }.start()
    }

    /**
     * Loads the dashboard at the origin, restoring the visited tab
     * (D10): the live fragment wins while the same server is loaded
     * (a Settings round-trip without a change); otherwise the stored
     * one restores the session (process death, fresh instance). The
     * trail is re-seeded from it, so a reload is a fresh session.
     */
    private fun loadDashboard(origin: String, reload: Boolean = false) {
        val fragment = if (loadedOrigin == origin) {
            UrlUtil.fragmentOf(web.url) ?: prefs.lastTabFor(origin)
        } else {
            prefs.lastTabFor(origin)
        }
        loadedOrigin = origin
        tabTrail.seed(fragment)
        // A tab lives in the URL fragment, so loadUrl on the same URL is
        // a fragment-only navigation that reloads nothing (D13): a
        // user-initiated refresh reloads the document instead.
        if (reload) {
            web.reload()
        } else {
            web.loadUrl(dashboardUrl(origin, fragment))
        }
    }

    /** origin + "/" with no fragment, origin + fragment with one. */
    private fun dashboardUrl(origin: String, fragment: String?): String =
        if (fragment.isNullOrEmpty()) "$origin/" else "$origin$fragment"

    /**
     * Runs the D2/D3 decision off the main thread: a stored cookie that
     * still probes 200 skips login; a 401 (server restart / expiry)
     * triggers exactly one re-login; a failed login checks open mode.
     */
    private fun resolveAuth(origin: String): AuthFlow.Outcome {
        val password = secrets.getPassword(origin)
        if (password == null) return AuthFlow.decide(false, null, null)

        val cookieManager = android.webkit.CookieManager.getInstance()
        val existing = readCookieValue(cookieManager.getCookie(origin))
        if (existing != null) {
            when (client.probeDashboard(origin, existing)) {
                200 -> return AuthFlow.decide(true, null, null)   // cookie still valid
                401 -> {
                    // Server restart or session expiry: exactly one re-login.
                    val login = client.login(origin, password)
                    if (login is AuthFlow.LoginOutcome.Success) {
                        installSession(origin, login, cookieManager)
                    }
                    return AuthFlow.decide(true, login, null)
                }
                else -> { /* probe failed: fall through to a full login */ }
            }
        }
        val login = client.login(origin, password)
        val open = if (login is AuthFlow.LoginOutcome.InvalidPassword) {
            client.openProbe(origin)
        } else {
            null
        }
        if (login is AuthFlow.LoginOutcome.Success) {
            installSession(origin, login, cookieManager)
        }
        return AuthFlow.decide(true, login, open)
    }

    private fun installSession(
        origin: String,
        login: AuthFlow.LoginOutcome.Success,
        cookieManager: android.webkit.CookieManager
    ) {
        pendingCsrf = login.csrf
        cookieManager.setCookie(
            origin, "${WaypointClient.SESSION_COOKIE}=${login.sessionCookie}; Path=/"
        )
    }

    private fun applyOutcome(
        origin: String,
        outcome: AuthFlow.Outcome,
        reload: Boolean = false
    ) {
        swipe.isRefreshing = false
        when (outcome) {
            is AuthFlow.Outcome.AskPassword -> askForPassword(origin)
            // Load, LoadOpen and LoadSignedIn all load the dashboard; the
            // session cookie and csrf were already installed in resolveAuth.
            else -> loadDashboard(origin, reload)
        }
    }

    /** The sign-in prompt: one ask, user-driven. Never an automatic loop. */
    private fun askForPassword(origin: String) {
        val input = EditText(this).apply {
            inputType =
                android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setHint(getString(R.string.password_hint))
            setTextColor(Color.WHITE)
            setHintTextColor(resources.getColor(R.color.wp_faint, null))
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.signin_title)
            .setMessage(R.string.signin_message)
            .setView(input)
            .setPositiveButton(R.string.signin_go) { _, _ ->
                val typed = input.text.toString()
                Thread {
                    val login = client.login(origin, typed)
                    runOnUiThread {
                        if (login is AuthFlow.LoginOutcome.Success) {
                            secrets.setPassword(origin, typed)
                            pendingCsrf = login.csrf
                            android.webkit.CookieManager.getInstance().setCookie(
                                origin,
                                "${WaypointClient.SESSION_COOKIE}=${login.sessionCookie}; Path=/"
                            )
                            loadDashboard(origin)
                        } else {
                            Toast.makeText(
                                this, R.string.signin_failed, Toast.LENGTH_SHORT
                            ).show()
                            askForPassword(origin)   // re-ask: user-driven, not a loop
                        }
                    }
                }.start()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---- error panel ----

    private fun showError(error: WebResourceError) {
        errorText.text = when (error.errorCode) {
            android.webkit.WebViewClient.ERROR_HOST_LOOKUP ->
                getString(R.string.error_host, prefs.serverUrl ?: "")
            android.webkit.WebViewClient.ERROR_CONNECT,
            android.webkit.WebViewClient.ERROR_IO,
            android.webkit.WebViewClient.ERROR_TIMEOUT ->
                getString(R.string.error_unreachable, prefs.serverUrl ?: "")
            else -> getString(R.string.error_generic, error.description?.toString() ?: "")
        }
        errorPanel.isVisible = true
        web.isVisible = false
        // The error panel owns the screen: no touch reaches the probe,
        // so a stale inner-scroll flag must not block the pull (D13).
        refreshGate.innerScrolledUp = false
    }

    // ---- helpers ----

    private fun openExternal(url: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, url))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    private fun originOf(url: Uri): String = buildString {
        append(url.scheme).append("://").append(url.host)
        val port = url.port
        val defaultPort = if (url.scheme == "http") 80 else 443
        if (port != -1 && port != defaultPort) append(":").append(port)
    }

    private fun readCookieValue(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return raw.substringBefore(';').trim().ifEmpty { null }
    }
}
