package com.waypointpocket.core

import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * The app's whole HTTP surface against Waypoint: connection test, login
 * and dashboard probe. Stdlib [HttpURLConnection] only (docs/decisions.md
 * D1); every call is blocking and runs off the main thread.
 */
class WaypointClient {

    // ---- connection test (setup / settings screens) ----

    sealed interface TestResult {
        /** First probe candidate that answered with any HTTP status. */
        data class Success(val origin: String) : TestResult

        /** Every candidate failed; (url, human-readable reason) per attempt. */
        data class Failure(val attempts: List<Pair<String, String>>) : TestResult
    }

    /**
     * Probe the candidates from [UrlUtil.probeOrder]: with an explicit
     * scheme, once; bare hosts, http then https (D4). Any HTTP answer
     * (even 404 or 500) means the server is up.
     */
    fun testConnection(rawUrl: String): TestResult {
        val attempts = mutableListOf<Pair<String, String>>()
        for (candidate in UrlUtil.probeOrder(rawUrl)) {
            try {
                openAndGet(candidate + "/")
                return TestResult.Success(candidate)
            } catch (e: Exception) {
                attempts += candidate to describe(e)
            }
        }
        return TestResult.Failure(attempts)
    }

    // ---- login (D2) ----

    fun login(origin: String, password: String): AuthFlow.LoginOutcome {
        return try {
            val conn = (URL("$origin/admin/login").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                OutputStreamWriter(conn.outputStream).use {
                    it.write("""{"password": ${JSONObject.quote(password)}}""")
                }
                when (val code = conn.responseCode) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        val session = parseSessionCookie(conn.getHeaderField("Set-Cookie"))
                        when {
                            json.optBoolean("ok") && session != null ->
                                AuthFlow.LoginOutcome.Success(json.optString("csrf", ""), session)
                            else -> AuthFlow.LoginOutcome.InvalidPassword
                        }
                    }
                    401 -> AuthFlow.LoginOutcome.InvalidPassword
                    else -> AuthFlow.LoginOutcome.Unreachable
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            AuthFlow.LoginOutcome.Unreachable
        }
    }

    // ---- dashboard probe / open-mode check ----

    /** Status of GET /admin/api/dashboard with the session cookie, or null. */
    fun probeDashboard(origin: String, sessionCookie: String): Int? {
        return try {
            val conn = (URL("$origin/admin/api/dashboard").openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Cookie", "wp_session=$sessionCookie")
            }
            try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Open-mode check (D3): does the admin API answer without a session? */
    fun openProbe(origin: String): AuthFlow.OpenProbe {
        return try {
            val conn = (URL("$origin/admin/api/dashboard").openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            try {
                when (val code = conn.responseCode) {
                    in 200..299 -> AuthFlow.OpenProbe.Open
                    401 -> AuthFlow.OpenProbe.NotOpen
                    else -> AuthFlow.OpenProbe.Unreachable
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            AuthFlow.OpenProbe.Unreachable
        }
    }

    // ---- helpers ----

    private fun openAndGet(url: String): Int {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
        }
        try {
            return conn.responseCode
        } finally {
            conn.disconnect()
        }
    }

    /** Pull the wp_session value out of a Set-Cookie header value. */
    private fun parseSessionCookie(setCookie: String?): String? {
        if (setCookie == null) return null
        val first = setCookie.substringBefore(';').trim()
        if (!first.startsWith(SESSION_COOKIE + "=")) return null
        return first.substring(SESSION_COOKIE.length + 1).ifEmpty { null }
    }

    /** Human-readable reason for a failed probe (ASCII only). */
    private fun describe(e: Exception): String = when (e) {
        is UnknownHostException -> "host not found"
        is SSLException -> "TLS handshake failed"
        is java.net.SocketTimeoutException -> "timed out"
        is java.net.ConnectException -> "connection refused"
        else -> "request failed"
    }

    companion object {
        const val SESSION_COOKIE = "wp_session"
        private const val CONNECT_TIMEOUT_MS = 8000
        private const val READ_TIMEOUT_MS = 8000
    }
}
