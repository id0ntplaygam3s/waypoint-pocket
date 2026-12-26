package com.waypointpocket.core

import android.content.Context
import android.content.SharedPreferences

/**
 * Plain (non-secret) app settings: the saved server profiles and the
 * active origin (D14), the remembered dashboard tab per origin (D10)
 * and the launch splash toggle (D12). The admin password lives in
 * [SecretStore], never here - this file is backed up.
 */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("wp_prefs", Context.MODE_PRIVATE)

    init {
        migrateLegacy()
    }

    /**
     * Normalised origin ("scheme://host[:port]") of the active profile,
     * or null when no server is saved (first run, or all data cleared).
     */
    var serverUrl: String?
        get() = sp.getString(KEY_URL, null)
        set(value) {
            sp.edit().putString(KEY_URL, value).apply()
        }

    /** The saved origins, in the order they were added. */
    var profiles: List<String>
        get() = ServerProfiles.decode(sp.getString(KEY_PROFILES, null))
        set(value) {
            sp.edit().putString(KEY_PROFILES, ServerProfiles.encode(value)).apply()
        }

    /**
     * Last visited dashboard tab fragment (e.g. "#routing") for one
     * origin, captured as soon as the tab is observed and restored on
     * the next load (D10). Cleared when the profile is removed or all
     * data is cleared. Null when never recorded.
     */
    fun lastTabFor(origin: String): String? = sp.getString(tabKey(origin), null)

    fun setLastTab(origin: String, fragment: String) {
        sp.edit().putString(tabKey(origin), fragment).apply()
    }

    fun clearLastTab(origin: String) {
        sp.edit().remove(tabKey(origin)).apply()
    }

    /** Brief branded splash on launch (D12); on by default. */
    var splashEnabled: Boolean
        get() = sp.getBoolean(KEY_SPLASH, true)
        set(value) {
            sp.edit().putBoolean(KEY_SPLASH, value).apply()
        }

    // ---- profile operations (D14) ----

    /** Save [origin] as a profile and make it the active one. */
    fun addProfile(origin: String) {
        profiles = ServerProfiles.add(profiles, origin)
        serverUrl = origin
    }

    /** Make an already saved origin the active one. */
    fun switchProfile(origin: String) {
        serverUrl = origin
    }

    /** Drop a profile and its remembered tab; the active origin falls
     *  to the next saved one (null when the list empties). The stored
     *  password is cleared by the caller ([SecretStore]). */
    fun removeProfile(origin: String) {
        profiles = ServerProfiles.remove(profiles, origin)
        clearLastTab(origin)
        if (serverUrl == origin) {
            serverUrl = ServerProfiles.nextActive(profiles, origin)
        }
    }

    /** Point an active profile at a new origin, keeping its place in
     *  the list and its remembered tab; the stored password moves in
     *  [SecretStore] so a rename never drops the sign-in (D14). When
     *  [to] is already saved, the two profiles merge into [to]. */
    fun renameProfile(from: String, to: String) {
        val merging = from != to && to in profiles
        profiles = if (merging) {
            profiles.filterNot { it == from }
        } else {
            ServerProfiles.rename(profiles, from, to)
        }
        lastTabFor(from)?.let { setLastTab(to, it) }
        clearLastTab(from)
        if (serverUrl == from) {
            serverUrl = to
        }
    }

    /** Forget every server and remembered tab (clear all data); the
     *  splash toggle stays. */
    fun clearAllData() {
        profiles.forEach { clearLastTab(it) }
        profiles = emptyList()
        serverUrl = null
    }

    // ---- legacy migration (single-server installs, pre-0.2.0) ----

    /**
     * Seed the profile list from the legacy single [serverUrl] and move
     * the legacy remembered tab to it. Runs once per install: the
     * legacy keys are removed after the move, and a seeded profile
     * list never re-migrates.
     */
    private fun migrateLegacy() {
        if (sp.getString(KEY_PROFILES, null) == null) {
            val legacy = serverUrl
            if (legacy != null) {
                sp.edit().putString(KEY_PROFILES, ServerProfiles.encode(listOf(legacy))).apply()
            }
        }
        val legacyTab = sp.getString(KEY_LAST_TAB, null)
        if (legacyTab != null) {
            serverUrl?.let { setLastTab(it, legacyTab) }
            sp.edit().remove(KEY_LAST_TAB).apply()
        }
    }

    private fun tabKey(origin: String): String = "$KEY_LAST_TAB::$origin"

    companion object {
        private const val KEY_URL = "server_url"
        private const val KEY_PROFILES = "server_profiles"
        private const val KEY_LAST_TAB = "last_tab_hash"
        private const val KEY_SPLASH = "splash_enabled"
    }
}