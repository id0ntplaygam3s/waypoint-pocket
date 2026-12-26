package com.waypointpocket

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.waypointpocket.core.Prefs
import com.waypointpocket.core.SecretStore
import com.waypointpocket.core.UrlUtil
import com.waypointpocket.core.WaypointClient

/**
 * Native settings: change the server URL (which clears the stored
 * password and cookies - they belong to the old server), change the
 * admin password, toggle the launch splash, or clear all app data
 * (back to first-run setup).
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var secrets: SecretStore
    private lateinit var client: WaypointClient

    private lateinit var urlField: EditText
    private lateinit var passwordField: EditText
    private lateinit var statusText: TextView
    private lateinit var saveButton: Button
    private lateinit var splashSwitch: SwitchCompat

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        secrets = SecretStore(this)
        client = WaypointClient()
        setContentView(R.layout.activity_settings)

        urlField = findViewById(R.id.url_field)
        passwordField = findViewById(R.id.password_field)
        statusText = findViewById(R.id.status_text)
        saveButton = findViewById(R.id.btn_save)
        splashSwitch = findViewById(R.id.switch_splash)
        splashSwitch.isChecked = prefs.splashEnabled

        urlField.setText(prefs.serverUrl ?: "")
        passwordField.setHint(
            if (secrets.getPassword() != null) {
                getString(R.string.settings_password_set)
            } else {
                getString(R.string.password_hint)
            }
        )

        findViewById<Button>(R.id.btn_test).setOnClickListener { runTest() }
        saveButton.setOnClickListener { save() }
        findViewById<Button>(R.id.btn_clear_all).setOnClickListener { confirmClearAll() }
    }

    private fun runTest() {
        val raw = urlField.text.toString().trim()
        if (UrlUtil.parse(raw) == null) {
            setStatus(getString(R.string.setup_bad_url))
            return
        }
        setStatus(getString(R.string.setup_testing))
        Thread {
            val result = client.testConnection(raw)
            runOnUiThread {
                when (result) {
                    is WaypointClient.TestResult.Success ->
                        setStatus(getString(R.string.setup_connected, result.origin))
                    is WaypointClient.TestResult.Failure -> {
                        val detail = result.attempts.joinToString("; ") { (url, why) ->
                            "$url - $why"
                        }
                        setStatus(getString(R.string.setup_failed, detail))
                    }
                }
            }
        }.start()
    }

    private fun save() {
        val raw = urlField.text.toString().trim()
        val server = UrlUtil.parse(raw)
        if (server == null) {
            setStatus(getString(R.string.setup_bad_url))
            return
        }
        val newOrigin = server.origin
        val urlChanged = newOrigin != prefs.serverUrl

        if (urlChanged) {
            // The password and the session belong to the old server (D6);
            // so does the remembered tab (D10).
            secrets.clearPassword()
            prefs.lastTabHash = null
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
        }
        val password = passwordField.text.toString()
        if (password.isNotEmpty()) secrets.setPassword(password)

        prefs.splashEnabled = splashSwitch.isChecked
        prefs.serverUrl = newOrigin
        finish()   // MainActivity reloads in onResume
    }

    private fun confirmClearAll() {
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_all_title)
            .setMessage(R.string.clear_all_message)
            .setPositiveButton(R.string.clear_all_go) { _, _ ->
                prefs.serverUrl = null
                prefs.lastTabHash = null
                secrets.clearPassword()
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                finish()   // MainActivity sees no URL and opens Setup
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setStatus(text: String) {
        statusText.text = text
    }
}
