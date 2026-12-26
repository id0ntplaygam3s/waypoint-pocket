package com.waypointpocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerProfilesTest {

    private val a = "http://192.0.2.10:4010"
    private val b = "http://192.0.2.11:4010"
    private val c = "https://node.tail1234.ts.net"

    @Test
    fun addAppendsAndDedupes() {
        assertEquals(listOf(a), ServerProfiles.add(emptyList(), a))
        assertEquals(listOf(a, b), ServerProfiles.add(listOf(a), b))
        assertEquals(listOf(a, b), ServerProfiles.add(listOf(a, b), b))
    }

    @Test
    fun removeDropsOnlyTheNamedProfile() {
        assertEquals(listOf(b), ServerProfiles.remove(listOf(a, b), a))
        assertEquals(listOf(a, b), ServerProfiles.remove(listOf(a, b), c))
        assertEquals(emptyList<String>(), ServerProfiles.remove(listOf(a), a))
    }

    @Test
    fun renameKeepsThePosition() {
        val d = "http://192.0.2.12:4010"
        assertEquals(listOf(d, b, c), ServerProfiles.rename(listOf(a, b, c), a, d))
        assertEquals(listOf(b, d), ServerProfiles.rename(listOf(b, a), a, d))
    }

    @Test
    fun renameOfAMissingProfileChangesNothing() {
        assertEquals(listOf(a, b), ServerProfiles.rename(listOf(a, b), c, c))
    }

    @Test
    fun nextActiveFallsToTheFirstRemainingProfile() {
        assertEquals(b, ServerProfiles.nextActive(listOf(a, b), a))
        assertEquals(a, ServerProfiles.nextActive(listOf(a, b), b))
        assertNull(ServerProfiles.nextActive(listOf(a), a))
    }

    @Test
    fun encodeDecodeRoundTrips() {
        assertEquals(listOf(a, b, c), ServerProfiles.decode(ServerProfiles.encode(listOf(a, b, c))))
        assertEquals(emptyList<String>(), ServerProfiles.decode(ServerProfiles.encode(emptyList())))
    }

    @Test
    fun decodeOfMissingOrMalformedReadsAsEmpty() {
        assertTrue(ServerProfiles.decode(null).isEmpty())
        assertTrue(ServerProfiles.decode("").isEmpty())
        assertTrue(ServerProfiles.decode("not json").isEmpty())
    }
}