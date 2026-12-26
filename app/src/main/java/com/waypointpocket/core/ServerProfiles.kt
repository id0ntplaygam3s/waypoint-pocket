package com.waypointpocket.core

import org.json.JSONArray

/**
 * The saved server profiles as pure list operations (D14). A profile
 * is the origin it points at: adding appends unless it is already
 * saved, renaming replaces the origin in place, removing leaves the
 * first remaining profile as the next active candidate. [Prefs]
 * persists the list (JSON) and the active origin; every decision
 * lives here so it is unit-testable without a [android.content.Context].
 */
object ServerProfiles {

    /** JSON array of origins; an empty list encodes as "[]". */
    fun encode(profiles: List<String>): String = JSONArray(profiles).toString()

    /** Decode a stored list; a missing or malformed one reads as empty. */
    fun decode(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { arr.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /** Append [origin] unless it is already saved. */
    fun add(profiles: List<String>, origin: String): List<String> =
        if (origin in profiles) profiles else profiles + origin

    /** Drop [origin]; a missing origin changes nothing. */
    fun remove(profiles: List<String>, origin: String): List<String> =
        profiles.filterNot { it == origin }

    /** Point [from] at [to], keeping its position in the list. */
    fun rename(profiles: List<String>, from: String, to: String): List<String> =
        profiles.map { if (it == from) to else it }

    /**
     * The origin that should be active after [removed] leaves the list:
     * the first remaining profile, or null when only [removed] was
     * saved (the setup wizard owns the screen then).
     */
    fun nextActive(profiles: List<String>, removed: String): String? =
        profiles.firstOrNull { it != removed }
}