package com.waypointpocket.core

/**
 * Server URL handling for the setup and settings screens.
 *
 * Accepts what a human types: "192.0.2.10:4010", "http://gpu-box-1:4010/",
 * "https://node.tail1234.ts.net" - and normalises it to the origin the
 * dashboard lives at (scheme://host[:port], no path, no trailing slash).
 * Bare hosts get a probe order (http first, then https) for the
 * Test connection step (docs/decisions.md D4).
 */
object UrlUtil {

    data class Server(
        val scheme: String,   // "http" or "https"
        val host: String,     // lower-cased, brackets kept for IPv6
        val port: Int?,       // null = scheme default
    ) {
        /** scheme://host[:port] - the origin everything is compared against. */
        val origin: String
            get() = buildString {
                append(scheme).append("://").append(host)
                if (port != null) append(":").append(port)
            }

        val isCleartext: Boolean get() = scheme == "http"
    }

    private val HOST_RE = Regex("""^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*$""")
    private val IPV6_RE = Regex("""^[0-9a-f:.]+$""")

    /** Parse user input into a [Server], or null when it cannot be one. */
    fun parse(raw: String): Server? {
        var s = raw.trim()
        if (s.isEmpty()) return null

        // Scheme first: a naive path-strip would cut at the first "/" of
        // "://" and leave the scheme behind as the host.
        var scheme = "http"
        val schemeAt = s.indexOf("://")
        if (schemeAt >= 0) {
            scheme = s.substring(0, schemeAt).lowercase()
            if (scheme != "http" && scheme != "https") return null
            s = s.substring(schemeAt + 3)
        }

        // Strip anything from the first path separator on: the dashboard
        // is always loaded from the origin root.
        val slash = s.indexOf('/')
        if (slash >= 0) s = s.substring(0, slash)
        if (s.isEmpty()) return null

        var host: String
        var port: Int? = null

        if (s.startsWith("[")) {
            // Bracketed IPv6, optionally with :port after the bracket.
            val close = s.indexOf(']')
            if (close < 0) return null
            host = s.substring(0, close + 1)
            val rest = s.substring(close + 1)
            if (rest.isNotEmpty()) {
                if (!rest.startsWith(":")) return null
                port = parsePort(rest.substring(1)) ?: return null
            }
            if (!IPV6_RE.matches(host.substring(1, host.length - 1).lowercase())) return null
            host = host.lowercase()
        } else {
            val colon = s.lastIndexOf(':')
            if (colon >= 0) {
                val portPart = s.substring(colon + 1)
                // A trailing bare colon ("host:") means no port; anything
                // else after the last colon must be a valid port.
                if (portPart.isNotEmpty()) {
                    port = parsePort(portPart) ?: return null
                }
                s = s.substring(0, colon)
            }
            host = s.lowercase()
            if (host.contains(':')) return null   // unbracketed IPv6
            if (!HOST_RE.matches(host)) return null
        }

        // Canonicalise: drop the scheme's default port.
        if (port != null && ((scheme == "http" && port == 80) || (scheme == "https" && port == 443))) {
            port = null
        }
        return Server(scheme, host, port)
    }

    /** Normalised origin string for valid input, null otherwise. */
    fun normalize(raw: String): String? = parse(raw)?.origin

    /**
     * Candidate URLs for the Test connection probe, in order: the input as
     * given when it carries a scheme, otherwise http first then https
     * (docs/decisions.md D4).
     */
    fun probeOrder(raw: String): List<String> {
        val server = parse(raw) ?: return emptyList()
        if (raw.trim().contains("://")) return listOf(server.origin)
        return listOf(
            Server("http", server.host, server.port).origin,
            Server("https", server.host, server.port).origin,
        ).distinct()
    }

    /** True when the host is a private LAN address, Tailscale CGNAT or .ts.net. */
    fun looksLikeLanOrTailscale(server: Server): Boolean {
        val host = server.host
        if (host.endsWith(".ts.net")) return true
        if (host == "localhost") return true
        val v4 = host.split(".").map { it.toIntOrNull() ?: return false }
        if (v4.size != 4) return false
        if (v4[0] == 10) return true
        if (v4[0] == 192 && v4[1] == 168) return true
        if (v4[0] == 172 && v4[1] in 16..31) return true
        if (v4[0] == 100 && v4[1] in 64..127) return true   // CGNAT / Tailscale
        if (v4[0] == 127) return true
        return false
    }

    /**
     * The URL fragment ("#routing") of a live WebView URL, or null when
     * there is none. The fragment is kept verbatim, '#' included, so it
     * can be appended to an origin to reload the same page state
     * (docs/decisions.md D10).
     */
    fun fragmentOf(url: String?): String? {
        if (url == null) return null
        val hash = url.indexOf('#')
        if (hash < 0 || hash == url.length - 1) return null
        return url.substring(hash)
    }

    private fun parsePort(part: String): Int? {
        if (part.isEmpty() || part.length > 5) return null
        if (!part.all { it.isDigit() }) return null
        val p = part.toInt()
        return if (p in 1..65535) p else null
    }
}