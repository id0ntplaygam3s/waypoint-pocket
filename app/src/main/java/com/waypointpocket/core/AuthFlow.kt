package com.waypointpocket.core

/**
 * The sign-in decision as a pure function, so the state machine is
 * unit-testable without a server (docs/decisions.md D2/D3; tested by
 * core/LoginTest). IO lives in [WaypointClient].
 */
object AuthFlow {

    sealed interface Outcome {
        /** Load the dashboard as-is: no saved password, or the server is unreachable. */
        object Load : Outcome

        /** Load signed in: the session cookie is installed, the csrf token goes to localStorage. */
        data class LoadSignedIn(val csrf: String) : Outcome

        /** The server is in open mode (D3): proceed unsigned, keep the saved password. */
        object LoadOpen : Outcome

        /** Ask the user for the password - once, user-driven, never a loop. */
        object AskPassword : Outcome
    }

    sealed interface LoginOutcome {
        data class Success(val csrf: String, val sessionCookie: String) : LoginOutcome
        object InvalidPassword : LoginOutcome
        object Unreachable : LoginOutcome
    }

    /** Result of an unauthenticated GET /admin/api/dashboard (open-mode check). */
    sealed interface OpenProbe {
        object Open : OpenProbe
        object NotOpen : OpenProbe
        object Unreachable : OpenProbe
    }

    /**
     * @param hasSavedPassword whether a password is stored for this server.
     * @param login the login attempt, or null when none was made (no password
     *   stored, or a still-valid cookie was found).
     * @param openProbe the open-mode check, or null when not needed.
     */
    fun decide(
        hasSavedPassword: Boolean,
        login: LoginOutcome?,
        openProbe: OpenProbe?,
    ): Outcome = when {
        !hasSavedPassword -> Outcome.Load
        login is LoginOutcome.Success -> Outcome.LoadSignedIn(login.csrf)
        login == LoginOutcome.InvalidPassword ->
            if (openProbe == OpenProbe.Open) Outcome.LoadOpen else Outcome.AskPassword
        // Unreachable (or not attempted with a valid cookie): let the WebView
        // try - it shows the offline screen when the server is down.
        else -> Outcome.Load
    }
}
