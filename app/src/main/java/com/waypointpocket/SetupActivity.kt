package com.waypointpocket

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.waypointpocket.core.Prefs
import com.waypointpocket.core.SecretStore
import com.waypointpocket.core.UrlUtil
import com.waypointpocket.core.WaypointClient

/**
 * First-run setup: server URL (with Test connection and clear errors),
 * optional admin password, and the cleartext-HTTP warning (D5). On save
 * the normalised origin goes to [Prefs] and a fresh [MainActivity] takes
 * over.
 */
class SetupActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var secrets: SecretStore
    private lateinit var client: WaypointClient

    private lateinit var urlField: EditText
    private lateinit var passwordField: EditText
    private lateinit var testButton: Button
    private lateinit var saveButton: Button
    private lateinit var statusText: TextView
    private lateinit var cleartextWarning: TextView

    /** Origin that won the last successful Test; cleared when the field is edited. */
    private var testedOrigin: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        secrets = SecretStore(this)
        client = WaypointClient()
        setContentView(R.layout.activity_setup)

        urlField = findViewById(R.id.url_field)
        passwordField = findViewById(R.id.password_field)
        testButton = findViewById(R.id.btn_test)
        saveButton = findViewById(R.id.btn_save)
        statusText = findViewById(R.id.status_text)
        cleartextWarning = findViewById(R.id.cleartext_warning)

        urlField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                testedOrigin = null          // the field changed: re-test to save
                setStatus("")
                updateCleartextWarning()
            }
        })

        testButton.setOnClickListener { runTest() }
        saveButton.setOnClickListener { save() }
        updateCleartextWarning()
    }

    // ---- test connection (D4 probe order) ----

    private fun runTest() {
        val raw = urlField.text.toString().trim()
        if (UrlUtil.parse(raw) == null) {
            setStatus(getString(R.string.setup_bad_url))
            return
        }
        testButton.isEnabled = false
        saveButton.isEnabled = false
        setStatus(getString(R.string.setup_testing))
        Thread {
            val result = client.testConnection(raw)
            runOnUiThread {
                testButton.isEnabled = true
                saveButton.isEnabled = true
                when (result) {
                    is WaypointClient.TestResult.Success -> {
                        testedOrigin = result.origin
                        setStatus(getString(R.string.setup_connected, result.origin))
                    }
                    is WaypointClient.TestResult.Failure -> {
                        testedOrigin = null
                        val detail = result.attempts.joinToString("; ") { (url, why) ->
                            "$url - $why"
                        }
                        setStatus(getString(R.string.setup_failed, detail))
                    }
                }
            }
        }.start()
    }

    // ---- save ----

    private fun save() {
        val raw = urlField.text.toString().trim()
        if (UrlUtil.parse(raw) == null) {
            setStatus(getString(R.string.setup_bad_url))
            return
        }
        saveButton.isEnabled = false
        setStatus(getString(R.string.setup_saving))
        Thread {
            // Use the tested winner when the field is untouched; otherwise
            // probe now (http first, then https - D4). Unreachable servers
            // still save: the offline screen offers Retry.
            val origin = testedOrigin ?: firstReachableOrFirst(raw)
            runOnUiThread {
                prefs.addProfile(origin)
                val password = passwordField.text.toString()
                if (password.isNotEmpty()) secrets.setPassword(origin, password)
                startActivity(Intent(this, MainActivity::class.java))
                finish()
            }
        }.start()
    }

    private fun firstReachableOrFirst(raw: String): String {
        val candidates = UrlUtil.probeOrder(raw)
        if (candidates.isEmpty()) return UrlUtil.parse(raw)!!.origin
        for (candidate in candidates) {
            try {
                // Any HTTP answer means the server is up.
                val url = java.net.URL("$candidate/")
                val conn = url.openConnection() as java.net.HttpURLConnection
                try {
                    conn.connectTimeout = 5000
                    conn.readTimeout = 5000
                    conn.responseCode
                    return candidate
                } finally {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                // try the next candidate
            }
        }
        return candidates.first()
    }

    // ---- cleartext warning (D5) ----

    private fun updateCleartextWarning() {
        val server = UrlUtil.parse(urlField.text.toString().trim())
        cleartextWarning.isVisible = server != null && server.isCleartext
    }

    private fun setStatus(text: String) {
        statusText.text = text
    }
}
