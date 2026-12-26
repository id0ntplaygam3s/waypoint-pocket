package com.waypointpocket

import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.waypointpocket.core.Prefs
import com.waypointpocket.core.SecretStore
import com.waypointpocket.core.UrlUtil
import com.waypointpocket.core.WaypointClient

/**
 * Native settings (D14): manage the saved server profiles - add, switch,
 * remove - and edit the active one: its URL (a changed URL renames the
 * profile, moving its password and remembered tab, never dropping the
 * sign-in), its admin password, the launch splash toggle, or clear all
 * app data (back to first-run setup).
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var secrets: SecretStore
    private lateinit var client: WaypointClient

    private lateinit var profilesList: LinearLayout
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

        profilesList = findViewById(R.id.profiles_list)
        urlField = findViewById(R.id.url_field)
        passwordField = findViewById(R.id.password_field)
        statusText = findViewById(R.id.status_text)
        saveButton = findViewById(R.id.btn_save)
        splashSwitch = findViewById(R.id.switch_splash)
        splashSwitch.isChecked = prefs.splashEnabled

        urlField.setText(prefs.serverUrl ?: "")
        updatePasswordHint()
        renderProfiles()

        findViewById<Button>(R.id.btn_add_server).setOnClickListener { addServerDialog() }
        findViewById<Button>(R.id.btn_test).setOnClickListener { runTest() }
        saveButton.setOnClickListener { save() }
        findViewById<Button>(R.id.btn_clear_all).setOnClickListener { confirmClearAll() }
    }

    // ---- saved server profiles (D14) ----

    private fun renderProfiles() {
        profilesList.removeAllViews()
        val active = prefs.serverUrl
        for (origin in prefs.profiles) {
            val row = layoutInflater.inflate(R.layout.item_server_profile, profilesList, false)
            val name = row.findViewById<TextView>(R.id.profile_name)
            name.text = origin
            if (origin == active) {
                name.setTypeface(name.typeface, Typeface.BOLD)
                name.setTextColor(ContextCompat.getColor(this, R.color.wp_text))
            }
            row.setOnClickListener { switchTo(origin) }
            row.findViewById<TextView>(R.id.profile_remove).setOnClickListener {
                confirmRemove(origin)
            }
            profilesList.addView(row)
        }
    }

    /** Make [origin] the active profile; the editors below follow it. */
    private fun switchTo(origin: String) {
        if (origin == prefs.serverUrl) return
        prefs.switchProfile(origin)
        urlField.setText(origin)
        updatePasswordHint()
        renderProfiles()
        // No finish(): MainActivity reloads the new origin in onResume.
    }

    private fun addServerDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.setup_url_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_URI
            setTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.wp_text))
            setHintTextColor(ContextCompat.getColor(this@SettingsActivity, R.color.wp_faint))
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.settings_add_server)
            .setView(input)
            .setPositiveButton(R.string.settings_add_server) { _, _ ->
                val raw = input.text.toString().trim()
                val server = UrlUtil.parse(raw)
                if (server == null) {
                    toast(R.string.setup_bad_url)
                    return@setPositiveButton
                }
                if (server.origin in prefs.profiles) {
                    toast(R.string.settings_duplicate_server)
                    return@setPositiveButton
                }
                prefs.addProfile(server.origin)
                urlField.setText(server.origin)
                updatePasswordHint()
                renderProfiles()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmRemove(origin: String) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.settings_remove_server, origin))
            .setMessage(R.string.settings_remove_server_message)
            .setPositiveButton(R.string.settings_remove_go) { _, _ ->
                val wasActive = origin == prefs.serverUrl
                prefs.removeProfile(origin)
                secrets.clearPassword(origin)
                if (wasActive) {
                    // The active server changed: leave so MainActivity
                    // loads the next one (or Setup when the list emptied).
                    finish()
                } else {
                    renderProfiles()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ---- active server editors ----

    private fun updatePasswordHint() {
        val origin = prefs.serverUrl
        passwordField.setHint(
            if (origin != null && secrets.getPassword(origin) != null) {
                getString(R.string.settings_password_set)
            } else {
                getString(R.string.password_hint)
            }
        )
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
        val oldOrigin = prefs.serverUrl
        if (oldOrigin != null && newOrigin != oldOrigin) {
            // A changed URL renames the active profile: the password and
            // the remembered tab follow the profile (D14), and cookies
            // are origin-scoped, so the old origin's cookie simply stops
            // being used. Nothing is dropped, no sign-in is lost.
            prefs.renameProfile(oldOrigin, newOrigin)
            secrets.movePassword(oldOrigin, newOrigin)
        }
        val password = passwordField.text.toString()
        if (password.isNotEmpty()) secrets.setPassword(newOrigin, password)

        prefs.splashEnabled = splashSwitch.isChecked
        finish()   // MainActivity reloads in onResume
    }

    private fun confirmClearAll() {
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_all_title)
            .setMessage(R.string.clear_all_message)
            .setPositiveButton(R.string.clear_all_go) { _, _ ->
                prefs.clearAllData()
                secrets.clearAll()
                android.webkit.CookieManager.getInstance().removeAllCookies(null)
                finish()   // MainActivity sees no URL and opens Setup
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun setStatus(text: String) {
        statusText.text = text
    }

    private fun toast(resId: Int) {
        Toast.makeText(this, resId, Toast.LENGTH_SHORT).show()
    }
}
