package com.waypointpocket.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sign-in state machine (docs/decisions.md D2/D3). Pure decisions -
 * no server, no Android.
 */
class LoginTest {

    private val ok = AuthFlow.LoginOutcome.Success("csrf-token", "session-value")

    // ---- no saved password ----

    @Test
    fun noPasswordLoadsAsIs() {
        assertEquals(AuthFlow.Outcome.Load, AuthFlow.decide(false, null, null))
        // Even a stale login result cannot trigger a prompt without a password.
        assertEquals(
            AuthFlow.Outcome.Load,
            AuthFlow.decide(false, AuthFlow.LoginOutcome.InvalidPassword, null)
        )
    }

    // ---- happy path ----

    @Test
    fun successfulLoginLoadsSignedIn() {
        val outcome = AuthFlow.decide(true, ok, null)
        assertTrue(outcome is AuthFlow.Outcome.LoadSignedIn)
        assertEquals("csrf-token", (outcome as AuthFlow.Outcome.LoadSignedIn).csrf)
    }

    // ---- wrong password (D2: ask once, never loop) ----

    @Test
    fun invalidPasswordOnLockedServerAsks() {
        assertEquals(
            AuthFlow.Outcome.AskPassword,
            AuthFlow.decide(true, AuthFlow.LoginOutcome.InvalidPassword, AuthFlow.OpenProbe.NotOpen)
        )
    }

    @Test
    fun invalidPasswordWithoutOpenProbeAsks() {
        assertEquals(
            AuthFlow.Outcome.AskPassword,
            AuthFlow.decide(true, AuthFlow.LoginOutcome.InvalidPassword, null)
        )
    }

    // ---- open mode (D3): wrong password tolerated when the API is open ----

    @Test
    fun invalidPasswordOnOpenServerProceedsUnsigned() {
        assertEquals(
            AuthFlow.Outcome.LoadOpen,
            AuthFlow.decide(true, AuthFlow.LoginOutcome.InvalidPassword, AuthFlow.OpenProbe.Open)
        )
    }

    // ---- unreachable server ----

    @Test
    fun unreachableLoginLoadsAnywaySoOfflineScreenShows() {
        assertEquals(
            AuthFlow.Outcome.Load,
            AuthFlow.decide(true, AuthFlow.LoginOutcome.Unreachable, AuthFlow.OpenProbe.Unreachable)
        )
    }

    @Test
    fun unreachableWithNoLoginAttemptLoads() {
        assertEquals(AuthFlow.Outcome.Load, AuthFlow.decide(true, null, null))
    }

    // ---- valid cookie short-circuits everything ----

    @Test
    fun validCookieMeansPlainLoad() {
        // Caller skips login entirely when the stored cookie still probes 200;
        // decide() then sees no password attempt.
        assertEquals(AuthFlow.Outcome.Load, AuthFlow.decide(true, null, null))
    }
}
