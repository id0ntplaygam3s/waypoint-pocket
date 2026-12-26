package com.waypointpocket.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Plain (non-secret) app settings. The admin password lives in
 * [SecretStore], never here - this file is backed up.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("wp_prefs", Context.MODE_PRIVATE)

    /** Normalised origin ("scheme://host[:port]"), or null on first run. */
    var serverUrl: String?
        get() = sp.getString(KEY_URL, null)
        set(value) {
            sp.edit().putString(KEY_URL, value).apply()
        }

    /**
     * Last visited dashboard tab fragment (e.g. "#routing"), captured on
     * pause and restored on the next load (D10). Cleared when the server
     * URL changes or all data is cleared. Null when never recorded.
     */
    var lastTabHash: String?
        get() = sp.getString(KEY_LAST_TAB, null)
        set(value) {
            sp.edit().putString(KEY_LAST_TAB, value).apply()
        }

    /** Brief branded splash on launch (D12); on by default. */
    var splashEnabled: Boolean
        get() = sp.getBoolean(KEY_SPLASH, true)
        set(value) {
            sp.edit().putBoolean(KEY_SPLASH, value).apply()
        }

    companion object {
        private const val KEY_URL = "server_url"
        private const val KEY_LAST_TAB = "last_tab_hash"
        private const val KEY_SPLASH = "splash_enabled"
    }
}
