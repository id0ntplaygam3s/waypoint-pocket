package com.waypointpocket

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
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
import com.waypointpocket.core.Prefs
import com.waypointpocket.core.SecretStore
import com.waypointpocket.core.WaypointClient
import org.json.JSONObject

/**
 * The main screen: a full-screen WebView loading the live Waypoint
 * dashboard (the product invariant - AGENTS.md). Native extras: the auto
 * sign-in flow (D2/D3), an offline/error panel with Retry and Settings,
 * pull-to-refresh at the top of the page only, and the back button
 * walking dashboard history.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var secrets: SecretStore
    private lateinit var client: WaypointClient

    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var web: WebView
    private lateinit var errorPanel: View
    private lateinit var errorText: TextView

    /** csrf token from a fresh login, waiting to be written into localStorage. */
    private var pendingCsrf: String? = null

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

        swipe.setOnRefreshListener { beginLoad() }
        findViewById<Button>(R.id.btn_retry).setOnClickListener { beginLoad() }
        findViewById<Button>(R.id.btn_error_settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Back walks dashboard history first; exits only at the top (D2 spec).
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.isVisible && web.canGoBack()) {
                    web.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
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

        // Pull to refresh only works at the top of the page.
        web.setOnScrollChangeListener { _, _, _, _, _ ->
            swipe.isEnabled = web.scrollY == 0
        }
    }

    // ---- load / auth flow ----

    private fun beginLoad() {
        val origin = prefs.serverUrl ?: return
        lastMainFrameError = false
        swipe.isRefreshing = true
        Thread {
            val outcome = resolveAuth(origin)
            runOnUiThread { applyOutcome(origin, outcome) }
        }.start()
    }

    /**
     * Runs the D2/D3 decision off the main thread: a stored cookie that
     * still probes 200 skips login; a 401 (server restart / expiry)
     * triggers exactly one re-login; a failed login checks open mode.
     */
    private fun resolveAuth(origin: String): AuthFlow.Outcome {
        val password = secrets.getPassword()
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

    private fun applyOutcome(origin: String, outcome: AuthFlow.Outcome) {
        swipe.isRefreshing = false
        when (outcome) {
            is AuthFlow.Outcome.AskPassword -> askForPassword(origin)
            // Load, LoadOpen and LoadSignedIn all load the dashboard; the
            // session cookie and csrf were already installed in resolveAuth.
            else -> web.loadUrl("$origin/")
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
                            secrets.setPassword(typed)
                            pendingCsrf = login.csrf
                            android.webkit.CookieManager.getInstance().setCookie(
                                origin,
                                "${WaypointClient.SESSION_COOKIE}=${login.sessionCookie}; Path=/"
                            )
                            web.loadUrl("$origin/")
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
