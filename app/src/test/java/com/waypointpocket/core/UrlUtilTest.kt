package com.waypointpocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilTest {

    // ---- bare host:port (the common LAN case) ----

    @Test
    fun bareHostPortNormalises() {
        assertEquals("http://192.0.2.10:4010", UrlUtil.normalize("192.0.2.10:4010"))
    }

    @Test
    fun bareHostnameWithoutPort() {
        assertEquals("http://gpu-box-1", UrlUtil.normalize("gpu-box-1"))
    }

    @Test
    fun bareHostIsLowercased() {
        assertEquals("http://gpu-box-1:4010", UrlUtil.normalize("GPU-Box-1:4010"))
    }

    // ---- explicit schemes ----

    @Test
    fun explicitHttpScheme() {
        assertEquals("http://192.0.2.10:4010", UrlUtil.normalize("http://192.0.2.10:4010"))
    }

    @Test
    fun explicitHttpsScheme() {
        assertEquals("https://node.tail1234.ts.net", UrlUtil.normalize("https://node.tail1234.ts.net"))
    }

    @Test
    fun schemeIsLowercased() {
        assertEquals("https://gpu-box-1:4010", UrlUtil.normalize("HTTPS://gpu-box-1:4010"))
    }

    @Test
    fun unknownSchemeRejected() {
        assertNull(UrlUtil.normalize("ftp://gpu-box-1:4010"))
        assertNull(UrlUtil.normalize("waypoint://gpu-box-1"))
    }

    // ---- trailing junk humans paste ----

    @Test
    fun trailingSlashAndPathStripped() {
        assertEquals("http://192.0.2.10:4010", UrlUtil.normalize("192.0.2.10:4010/"))
        assertEquals("http://192.0.2.10:4010", UrlUtil.normalize("http://192.0.2.10:4010/admin/api"))
    }

    @Test
    fun surroundingWhitespaceTrimmed() {
        assertEquals("http://192.0.2.10:4010", UrlUtil.normalize("  192.0.2.10:4010  "))
    }

    @Test
    fun trailingBareColonMeansNoPort() {
        assertEquals("http://gpu-box-1", UrlUtil.normalize("gpu-box-1:"))
    }

    // ---- invalid input ----

    @Test
    fun emptyAndBlankRejected() {
        assertNull(UrlUtil.normalize(""))
        assertNull(UrlUtil.normalize("   "))
    }

    @Test
    fun badPortRejected() {
        assertNull(UrlUtil.normalize("gpu-box-1:0"))
        assertNull(UrlUtil.normalize("gpu-box-1:65536"))
        assertNull(UrlUtil.normalize("gpu-box-1:abc"))
        assertNull(UrlUtil.normalize("gpu-box-1:40x0"))
    }

    @Test
    fun badHostRejected() {
        assertNull(UrlUtil.normalize("-gpu-box-1"))
        assertNull(UrlUtil.normalize("gpu..box"))
        assertNull(UrlUtil.normalize("gpu box"))
        assertNull(UrlUtil.normalize("http://"))
        assertNull(UrlUtil.normalize("://x"))
    }

    @Test
    fun portOnlyRejected() {
        assertNull(UrlUtil.normalize(":4010"))
    }

    // ---- default ports canonicalise away ----

    @Test
    fun defaultPortsDropped() {
        assertEquals("http://gpu-box-1", UrlUtil.normalize("http://gpu-box-1:80"))
        assertEquals("https://gpu-box-1", UrlUtil.normalize("https://gpu-box-1:443"))
        // non-default ports survive
        assertEquals("http://gpu-box-1:4010", UrlUtil.normalize("http://gpu-box-1:4010"))
    }

    // ---- IPv6 ----

    @Test
    fun bracketedIpv6() {
        assertEquals("http://[fd00::1]:4010", UrlUtil.normalize("[fd00::1]:4010"))
        assertEquals("http://[fd00::1]", UrlUtil.normalize("[fd00::1]"))
    }

    @Test
    fun unbracketedIpv6Rejected() {
        assertNull(UrlUtil.normalize("fd00::1"))
    }

    // ---- origin ----

    @Test
    fun originMatchesNormalise() {
        val server = UrlUtil.parse("http://192.0.2.10:4010/")!!
        assertEquals("http://192.0.2.10:4010", server.origin)
        assertTrue(server.isCleartext)
        assertFalse(UrlUtil.parse("https://x")!!.isCleartext)
    }

    // ---- probe order (Test connection) ----

    @Test
    fun bareHostProbesHttpThenHttps() {
        assertEquals(
            listOf("http://192.0.2.10:4010", "https://192.0.2.10:4010"),
            UrlUtil.probeOrder("192.0.2.10:4010")
        )
    }

    @Test
    fun explicitSchemeProbesOnce() {
        assertEquals(
            listOf("https://node.tail1234.ts.net"),
            UrlUtil.probeOrder("https://node.tail1234.ts.net")
        )
    }

    @Test
    fun probeOrderEmptyOnInvalid() {
        assertTrue(UrlUtil.probeOrder("").isEmpty())
    }

    // ---- LAN / Tailscale detection (cleartext warning) ----

    @Test
    fun lanAndTailscaleHostsDetected() {
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("192.168.1.5")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("10.0.0.5")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("172.16.0.5")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("172.31.255.9")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("100.64.0.1")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("100.127.255.1")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("gpu-box-1.tail1234.ts.net")!!))
        assertTrue(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("localhost")!!))
    }

    @Test
    fun publicHostsNotLan() {
        assertFalse(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("8.8.8.8")!!))
        assertFalse(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("172.32.0.1")!!))
        assertFalse(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("101.64.0.1")!!))
        assertFalse(UrlUtil.looksLikeLanOrTailscale(UrlUtil.parse("example.com")!!))
    }

    // ---- live URL fragments (tab tracking, D10) ----

    @Test
    fun fragmentOfExtractsTheFragment() {
        assertEquals("#routing", UrlUtil.fragmentOf("http://192.0.2.10:4010/#routing"))
        assertEquals("#x", UrlUtil.fragmentOf("http://gpu-box-1/page?a=1#x"))
    }

    @Test
    fun fragmentOfNullWhenAbsentOrEmpty() {
        assertNull(UrlUtil.fragmentOf("http://192.0.2.10:4010/"))
        assertNull(UrlUtil.fragmentOf("http://192.0.2.10:4010/#"))
        assertNull(UrlUtil.fragmentOf(null))
    }
}